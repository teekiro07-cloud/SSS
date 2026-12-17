package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.db.PrintJobEntity
import com.example.data.local.db.SavedPrinterEntity
import com.example.data.local.db.YaseenDatabase
import com.example.data.preferences.AppPreferencesRepository
import com.example.domain.model.AppLanguage
import com.example.domain.model.ConnectionStatus
import com.example.domain.model.DiscoverySource
import com.example.domain.model.LogCategory
import com.example.domain.model.LogLevel
import com.example.domain.model.PrintJobStatus
import com.example.domain.model.PrintPath
import com.example.domain.model.PrintSettings
import com.example.domain.model.PrinterProtocol
import com.example.domain.model.ThemeMode
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@JsonClass(generateAdapter = true)
data class BackupPrinterDto(
    val id: String,
    val name: String,
    val host: String,
    val port: Int,
    val protocol: String,
    val resourcePath: String,
    val manufacturer: String?,
    val model: String?,
    val discoverySource: String,
    val addedAt: Long,
    val isDefault: Boolean,
    val capabilitiesJson: String?,
    val customSettingsJson: String?
)

@JsonClass(generateAdapter = true)
data class BackupJobDto(
    val id: String,
    val fileName: String,
    val fileMimeType: String,
    val fileSizeBytes: Long,
    val printerId: String?,
    val printerName: String,
    val printPath: String,
    val createdAt: Long,
    val updatedAt: Long,
    val settingsSummary: String,
    val copies: Int,
    val status: String,
    val statusDetail: String?,
    val errorMessage: String?,
    val externalJobId: String?
)

@JsonClass(generateAdapter = true)
data class LocalBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val languageTag: String = AppLanguage.ARABIC.tag,
    val themeMode: String = ThemeMode.SYSTEM.name,
    val globalPrintSettings: PrintSettings = PrintSettings(),
    val printers: List<BackupPrinterDto> = emptyList(),
    val printJobs: List<BackupJobDto> = emptyList()
)

data class StorageStats(
    val tempCacheBytes: Long,
    val databaseBytes: Long
)

data class RestoreSummary(
    val restoredPrinters: Int,
    val restoredJobs: Int
)

class LocalBackupManager(
    private val context: Context,
    private val printerRepository: PrinterRepository,
    private val printJobRepository: PrintJobRepository,
    private val preferencesRepository: AppPreferencesRepository,
    private val diagnosticRepository: DiagnosticRepository
) {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val backupAdapter = moshi.adapter(LocalBackupPayload::class.java).indent("  ")

    suspend fun getStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "print_temp")
        val tempSize = calculateDirSize(tempDir)
        val dbFile = context.getDatabasePath(YaseenDatabase.DB_NAME)
        val walFile = File(dbFile.path + "-wal")
        val shmFile = File(dbFile.path + "-shm")
        val dbSize = (if (dbFile.exists()) dbFile.length() else 0L) +
            (if (walFile.exists()) walFile.length() else 0L) +
            (if (shmFile.exists()) shmFile.length() else 0L)
        StorageStats(tempCacheBytes = tempSize, databaseBytes = dbSize)
    }

    suspend fun clearTempCache(): Long = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "print_temp")
        val cleared = calculateDirSize(tempDir)
        tempDir.deleteRecursively()
        tempDir.mkdirs()
        diagnosticRepository.log(
            LogLevel.INFO,
            LogCategory.STORAGE,
            "Temporary print cache cleared",
            "Cleared $cleared bytes"
        )
        cleared
    }

    suspend fun exportToUri(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val printers = printerRepository.getAllPrintersOnce().map { p ->
                // Never export encryptedCredentials or transient verified connection state as connected
                BackupPrinterDto(
                    id = p.id,
                    name = p.name,
                    host = p.host,
                    port = p.port,
                    protocol = p.protocol.name,
                    resourcePath = p.resourcePath,
                    manufacturer = p.manufacturer,
                    model = p.model,
                    discoverySource = p.discoverySource.name,
                    addedAt = p.addedAt,
                    isDefault = p.isDefault,
                    capabilitiesJson = p.capabilitiesJson,
                    customSettingsJson = p.customSettingsJson
                )
            }
            val jobs = printJobRepository.getAllJobsOnce().map { j ->
                BackupJobDto(
                    id = j.id,
                    fileName = j.fileName,
                    fileMimeType = j.fileMimeType,
                    fileSizeBytes = j.fileSizeBytes,
                    printerId = j.printerId,
                    printerName = j.printerName,
                    printPath = j.printPath.name,
                    createdAt = j.createdAt,
                    updatedAt = j.updatedAt,
                    settingsSummary = j.settingsSummary,
                    copies = j.copies,
                    status = j.status.name,
                    statusDetail = j.statusDetail,
                    errorMessage = j.errorMessage,
                    externalJobId = j.externalJobId
                )
            }
            val payload = LocalBackupPayload(
                schemaVersion = 1,
                exportedAt = System.currentTimeMillis(),
                languageTag = preferencesRepository.getLanguageOnce().tag,
                themeMode = preferencesRepository.getThemeModeOnce().name,
                globalPrintSettings = preferencesRepository.getGlobalPrintSettingsOnce(),
                printers = printers,
                printJobs = jobs
            )
            val json = backupAdapter.toJson(payload)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Cannot open output stream for backup file")
            diagnosticRepository.log(
                LogLevel.INFO,
                LogCategory.STORAGE,
                "Local backup exported",
                "Printers=${printers.size}, Jobs=${jobs.size}"
            )
        }.onFailure { err ->
            diagnosticRepository.log(
                LogLevel.ERROR,
                LogCategory.STORAGE,
                "Backup export failed",
                err.message
            )
        }
    }

    suspend fun restoreFromUri(uri: Uri): Result<RestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                val bytes = input.readBytes()
                require(bytes.size <= 10 * 1024 * 1024) { "Backup file too large" }
                bytes.toString(Charsets.UTF_8)
            } ?: error("Cannot read backup file")

            val payload = backupAdapter.fromJson(raw)
                ?: error("Invalid backup JSON format")
            require(payload.schemaVersion == 1) { "Unsupported backup schema version: ${payload.schemaVersion}" }

            AppLanguage.entries.firstOrNull { it.tag == payload.languageTag }?.let {
                preferencesRepository.setLanguage(it)
            }
            runCatching { ThemeMode.valueOf(payload.themeMode) }.getOrNull()?.let {
                preferencesRepository.setThemeMode(it)
            }
            preferencesRepository.saveGlobalPrintSettings(payload.globalPrintSettings)

            var restoredPrinters = 0
            for (dto in payload.printers) {
                if (dto.host.isBlank() || dto.port !in 1..65535) continue
                val entity = SavedPrinterEntity(
                    id = dto.id,
                    name = dto.name.ifBlank { dto.host },
                    host = dto.host,
                    port = dto.port,
                    protocol = runCatching { PrinterProtocol.valueOf(dto.protocol) }.getOrDefault(PrinterProtocol.IPP),
                    resourcePath = dto.resourcePath.ifBlank { "/ipp/print" },
                    manufacturer = dto.manufacturer,
                    model = dto.model,
                    discoverySource = runCatching { DiscoverySource.valueOf(dto.discoverySource) }.getOrDefault(DiscoverySource.MANUAL),
                    addedAt = dto.addedAt,
                    lastVerifiedAt = null,
                    lastSuccessfulConnectionAt = null,
                    lastConnectionStatus = ConnectionStatus.NOT_TESTED,
                    lastStatusDetail = null,
                    isDefault = dto.isDefault,
                    capabilitiesJson = dto.capabilitiesJson,
                    customSettingsJson = dto.customSettingsJson,
                    encryptedCredentials = null
                )
                printerRepository.savePrinter(entity)
                restoredPrinters++
            }

            var restoredJobs = 0
            for (jobDto in payload.printJobs) {
                val job = PrintJobEntity(
                    id = jobDto.id,
                    fileName = jobDto.fileName,
                    fileMimeType = jobDto.fileMimeType,
                    fileSizeBytes = jobDto.fileSizeBytes,
                    printerId = jobDto.printerId,
                    printerName = jobDto.printerName,
                    printPath = runCatching { PrintPath.valueOf(jobDto.printPath) }.getOrDefault(PrintPath.ANDROID_PRINT_FRAMEWORK),
                    createdAt = jobDto.createdAt,
                    updatedAt = jobDto.updatedAt,
                    settingsSummary = jobDto.settingsSummary,
                    copies = jobDto.copies.coerceAtLeast(1),
                    status = runCatching { PrintJobStatus.valueOf(jobDto.status) }.getOrDefault(PrintJobStatus.UNKNOWN),
                    statusDetail = jobDto.statusDetail,
                    errorMessage = jobDto.errorMessage,
                    externalJobId = jobDto.externalJobId,
                    externalJobUri = null
                )
                printJobRepository.upsertJob(job)
                restoredJobs++
            }

            diagnosticRepository.log(
                LogLevel.INFO,
                LogCategory.STORAGE,
                "Local backup restored",
                "Printers=$restoredPrinters, Jobs=$restoredJobs"
            )
            RestoreSummary(restoredPrinters = restoredPrinters, restoredJobs = restoredJobs)
        }.onFailure { err ->
            diagnosticRepository.log(
                LogLevel.ERROR,
                LogCategory.STORAGE,
                "Backup restore failed",
                err.message
            )
        }
    }

    private fun calculateDirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { calculateDirSize(it) } ?: 0L
    }
}
