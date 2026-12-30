package com.mssaldos.liquidaciones.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mssaldos.liquidaciones.data.local.entity.CashCountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CashCountDao {
    @Insert
    suspend fun insert(count: CashCountEntity): Long

    /** Restauración de respaldo: conserva los ids originales. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(counts: List<CashCountEntity>)

    @Query("SELECT * FROM cash_counts ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<CashCountEntity>>

    @Query("SELECT * FROM cash_counts ORDER BY createdAt DESC, id DESC")
    suspend fun getAll(): List<CashCountEntity>

    @Query("DELETE FROM cash_counts")
    suspend fun deleteAll()
}
