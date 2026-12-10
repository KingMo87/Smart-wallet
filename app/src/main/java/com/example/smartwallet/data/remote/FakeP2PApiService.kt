package com.example.smartwallet.data.remote

import com.example.smartwallet.domain.model.Transaction
import com.example.smartwallet.domain.model.TransactionStatus
import com.example.smartwallet.domain.model.User
import com.example.smartwallet.domain.money.Money
import java.util.concurrent.atomic.AtomicLong

class FakeP2PApiService : P2PApiService {
    private val ids = AtomicLong(System.currentTimeMillis() * 1_000)

    private val users = mutableListOf(
        User("user_1", "Avery Chen", "+1 555 100 1000", null, 1250.0),
        User("user_2", "Jordan Lee", "+1 555 200 1000", null, 800.0),
        User("user_3", "Priya Patel", "+1 555 300 1000", null, 450.0)
    )

    private val transactions = mutableListOf<Transaction>()

    override suspend fun getContacts(): List<User> = users

    override suspend fun sendMoney(
        sender: User,
        receiver: User,
        amount: Double,
        currency: String,
        note: String?
    ): Transaction {

        val debitCents = Money.requirePositive(amount)
        val senderCents = Money.toCents(sender.balance)
        if (senderCents < debitCents) throw IllegalArgumentException("Insufficient funds")
        val creditCents = Money.toCents(receiver.balance) + debitCents
        updateUsers(
            sender.copy(balance = Money.fromCents(senderCents - debitCents)),
            receiver.copy(balance = Money.fromCents(creditCents))
        )

        val transaction = Transaction(
            id = ids.incrementAndGet(),
            fromUserId = sender.id,
            toUserId = receiver.id,
            amount = amount,
            currency = currency,
            status = TransactionStatus.COMPLETED,
            createdAt = System.currentTimeMillis(),
            description = note
        )

        transactions += transaction
        return transaction
    }

    override suspend fun requestMoney(
        requester: User,
        receiver: User,
        amount: Double,
        currency: String,
        note: String?
    ): Transaction {

        Money.requirePositive(amount)
        val transaction = Transaction(
            id = ids.incrementAndGet(),
            fromUserId = requester.id,
            toUserId = receiver.id,
            amount = amount,
            currency = currency,
            status = TransactionStatus.PENDING,
            createdAt = System.currentTimeMillis(),
            description = note
        )

        transactions += transaction
        return transaction
    }

    override suspend fun getTransactions(userId: String): List<Transaction> =
        transactions.filter { it.fromUserId == userId || it.toUserId == userId }

    private fun updateUsers(vararg updated: User) {
        updated.forEach { user ->
            val index = users.indexOfFirst { it.id == user.id }
            if (index != -1) users[index] = user
        }
    }
}
