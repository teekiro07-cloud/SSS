package com.example.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PrinterDao {
    @Query("SELECT * FROM saved_printers ORDER BY isDefault DESC, addedAt DESC")
    fun observeAllPrinters(): Flow<List<SavedPrinterEntity>>

    @Query("SELECT * FROM saved_printers ORDER BY isDefault DESC, addedAt DESC")
    suspend fun getAllPrintersOnce(): List<SavedPrinterEntity>

    @Query("SELECT * FROM saved_printers WHERE id = :id LIMIT 1")
    fun observePrinterById(id: String): Flow<SavedPrinterEntity?>

    @Query("SELECT * FROM saved_printers WHERE id = :id LIMIT 1")
    suspend fun getPrinterById(id: String): SavedPrinterEntity?

    @Query("SELECT * FROM saved_printers WHERE isDefault = 1 LIMIT 1")
    fun observeDefaultPrinter(): Flow<SavedPrinterEntity?>

    @Query("SELECT COUNT(*) FROM saved_printers")
    fun observePrinterCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrinter(printer: SavedPrinterEntity)

    @Update
    suspend fun updatePrinter(printer: SavedPrinterEntity)

    @Query("DELETE FROM saved_printers WHERE id = :id")
    suspend fun deletePrinterById(id: String)

    @Query("UPDATE saved_printers SET isDefault = 0")
    suspend fun clearDefaultFlags()

    @Query("UPDATE saved_printers SET isDefault = 1 WHERE id = :id")
    suspend fun markAsDefault(id: String)

    @Transaction
    suspend fun setDefaultPrinter(id: String) {
        clearDefaultFlags()
        markAsDefault(id)
    }
}

@Dao
interface PrintJobDao {
    @Query("SELECT * FROM print_jobs ORDER BY createdAt DESC")
    fun observeAllJobs(): Flow<List<PrintJobEntity>>

    @Query("SELECT * FROM print_jobs ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecentJobs(limit: Int): Flow<List<PrintJobEntity>>

    @Query("SELECT * FROM print_jobs ORDER BY createdAt DESC")
    suspend fun getAllJobsOnce(): List<PrintJobEntity>

    @Query("SELECT * FROM print_jobs WHERE id = :id LIMIT 1")
    fun observeJobById(id: String): Flow<PrintJobEntity?>

    @Query("SELECT * FROM print_jobs WHERE id = :id LIMIT 1")
    suspend fun getJobById(id: String): PrintJobEntity?

    @Query("SELECT COUNT(*) FROM print_jobs")
    fun observeJobCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJob(job: PrintJobEntity)

    @Update
    suspend fun updateJob(job: PrintJobEntity)

    @Query("DELETE FROM print_jobs WHERE id = :id")
    suspend fun deleteJobById(id: String)

    @Query("DELETE FROM print_jobs")
    suspend fun clearAllJobs()
}

@Dao
interface DiagnosticLogDao {
    @Query("SELECT * FROM diagnostic_logs ORDER BY timestamp DESC LIMIT 200")
    fun observeRecentLogs(): Flow<List<DiagnosticLogEntity>>

    @Query("SELECT * FROM diagnostic_logs ORDER BY timestamp DESC LIMIT 500")
    suspend fun getAllLogsOnce(): List<DiagnosticLogEntity>

    @Query("SELECT COUNT(*) FROM diagnostic_logs")
    fun observeLogCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: DiagnosticLogEntity)

    @Query("DELETE FROM diagnostic_logs WHERE id NOT IN (SELECT id FROM diagnostic_logs ORDER BY timestamp DESC LIMIT 500)")
    suspend fun trimOldLogs()

    @Query("DELETE FROM diagnostic_logs")
    suspend fun clearLogs()
}
