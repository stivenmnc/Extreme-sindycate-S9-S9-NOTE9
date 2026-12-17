package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PackageDao {
    @Query("SELECT * FROM imported_packages ORDER BY importedAtMillis DESC")
    fun observeAll(): Flow<List<PackageRecordEntity>>

    @Query("SELECT * FROM imported_packages ORDER BY importedAtMillis DESC")
    suspend fun getAllOnce(): List<PackageRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PackageRecordEntity): Long

    @Query("UPDATE imported_packages SET userApprovedExecution = :approved, integrityStatusName = :statusName WHERE id = :id")
    suspend fun updateExecutionApproval(id: Long, approved: Boolean, statusName: String)

    @Query("DELETE FROM imported_packages WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM imported_packages")
    suspend fun clearAll()
}

@Dao
interface OperationLogDao {
    @Query("SELECT * FROM operation_logs ORDER BY timestampMillis DESC, id DESC LIMIT 500")
    fun observeLogs(): Flow<List<OperationLogEntity>>

    @Query("SELECT * FROM operation_logs ORDER BY timestampMillis DESC, id DESC")
    suspend fun getAllOnce(): List<OperationLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: OperationLogEntity): Long

    @Query("DELETE FROM operation_logs")
    suspend fun clearAll()
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM download_items ORDER BY categoryName ASC, name ASC")
    fun observeAll(): Flow<List<DownloadItemEntity>>

    @Query("SELECT * FROM download_items")
    suspend fun getAllOnce(): List<DownloadItemEntity>

    @Query("SELECT * FROM download_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<DownloadItemEntity>)

    @Query("DELETE FROM download_items WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SourceDao {
    @Query("SELECT * FROM source_entries ORDER BY priorityRank ASC, title ASC")
    fun observeAll(): Flow<List<SourceEntryEntity>>

    @Query("SELECT * FROM source_entries")
    suspend fun getAllOnce(): List<SourceEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SourceEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<SourceEntryEntity>)

    @Query("DELETE FROM source_entries WHERE id = :id")
    suspend fun deleteById(id: String)
}

