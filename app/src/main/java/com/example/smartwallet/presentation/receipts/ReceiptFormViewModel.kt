package com.example.smartwallet.presentation.receipts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.smartwallet.domain.model.Receipt
import com.example.smartwallet.domain.money.Money
import com.example.smartwallet.domain.usecase.GetReceiptUseCase
import com.example.smartwallet.domain.usecase.SaveReceiptUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ReceiptFormViewModel @Inject constructor(
    private val getReceiptUseCase: GetReceiptUseCase,
    private val saveReceiptUseCase: SaveReceiptUseCase
) : ViewModel() {

    private val _state = MutableStateFlow(ReceiptFormUiState())
    val state: StateFlow<ReceiptFormUiState> = _state

    fun load(id: Long?) {
        if (id == null) return
        viewModelScope.launch {
            val receipt = getReceiptUseCase(id)
            receipt?.let {
                _state.value = ReceiptFormUiState.fromReceipt(it)
            }
        }
    }

    fun update(block: ReceiptFormUiState.() -> ReceiptFormUiState) {
        _state.value = _state.value.block()
    }

    fun save(onDone: () -> Unit) {
        if (_state.value.isSaving) return
        val current = _state.value
        _state.value = current.copy(isSaving = true, errorMessage = null)
        viewModelScope.launch {
            try {
                if (current.merchantName.trim().isEmpty()) {
                    throw IllegalArgumentException("Merchant name is required")
                }
                val cents = Money.parsePositive(current.amountText)
                val now = System.currentTimeMillis()
                val receipt = Receipt(
                    id = current.id,
                    merchantName = current.merchantName.trim(),
                    date = current.date,
                    amount = Money.fromCents(cents),
                    currency = current.currency.trim(),
                    category = current.category.trim().ifEmpty { "General" },
                    paymentMethod = current.paymentMethod.trim().ifEmpty { "Card" },
                    imageUri = current.imageUri,
                    notes = current.notes?.trim()?.ifEmpty { null },
                    createdAt = current.createdAt ?: now,
                    updatedAt = now
                )
                saveReceiptUseCase(receipt)
                onDone()
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                _state.value = _state.value.copy(isSaving = false, errorMessage = e.message)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isSaving = false, errorMessage = "Could not save receipt")
            }
        }
    }
}

data class ReceiptFormUiState(
    val id: Long = 0,
    val merchantName: String = "",
    val date: Long = System.currentTimeMillis(),
    val amountText: String = "",
    val currency: String = "USD",
    val category: String = "General",
    val paymentMethod: String = "Card",
    val imageUri: String? = null,
    val notes: String? = null,
    val createdAt: Long? = null,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
) {
    companion object {
        fun fromReceipt(receipt: Receipt) = ReceiptFormUiState(
            id = receipt.id,
            merchantName = receipt.merchantName,
            date = receipt.date,
            amountText = Money.formatPlain(Money.toCents(receipt.amount)),
            currency = receipt.currency,
            category = receipt.category,
            paymentMethod = receipt.paymentMethod,
            imageUri = receipt.imageUri,
            notes = receipt.notes,
            createdAt = receipt.createdAt
        )
    }
}
