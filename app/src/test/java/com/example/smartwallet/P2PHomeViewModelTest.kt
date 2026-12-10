package com.example.smartwallet

import com.example.smartwallet.domain.model.Transaction
import com.example.smartwallet.domain.model.User
import com.example.smartwallet.domain.repository.P2PRepository
import com.example.smartwallet.domain.usecase.GetContactsUseCase
import com.example.smartwallet.domain.usecase.ObserveCurrentUserUseCase
import com.example.smartwallet.domain.usecase.ObserveTransactionsUseCase
import com.example.smartwallet.domain.usecase.RequestMoneyUseCase
import com.example.smartwallet.domain.usecase.SendMoneyUseCase
import com.example.smartwallet.presentation.p2p.P2PHomeViewModel
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class P2PHomeViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val userFlow = MutableStateFlow(User("me", "Me", "", null, 100.0))
    private val transactionFlow = MutableStateFlow(emptyList<Transaction>())
    private val contacts = listOf(User("friend", "Friend", "", null, 50.0))
    private val gate = CompletableDeferred<Unit>()
    private var sendCalls = 0
    private var sendError: IllegalArgumentException? = null

    private val repository = object : P2PRepository {
        override val currentUser: Flow<User> = userFlow
        override fun observeTransactions(): Flow<List<Transaction>> = transactionFlow
        override suspend fun refreshTransactions() {}
        override suspend fun sendMoney(toUserId: String, amount: Double, currency: String, note: String?) {
            sendCalls += 1
            sendError?.let { throw it }
            gate.await()
        }
        override suspend fun requestMoney(fromUserId: String, amount: Double, currency: String, note: String?) {}
        override suspend fun getContacts(): List<User> = contacts
    }

    private fun viewModel() = P2PHomeViewModel(
        ObserveCurrentUserUseCase(repository),
        ObserveTransactionsUseCase(repository),
        GetContactsUseCase(repository),
        SendMoneyUseCase(repository),
        RequestMoneyUseCase(repository)
    )

    @Test
    fun contactsAreLoaded() = runTest {
        val state = viewModel().state.value
        assertThat(state.contacts).isNotEmpty()
    }

    @Test
    fun zeroNegativeAndNaNAmountsAreRejected() = runTest {
        val viewModel = viewModel()
        viewModel.sendMoney("friend", 0.0, "USD", null)
        assertThat(viewModel.state.value.errorMessage).isEqualTo("Amount must be greater than zero")
        assertThat(viewModel.state.value.isProcessing).isFalse()
        viewModel.sendMoney("friend", -4.0, "USD", null)
        assertThat(viewModel.state.value.errorMessage).isEqualTo("Amount must be greater than zero")
        viewModel.sendMoney("friend", Double.NaN, "USD", null)
        assertThat(viewModel.state.value.errorMessage).contains("finite")
        assertThat(sendCalls).isEqualTo(0)
    }

    @Test
    fun repositoryFailureIsShownAndDoesNotStickProcessing() = runTest {
        sendError = IllegalArgumentException("Insufficient funds")
        val viewModel = viewModel()
        viewModel.sendMoney("friend", 50.0, "USD", null)
        assertThat(viewModel.state.value.isProcessing).isFalse()
        assertThat(viewModel.state.value.errorMessage).isEqualTo("Insufficient funds")
    }

    @Test
    fun secondTapWhileSendingIsIgnored() = runTest {
        val viewModel = viewModel()
        viewModel.sendMoney("friend", 1.0, "USD", null)
        viewModel.sendMoney("friend", 1.0, "USD", null)
        assertThat(sendCalls).isEqualTo(1)
        assertThat(viewModel.state.value.isProcessing).isTrue()
        gate.complete(Unit)
        assertThat(viewModel.state.value.isProcessing).isFalse()
    }
}
