package com.example.smartwallet.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wallet_state")
data class WalletStateEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val balanceCents: Long
) {
    companion object {
        const val SINGLETON_ID = 1
    }
}
