package com.example.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.ConnectionStatus
import com.example.domain.model.DiscoverySource
import com.example.domain.model.LogCategory
import com.example.domain.model.LogLevel
import com.example.domain.model.PrintJobStatus
import com.example.domain.model.PrintPath
import com.example.domain.model.PrinterProtocol

@Entity(tableName = "saved_printers")
data class SavedPrinterEntity(
    @PrimaryKey val id: String,
    val name: String,
    val host: String,
    val port: Int,
    val protocol: PrinterProtocol,
    val resourcePath: String,
    val manufacturer: String?,
    val model: String?,
    val discoverySource: DiscoverySource,
    val addedAt: Long,
    val lastVerifiedAt: Long?,
    val lastSuccessfulConnectionAt: Long?,
    val lastConnectionStatus: ConnectionStatus,
    val lastStatusDetail: String?,
    val isDefault: Boolean,
    val capabilitiesJson: String?,
    val customSettingsJson: String?,
    val encryptedCredentials: String? = null
)

@Entity(tableName = "print_jobs")
data class PrintJobEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val fileMimeType: String,
    val fileSizeBytes: Long,
    val printerId: String?,
    val printerName: String,
    val printPath: PrintPath,
    val createdAt: Long,
    val updatedAt: Long,
    val settingsSummary: String,
    val copies: Int,
    val status: PrintJobStatus,
    val statusDetail: String?,
    val errorMessage: String?,
    val externalJobId: String?,
    val externalJobUri: String?
)

@Entity(tableName = "diagnostic_logs")
data class DiagnosticLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long,
    val level: LogLevel,
    val category: LogCategory,
    val message: String,
    val technicalDetails: String?
)
