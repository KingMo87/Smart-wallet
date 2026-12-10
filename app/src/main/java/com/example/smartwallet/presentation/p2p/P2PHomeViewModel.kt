package com.example.smartwallet.presentation.p2p

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartwallet.domain.model.Transaction
import com.example.smartwallet.domain.model.User
import com.example.smartwallet.domain.money.Money
import com.example.smartwallet.domain.usecase.GetContactsUseCase
import com.example.smartwallet.domain.usecase.ObserveCurrentUserUseCase
import com.example.smartwallet.domain.usecase.ObserveTransactionsUseCase
import com.example.smartwallet.domain.usecase.RequestMoneyUseCase
import com.example.smartwallet.domain.usecase.SendMoneyUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class P2PHomeViewModel @Inject constructor(
    private val observeCurrentUserUseCase: ObserveCurrentUserUseCase,
    private val observeTransactionsUseCase: ObserveTransactionsUseCase,
    private val getContactsUseCase: GetContactsUseCase,
    private val sendMoneyUseCase: SendMoneyUseCase,
    private val requestMoneyUseCase: RequestMoneyUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(P2PHomeUiState())
    val state: StateFlow<P2PHomeUiState> = _state

    init {
        viewModelScope.launch {
            observeCurrentUserUseCase().collectLatest { user ->
                _state.update { it.copy(currentUser = user) }
            }
        }
        viewModelScope.launch {
            observeTransactionsUseCase().collectLatest { transactions ->
                _state.update { it.copy(transactions = transactions) }
            }
        }
        viewModelScope.launch {
            val contacts = getContactsUseCase()
            _state.update { it.copy(contacts = contacts) }
        }
    }

    fun sendMoney(userId: String, amount: Double, currency: String, note: String?) {
        if (_state.value.isProcessing) return
        _state.update { it.copy(isProcessing = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                validatePayment(userId, amount, currency, "Choose a recipient")
                sendMoneyUseCase(userId, amount, currency, note)
                val contacts = getContactsUseCase()
                _state.update { it.copy(isProcessing = false, contacts = contacts) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _state.update { it.copy(isProcessing = false, errorMessage = e.message ?: "Could not send money") }
            } catch (e: Exception) {
                _state.update { it.copy(isProcessing = false, errorMessage = "Could not send money") }
            }
        }
    }

    fun requestMoney(userId: String, amount: Double, currency: String, note: String?) {
        if (_state.value.isProcessing) return
        _state.update { it.copy(isProcessing = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                validatePayment(userId, amount, currency, "Choose a person to request from")
                requestMoneyUseCase(userId, amount, currency, note)
                _state.update { it.copy(isProcessing = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _state.update { it.copy(isProcessing = false, errorMessage = e.message ?: "Could not request money") }
            } catch (e: Exception) {
                _state.update { it.copy(isProcessing = false, errorMessage = "Could not request money") }
            }
        }
    }

    private fun validatePayment(userId: String, amount: Double, currency: String, missingPerson: String) {
        if (userId.isBlank()) throw IllegalArgumentException(missingPerson)
        if (currency.isBlank()) throw IllegalArgumentException("Currency is required")
        Money.requirePositive(amount)
    }
}

data class P2PHomeUiState(
    val currentUser: User? = null,
    val contacts: List<User> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val isProcessing: Boolean = false,
    val errorMessage: String? = null
)
