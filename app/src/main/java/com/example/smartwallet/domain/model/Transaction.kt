package com.example.smartwallet.domain.model

data class Transaction(
    val id: Long = 0,
    val fromUserId: String,
    val toUserId: String,
    val amount: Double,
    val currency: String,
    val status: TransactionStatus,
    val createdAt: Long,
    val description: String?
)

fun Transaction.directionLabel(currentUserId: String?): String = when {
    currentUserId != null && fromUserId == currentUserId && toUserId != currentUserId -> "Sent"
    currentUserId != null && toUserId == currentUserId && fromUserId != currentUserId -> "Received"
    else -> "Transfer"
}
