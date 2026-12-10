package com.example.smartwallet

import com.example.smartwallet.domain.model.Receipt
import com.example.smartwallet.domain.money.Money
import com.example.smartwallet.domain.repository.ReceiptRepository
import com.example.smartwallet.domain.usecase.GetReceiptUseCase
import com.example.smartwallet.domain.usecase.SaveReceiptUseCase
import com.example.smartwallet.presentation.receipts.ReceiptFormViewModel
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ReceiptFormViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val saved = mutableListOf<Receipt>()
    private val repository = object : ReceiptRepository {
        override fun observeReceipts(): Flow<List<Receipt>> = MutableStateFlow(emptyList())
        override suspend fun getReceipt(id: Long): Receipt? = saved.firstOrNull { it.id == id }
        override suspend fun upsert(receipt: Receipt): Receipt {
            val stored = receipt.copy(id = if (receipt.id == 0L) 1 else receipt.id)
            saved += stored
            return stored
        }
        override suspend fun delete(receipt: Receipt) {}
        override suspend fun search(query: String): List<Receipt> = emptyList()
    }

    private fun viewModel() = ReceiptFormViewModel(
        GetReceiptUseCase(repository),
        SaveReceiptUseCase(repository)
    )

    @Test
    fun blankMerchantAndBadAmountsAreRejected() = runTest {
        val viewModel = viewModel()
        viewModel.update { copy(merchantName = "   ", amountText = "5.00") }
        var finished = false
        viewModel.save { finished = true }
        assertThat(finished).isFalse()
        assertThat(viewModel.state.value.errorMessage).isEqualTo("Merchant name is required")
        assertThat(saved).isEmpty()

        viewModel.update { copy(merchantName = "Cafe", amountText = "") }
        viewModel.save { finished = true }
        assertThat(viewModel.state.value.errorMessage).contains("positive amount")

        viewModel.update { copy(amountText = "0") }
        viewModel.save { finished = true }
        assertThat(viewModel.state.value.errorMessage).isEqualTo("Amount must be greater than zero")

        viewModel.update { copy(amountText = "-2.50") }
        viewModel.save { finished = true }
        assertThat(viewModel.state.value.errorMessage).contains("positive amount")
        assertThat(saved).isEmpty()
        assertThat(finished).isFalse()
    }

    @Test
    fun validAmountIsStoredInCents() = runTest {
        val viewModel = viewModel()
        viewModel.update { copy(merchantName = " Cafe ", amountText = "0.50") }
        var finished = false
        viewModel.save { finished = true }
        assertThat(finished).isTrue()
        assertThat(saved).hasSize(1)
        assertThat(saved.first().merchantName).isEqualTo("Cafe")
        assertThat(Money.toCents(saved.first().amount)).isEqualTo(50)
    }
}
