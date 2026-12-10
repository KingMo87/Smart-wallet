package com.example.smartwallet.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.smartwallet.data.local.entity.WalletStateEntity

@Dao
interface WalletStateDao {
    @Query("SELECT * FROM wallet_state WHERE id = 1")
    suspend fun get(): WalletStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: WalletStateEntity)
}
