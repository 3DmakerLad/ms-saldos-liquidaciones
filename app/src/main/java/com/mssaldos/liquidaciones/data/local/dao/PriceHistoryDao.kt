package com.mssaldos.liquidaciones.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mssaldos.liquidaciones.data.local.entity.PriceHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PriceHistoryDao {
    @Insert
    suspend fun insert(change: PriceHistoryEntity): Long

    @Insert
    suspend fun insertAll(changes: List<PriceHistoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreAll(changes: List<PriceHistoryEntity>)

    @Query("SELECT * FROM price_history ORDER BY changedAt DESC, id DESC")
    fun observeAll(): Flow<List<PriceHistoryEntity>>

    @Query("SELECT * FROM price_history ORDER BY changedAt DESC, id DESC")
    suspend fun getAll(): List<PriceHistoryEntity>

    @Query("DELETE FROM price_history")
    suspend fun deleteAll()
}
