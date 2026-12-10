package com.example.smartwallet.data.repository

import android.util.Log
import androidx.room.withTransaction
import com.example.smartwallet.data.local.SmartWalletDatabase
import com.example.smartwallet.data.local.entity.TransactionEntity
import com.example.smartwallet.data.local.entity.WalletStateEntity
import com.example.smartwallet.data.mapper.toDomain
import com.example.smartwallet.data.mapper.toEntity
import com.example.smartwallet.data.remote.P2PApiService
import com.example.smartwallet.di.IoDispatcher
import com.example.smartwallet.domain.model.Transaction
import com.example.smartwallet.domain.model.TransactionStatus
import com.example.smartwallet.domain.model.User
import com.example.smartwallet.domain.money.Money
import com.example.smartwallet.domain.repository.P2PRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class P2PRepositoryImpl @Inject constructor(
    private val database: SmartWalletDatabase,
    private val apiService: P2PApiService,
    @IoDispatcher private val dispatcher: CoroutineDispatcher
) : P2PRepository {

    private val transactionDao get() = database.transactionDao()
    private val walletStateDao get() = database.walletStateDao()
    private val seedScope = CoroutineScope(SupervisorJob() + dispatcher)
    private val ready = CompletableDeferred<Unit>()
    private val balanceMutex = Mutex()

    private val _currentUser = MutableStateFlow(
        User(
            id = CURRENT_USER_ID,
            displayName = "You",
            phoneNumber = "+1 555 000 0000",
            avatarUrl = null,
            balance = INITIAL_BALANCE
        )
    )
    override val currentUser: Flow<User> = _currentUser.asStateFlow()

    init {
        seedScope.launch {
            try {
                val stored = walletStateDao.get()
                if (stored == null) {
                    val cents = Money.toCents(INITIAL_BALANCE)
                    walletStateDao.upsert(WalletStateEntity(balanceCents = cents))
                    _currentUser.value = _currentUser.value.copy(balance = Money.fromCents(cents))
                } else {
                    _currentUser.value = _currentUser.value.copy(balance = Money.fromCents(stored.balanceCents))
                }
                if (transactionDao.observeTransactions().first().isEmpty()) {
                    val now = System.currentTimeMillis()
                    listOf(
                        TransactionEntity(
                            fromUserId = CURRENT_USER_ID,
                            toUserId = "user_2",
                            amount = 35.0,
                            currency = "USD",
                            status = TransactionStatus.COMPLETED,
                            createdAt = now - 3_600_000,
                            description = "Lunch split"
                        ),
                        TransactionEntity(
                            fromUserId = "user_3",
                            toUserId = CURRENT_USER_ID,
                            amount = 58.0,
                            currency = "USD",
                            status = TransactionStatus.PENDING,
                            createdAt = now - 7_200_000,
                            description = "Utilities"
                        )
                    ).forEach { transactionDao.upsert(it) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Wallet startup failed", e)
            } finally {
                if (!ready.isCompleted) ready.complete(Unit)
            }
        }
    }

    internal suspend fun awaitReady() {
        ready.await()
    }

    override fun observeTransactions(): Flow<List<Transaction>> =
        transactionDao.observeTransactions()
            .map { entities -> entities.map { it.toDomain() } }

    override suspend fun refreshTransactions(): Unit = withContext(dispatcher) {
        ready.await()
        val remote = apiService.getTransactions(_currentUser.value.id)
        remote.forEach { transactionDao.upsert(it.toEntity()) }
    }

    override suspend fun sendMoney(
        toUserId: String,
        amount: Double,
        currency: String,
        note: String?
    ): Unit = withContext(dispatcher) {
        ready.await()
        balanceMutex.withLock {
            if (toUserId.isBlank()) throw IllegalArgumentException("Choose a recipient")
            if (currency.isBlank()) throw IllegalArgumentException("Currency is required")
            val debitCents = Money.requirePositive(amount)
            val contacts = apiService.getContacts()
            val recipient = contacts.firstOrNull { it.id == toUserId }
                ?: throw IllegalArgumentException("Recipient not found")
            val sender = _currentUser.value
            val senderCents = Money.toCents(sender.balance)
            if (senderCents < debitCents) throw IllegalArgumentException("Insufficient funds")
            val normalized = Money.fromCents(debitCents)
            val transaction = apiService.sendMoney(
                sender = sender,
                receiver = recipient,
                amount = normalized,
                currency = currency.trim(),
                note = note?.trim()?.ifBlank { null }
            )
            val newCents = senderCents - debitCents
            database.withTransaction {
                transactionDao.upsert(transaction.toEntity())
                walletStateDao.upsert(WalletStateEntity(balanceCents = newCents))
            }
            _currentUser.value = sender.copy(balance = Money.fromCents(newCents))
        }
    }

    override suspend fun requestMoney(
        fromUserId: String,
        amount: Double,
        currency: String,
        note: String?
    ): Unit = withContext(dispatcher) {
        ready.await()
        if (fromUserId.isBlank()) throw IllegalArgumentException("Choose a person to request from")
        if (currency.isBlank()) throw IllegalArgumentException("Currency is required")
        val requestCents = Money.requirePositive(amount)
        val contacts = apiService.getContacts()
        val requester = contacts.firstOrNull { it.id == fromUserId }
            ?: throw IllegalArgumentException("Recipient not found")
        val currentUser = _currentUser.value
        val transaction = apiService.requestMoney(
            requester = requester,
            receiver = currentUser,
            amount = Money.fromCents(requestCents),
            currency = currency.trim(),
            note = note?.trim()?.ifBlank { null }
        )
        transactionDao.upsert(transaction.toEntity())
    }

    override suspend fun getContacts(): List<User> = withContext(dispatcher) {
        apiService.getContacts()
    }

    companion object {
        const val CURRENT_USER_ID = "user_0"
        const val INITIAL_BALANCE = 1650.0
        private const val TAG = "P2PRepository"
    }
}
