package com.example.data.repository

import com.example.data.local.db.DiagnosticLogDao
import com.example.data.local.db.DiagnosticLogEntity
import com.example.data.local.db.PrintJobDao
import com.example.data.local.db.PrintJobEntity
import com.example.data.local.db.PrinterDao
import com.example.data.local.db.SavedPrinterEntity
import com.example.domain.model.ConnectionStatus
import com.example.domain.model.ConnectionTestResult
import com.example.domain.model.LogCategory
import com.example.domain.model.LogLevel
import com.example.domain.model.PrintJobStatus
import com.example.domain.model.PrintSettings
import com.example.domain.model.PrinterCapabilities
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow

class PrinterRepository(private val printerDao: PrinterDao) {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val capsAdapter = moshi.adapter(PrinterCapabilities::class.java)
    private val settingsAdapter = moshi.adapter(PrintSettings::class.java)

    val allPrinters: Flow<List<SavedPrinterEntity>> = printerDao.observeAllPrinters()
    val defaultPrinter: Flow<SavedPrinterEntity?> = printerDao.observeDefaultPrinter()
    val printerCount: Flow<Int> = printerDao.observePrinterCount()

    fun observePrinter(id: String): Flow<SavedPrinterEntity?> = printerDao.observePrinterById(id)

    suspend fun getPrinter(id: String): SavedPrinterEntity? = printerDao.getPrinterById(id)

    suspend fun getAllPrintersOnce(): List<SavedPrinterEntity> = printerDao.getAllPrintersOnce()

    suspend fun savePrinter(printer: SavedPrinterEntity) {
        printerDao.insertPrinter(printer)
        if (printer.isDefault) {
            printerDao.setDefaultPrinter(printer.id)
        }
    }

    suspend fun setDefaultPrinter(id: String) {
        printerDao.setDefaultPrinter(id)
    }

    suspend fun deletePrinter(id: String) {
        printerDao.deletePrinterById(id)
    }

    suspend fun updateConnectionTestResult(printerId: String, result: ConnectionTestResult) {
        val current = printerDao.getPrinterById(printerId) ?: return
        val capsJson = result.capabilities?.let { capsAdapter.toJson(it) } ?: current.capabilitiesJson
        val updated = current.copy(
            lastVerifiedAt = result.testedAt,
            lastSuccessfulConnectionAt = if (result.status == ConnectionStatus.SERVICE_VERIFIED) {
                result.testedAt
            } else {
                current.lastSuccessfulConnectionAt
            },
            lastConnectionStatus = result.status,
            lastStatusDetail = result.serviceDetail.ifBlank { result.hostDetail },
            manufacturer = current.manufacturer ?: result.detectedManufacturer,
            model = current.model ?: result.detectedModel,
            capabilitiesJson = capsJson
        )
        printerDao.updatePrinter(updated)
    }

    suspend fun savePrinterSettings(printerId: String, settings: PrintSettings?) {
        val current = printerDao.getPrinterById(printerId) ?: return
        val json = settings?.let { settingsAdapter.toJson(it) }
        printerDao.updatePrinter(current.copy(customSettingsJson = json))
    }

    fun parseCapabilities(json: String?): PrinterCapabilities? {
        if (json.isNullOrBlank()) return null
        return runCatching { capsAdapter.fromJson(json) }.getOrNull()
    }

    fun parseCustomSettings(json: String?): PrintSettings? {
        if (json.isNullOrBlank()) return null
        return runCatching { settingsAdapter.fromJson(json) }.getOrNull()
    }

    fun encodeCapabilities(caps: PrinterCapabilities?): String? =
        caps?.let { capsAdapter.toJson(it) }
}

class PrintJobRepository(private val printJobDao: PrintJobDao) {
    val allJobs: Flow<List<PrintJobEntity>> = printJobDao.observeAllJobs()
    val recentJobs: Flow<List<PrintJobEntity>> = printJobDao.observeRecentJobs(5)
    val jobCount: Flow<Int> = printJobDao.observeJobCount()

    fun observeJob(id: String): Flow<PrintJobEntity?> = printJobDao.observeJobById(id)

    suspend fun getJob(id: String): PrintJobEntity? = printJobDao.getJobById(id)

    suspend fun getAllJobsOnce(): List<PrintJobEntity> = printJobDao.getAllJobsOnce()

    suspend fun upsertJob(job: PrintJobEntity) {
        printJobDao.insertJob(job)
    }

    suspend fun updateJobStatus(
        jobId: String,
        status: PrintJobStatus,
        statusDetail: String? = null,
        errorMessage: String? = null,
        externalJobId: String? = null,
        externalJobUri: String? = null
    ) {
        val existing = printJobDao.getJobById(jobId) ?: return
        printJobDao.updateJob(
            existing.copy(
                status = status,
                statusDetail = statusDetail ?: existing.statusDetail,
                errorMessage = errorMessage,
                externalJobId = externalJobId ?: existing.externalJobId,
                externalJobUri = externalJobUri ?: existing.externalJobUri,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteJob(id: String) {
        printJobDao.deleteJobById(id)
    }

    suspend fun clearAllJobs() {
        printJobDao.clearAllJobs()
    }
}

class DiagnosticRepository(private val dao: DiagnosticLogDao) {
    val recentLogs: Flow<List<DiagnosticLogEntity>> = dao.observeRecentLogs()
    val logCount: Flow<Int> = dao.observeLogCount()

    suspend fun log(
        level: LogLevel,
        category: LogCategory,
        message: String,
        technicalDetails: String? = null
    ) {
        // Never persist sensitive tokens/passwords in diagnostic logs
        val sanitizedDetails = technicalDetails
            ?.replace(Regex("Authorization: Basic\\s+[A-Za-z0-9+/=]+", RegexOption.IGNORE_CASE), "Authorization: [REDACTED]")
            ?.replace(Regex("password=[^&\\s]+", RegexOption.IGNORE_CASE), "password=[REDACTED]")
        dao.insertLog(
            DiagnosticLogEntity(
                timestamp = System.currentTimeMillis(),
                level = level,
                category = category,
                message = message,
                technicalDetails = sanitizedDetails
            )
        )
        dao.trimOldLogs()
    }

    suspend fun getAllLogsOnce(): List<DiagnosticLogEntity> = dao.getAllLogsOnce()

    suspend fun clearLogs() = dao.clearLogs()
}
