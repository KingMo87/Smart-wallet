package com.example.smartwallet.presentation.receipts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.smartwallet.domain.money.Money

@Composable
fun ReceiptFormScreen(
    receiptId: Long?,
    onDone: () -> Unit,
    viewModel: ReceiptFormViewModel = hiltViewModel()
) {
    LaunchedEffect(receiptId) { viewModel.load(receiptId) }
    val state by viewModel.state.collectAsState()
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onDone) { Text("Back") }
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = state.merchantName,
            onValueChange = { value ->
                viewModel.update { copy(merchantName = value, errorMessage = null) }
            },
            label = { Text("Merchant") },
            singleLine = true
        )
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = state.amountText,
            onValueChange = { value ->
                if (Money.acceptsAmountChange(state.amountText, value)) {
                    viewModel.update { copy(amountText = value, errorMessage = null) }
                }
            },
            label = { Text("Amount") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = state.category,
            onValueChange = { viewModel.update { copy(category = it, errorMessage = null) } },
            label = { Text("Category") },
            singleLine = true
        )
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = state.paymentMethod,
            onValueChange = { viewModel.update { copy(paymentMethod = it, errorMessage = null) } },
            label = { Text("Payment Method") },
            singleLine = true
        )
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = state.notes.orEmpty(),
            onValueChange = { value ->
                viewModel.update { copy(notes = value.takeIf { it.isNotBlank() }, errorMessage = null) }
            },
            label = { Text("Notes") }
        )
        state.errorMessage?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error)
        }
        Button(onClick = { viewModel.save(onDone) }, enabled = !state.isSaving) {
            Text(if (state.isSaving) "Saving…" else "Save")
        }
    }
}
