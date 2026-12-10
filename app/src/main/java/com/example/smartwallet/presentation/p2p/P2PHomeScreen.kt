package com.example.smartwallet.presentation.p2p

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.smartwallet.domain.model.Transaction
import com.example.smartwallet.domain.model.User
import com.example.smartwallet.domain.model.directionLabel
import com.example.smartwallet.domain.money.Money

@Composable
fun P2PHomeScreen(
    onBack: () -> Unit,
    initialTab: Int = 0,
    viewModel: P2PHomeViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = "P2P Center", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Button(onClick = onBack) { Text("Back") }
        }
        state.currentUser?.let {
            Text("Balance: ${Money.formatUsd(it.balance)}", style = MaterialTheme.typography.titleMedium)
        }
        state.errorMessage?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error)
        }
        var selectedTab by remember { mutableStateOf(initialTab.coerceIn(0, 2)) }
        val tabs = listOf("Send", "Request", "History")
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(selected = selectedTab == index, onClick = { selectedTab = index }, text = { Text(title) })
            }
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedTab) {
                0 -> SendMoneyTab(
                    contacts = state.contacts,
                    balance = state.currentUser?.balance,
                    isProcessing = state.isProcessing,
                    onSend = { userId, amount, note -> viewModel.sendMoney(userId, amount, "USD", note) }
                )
                1 -> RequestMoneyTab(
                    contacts = state.contacts,
                    isProcessing = state.isProcessing,
                    onRequest = { userId, amount, note -> viewModel.requestMoney(userId, amount, "USD", note) }
                )
                else -> TransactionHistoryTab(state.transactions, state.currentUser?.id)
            }
        }
    }
}

@Composable
private fun SendMoneyTab(
    contacts: List<User>,
    balance: Double?,
    isProcessing: Boolean,
    onSend: (String, Double, String?) -> Unit
) {
    PaymentForm(
        contacts = contacts,
        actionLabel = "Send",
        partyLabel = "To",
        isProcessing = isProcessing,
        blockedReason = { amountCents ->
            val available = balance?.let { runCatching { Money.toCents(it) }.getOrNull() }
            if (amountCents != null && available != null && amountCents > available) "Insufficient funds" else null
        },
        onSubmit = onSend
    )
}

@Composable
private fun RequestMoneyTab(
    contacts: List<User>,
    isProcessing: Boolean,
    onRequest: (String, Double, String?) -> Unit
) {
    PaymentForm(
        contacts = contacts,
        actionLabel = "Request",
        partyLabel = "From",
        isProcessing = isProcessing,
        blockedReason = { _ -> null },
        onSubmit = onRequest
    )
}

@Composable
private fun PaymentForm(
    contacts: List<User>,
    actionLabel: String,
    partyLabel: String,
    isProcessing: Boolean,
    blockedReason: (Long?) -> String?,
    onSubmit: (String, Double, String?) -> Unit
) {
    var selectedUser by remember { mutableStateOf<User?>(null) }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val amountCents = runCatching { Money.parsePositive(amountText) }.getOrNull()
    val block = blockedReason(amountCents)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        items(contacts, key = { it.id }) { contact ->
            val selected = selectedUser?.id == contact.id
            Card(
                onClick = { selectedUser = contact },
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(contact.displayName, fontWeight = FontWeight.SemiBold)
                        Text(contact.phoneNumber)
                    }
                    Text(Money.formatUsd(contact.balance))
                }
            }
        }
        item {
            selectedUser?.let { Text("$partyLabel ${it.displayName}", fontWeight = FontWeight.Medium) }
        }
        item {
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = amountText,
                onValueChange = { proposed ->
                    if (Money.acceptsAmountChange(amountText, proposed)) amountText = proposed
                },
                label = { Text("Amount") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
        }
        item {
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = note,
                onValueChange = { note = it },
                label = { Text("Description") }
            )
        }
        item {
            block?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = {
                    val user = selectedUser ?: return@Button
                    val cents = amountCents ?: return@Button
                    onSubmit(user.id, Money.fromCents(cents), note.takeIf { it.isNotBlank() })
                },
                enabled = selectedUser != null && amountCents != null && block == null && !isProcessing
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(modifier = Modifier.padding(4.dp), strokeWidth = 2.dp)
                } else {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
private fun TransactionHistoryTab(transactions: List<Transaction>, currentUserId: String?) {
    if (transactions.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No transactions yet")
        }
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        items(transactions, key = { it.id }) { transaction ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(transaction.description ?: "Transfer", fontWeight = FontWeight.SemiBold)
                    Text("${transaction.directionLabel(currentUserId)} · ${Money.formatUsd(transaction.amount)}")
                    Text("Status: ${transaction.status}")
                    Text(java.text.SimpleDateFormat("MMM dd, yyyy HH:mm", java.util.Locale.US).format(java.util.Date(transaction.createdAt)))
                }
            }
        }
    }
}
