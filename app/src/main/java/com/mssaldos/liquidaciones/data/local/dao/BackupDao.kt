package com.mssaldos.liquidaciones.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.mssaldos.liquidaciones.data.local.entity.BackupEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BackupDao {
    @Insert
    suspend fun insert(backup: BackupEntity): Long

    @Query("SELECT * FROM backups ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<BackupEntity>>

    @Query("SELECT * FROM backups ORDER BY createdAt DESC, id DESC")
    suspend fun getAll(): List<BackupEntity>

    @Query("DELETE FROM backups")
    suspend fun deleteAll()
}
