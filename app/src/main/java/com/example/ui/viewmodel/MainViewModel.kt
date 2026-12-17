package com.example.ui.viewmodel

import android.app.Activity
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.YaseenPrintApp
import com.example.data.local.db.DiagnosticLogEntity
import com.example.data.local.db.PrintJobEntity
import com.example.data.local.db.SavedPrinterEntity
import com.example.data.network.nsd.NetworkDiscoverySnapshot
import com.example.data.repository.RestoreSummary
import com.example.data.repository.StorageStats
import com.example.data.security.LocalCredentialCipher
import com.example.domain.model.AppLanguage
import com.example.domain.model.ConnectionStatus
import com.example.domain.model.ConnectionTestResult
import com.example.domain.model.DiscoveredPrinterService
import com.example.domain.model.DiscoverySource
import com.example.domain.model.LogCategory
import com.example.domain.model.LogLevel
import com.example.domain.model.PrintJobStatus
import com.example.domain.model.PrintPath
import com.example.domain.model.PrintSettings
import com.example.domain.model.PrinterCapabilities
import com.example.domain.model.PrinterProtocol
import com.example.domain.model.SelectedDocument
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class SystemReadiness(
    val printFrameworkAvailable: Boolean = false,
    val localNetworkConnected: Boolean = false
)

class MainViewModel(private val app: YaseenPrintApp) : ViewModel() {

    val language: StateFlow<AppLanguage> = app.preferencesRepository.languageFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppLanguage.ARABIC)

    val themeMode: StateFlow<ThemeMode> = app.preferencesRepository.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    val globalPrintSettings: StateFlow<PrintSettings> = app.preferencesRepository.globalPrintSettingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, PrintSettings())

    val savedPrinters: StateFlow<List<SavedPrinterEntity>> = app.printerRepository.allPrinters
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val defaultPrinter: StateFlow<SavedPrinterEntity?> = app.printerRepository.defaultPrinter
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val printerCount: StateFlow<Int> = app.printerRepository.printerCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val allJobs: StateFlow<List<PrintJobEntity>> = app.printJobRepository.allJobs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentJobs: StateFlow<List<PrintJobEntity>> = app.printJobRepository.recentJobs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val jobCount: StateFlow<Int> = app.printJobRepository.jobCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val recentLogs: StateFlow<List<DiagnosticLogEntity>> = app.diagnosticRepository.recentLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val discoverySnapshot: StateFlow<NetworkDiscoverySnapshot> = app.networkDiscoveryEngine.snapshot

    private val _selectedDocuments = MutableStateFlow<List<SelectedDocument>>(emptyList())
    val selectedDocuments: StateFlow<List<SelectedDocument>> = _selectedDocuments.asStateFlow()

    private val _selectedPrintPath = MutableStateFlow(PrintPath.ANDROID_PRINT_FRAMEWORK)
    val selectedPrintPath: StateFlow<PrintPath> = _selectedPrintPath.asStateFlow()

    private val _selectedTargetPrinterId = MutableStateFlow<String?>(null)
    val selectedTargetPrinterId: StateFlow<String?> = _selectedTargetPrinterId.asStateFlow()

    private val _activePrintSettings = MutableStateFlow(PrintSettings())
    val activePrintSettings: StateFlow<PrintSettings> = _activePrintSettings.asStateFlow()

    private val _isSendingJob = MutableStateFlow(false)
    val isSendingJob: StateFlow<Boolean> = _isSendingJob.asStateFlow()

    private val _systemReadiness = MutableStateFlow(SystemReadiness())
    val systemReadiness: StateFlow<SystemReadiness> = _systemReadiness.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats(0L, 0L))
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _transientMessage = MutableStateFlow<String?>(null)
    val transientMessage: StateFlow<String?> = _transientMessage.asStateFlow()

    private val _testingPrinterIds = MutableStateFlow<Set<String>>(emptySet())
    val testingPrinterIds: StateFlow<Set<String>> = _testingPrinterIds.asStateFlow()

    init {
        refreshSystemReadiness()
        refreshStorageStats()
        viewModelScope.launch {
            globalPrintSettings.collect { defaults ->
                if (_selectedTargetPrinterId.value == null) {
                    _activePrintSettings.value = defaults
                }
            }
        }
    }

    fun clearTransientMessage() {
        _transientMessage.value = null
    }

    fun showMessage(msg: String) {
        _transientMessage.value = msg
    }

    fun refreshSystemReadiness() {
        _systemReadiness.value = SystemReadiness(
            printFrameworkAvailable = app.androidPrintEngine.isPrintFrameworkAvailable(),
            localNetworkConnected = app.networkDiscoveryEngine.isLocalNetworkConnected()
        )
    }

    fun refreshStorageStats() {
        viewModelScope.launch {
            _storageStats.value = app.localBackupManager.getStorageStats()
        }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { app.preferencesRepository.setLanguage(lang) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { app.preferencesRepository.setThemeMode(mode) }
    }

    // ---- File Management ----

    fun addPickedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val inspected = uris.map { uri -> app.documentManager.inspectAndValidateUri(uri) }
            val current = _selectedDocuments.value.toMutableList()
            for (doc in inspected) {
                if (current.none { it.uriString == doc.uriString }) {
                    current.add(doc)
                }
            }
            _selectedDocuments.value = current
        }
    }

    fun replaceDocument(docId: String, newUri: Uri) {
        viewModelScope.launch {
            val replaced = app.documentManager.inspectAndValidateUri(newUri, existingId = docId)
            _selectedDocuments.value = _selectedDocuments.value.map {
                if (it.id == docId) replaced else it
            }
        }
    }

    fun removeDocumentFromJob(docId: String) {
        _selectedDocuments.value = _selectedDocuments.value.filterNot { it.id == docId }
    }

    fun rotateImagePreview(docId: String) {
        _selectedDocuments.value = _selectedDocuments.value.map { doc ->
            if (doc.id == docId && doc.isImage) {
                doc.copy(previewRotationDegrees = (doc.previewRotationDegrees + 90) % 360)
            } else {
                doc
            }
        }
    }

    fun revalidateDocument(docId: String) {
        val doc = _selectedDocuments.value.firstOrNull { it.id == docId } ?: return
        viewModelScope.launch {
            val checked = app.documentManager.inspectAndValidateUri(
                uri = Uri.parse(doc.uriString),
                existingId = doc.id,
                existingRotation = doc.previewRotationDegrees
            )
            _selectedDocuments.value = _selectedDocuments.value.map {
                if (it.id == docId) checked else it
            }
        }
    }

    // ---- Print Path & Settings ----

    fun selectPrintPath(path: PrintPath) {
        _selectedPrintPath.value = path
        if (path == PrintPath.DIRECT_IPP && _selectedTargetPrinterId.value == null) {
            val candidate = defaultPrinter.value?.takeIf { it.protocol != PrinterProtocol.RAW_SOCKET }
                ?: savedPrinters.value.firstOrNull { it.protocol != PrinterProtocol.RAW_SOCKET }
            if (candidate != null) {
                selectTargetPrinter(candidate.id)
            }
        }
    }

    fun selectTargetPrinter(printerId: String?) {
        _selectedTargetPrinterId.value = printerId
        viewModelScope.launch {
            val printer = printerId?.let { app.printerRepository.getPrinter(it) }
            val custom = printer?.let { app.printerRepository.parseCustomSettings(it.customSettingsJson) }
            _activePrintSettings.value = custom ?: app.preferencesRepository.getGlobalPrintSettingsOnce()
        }
    }

    fun updateActivePrintSettings(settings: PrintSettings) {
        _activePrintSettings.value = settings
    }

    fun savePrintSettings(printerId: String?, settings: PrintSettings, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            if (printerId.isNullOrBlank()) {
                app.preferencesRepository.saveGlobalPrintSettings(settings)
                if (_selectedTargetPrinterId.value == null) {
                    _activePrintSettings.value = settings
                }
            } else {
                app.printerRepository.savePrinterSettings(printerId, settings)
                if (_selectedTargetPrinterId.value == printerId) {
                    _activePrintSettings.value = settings
                }
            }
            onDone()
        }
    }

    fun resetPrintSettings(printerId: String?) {
        viewModelScope.launch {
            val defaults = PrintSettings()
            if (printerId.isNullOrBlank()) {
                app.preferencesRepository.resetGlobalPrintSettings()
            } else {
                app.printerRepository.savePrinterSettings(printerId, null)
            }
            _activePrintSettings.value = defaults
        }
    }

    fun parseCapabilities(json: String?): PrinterCapabilities? =
        app.printerRepository.parseCapabilities(json)

    fun parsePrinterSettings(json: String?): PrintSettings? =
        app.printerRepository.parseCustomSettings(json)

    // ---- NSD Discovery ----

    fun startDiscovery() {
        refreshSystemReadiness()
        app.networkDiscoveryEngine.startDiscovery(viewModelScope)
    }

    fun stopDiscovery() {
        app.networkDiscoveryEngine.stopDiscovery()
    }

    fun testDiscoveredService(service: DiscoveredPrinterService) {
        val targetHost = service.ipAddress ?: service.hostName ?: return
        viewModelScope.launch {
            app.networkDiscoveryEngine.updateDiscoveredService(service.copy(isTesting = true))
            val result = app.ippClient.testConnection(
                host = targetHost,
                port = service.port,
                protocol = service.protocol,
                resourcePath = service.resourcePath
            )
            app.networkDiscoveryEngine.updateDiscoveredService(
                service.copy(isTesting = false, testResult = result)
            )
        }
    }

    fun saveDiscoveredPrinter(service: DiscoveredPrinterService, onSaved: (SavedPrinterEntity) -> Unit = {}) {
        viewModelScope.launch {
            val targetHost = service.ipAddress ?: service.hostName ?: return@launch
            val testResult = service.testResult
            val entity = SavedPrinterEntity(
                id = UUID.randomUUID().toString(),
                name = service.printerName ?: service.serviceName,
                host = targetHost,
                port = service.port,
                protocol = service.protocol,
                resourcePath = service.resourcePath,
                manufacturer = service.manufacturer ?: testResult?.detectedManufacturer,
                model = service.model ?: testResult?.detectedModel,
                discoverySource = DiscoverySource.NSD,
                addedAt = System.currentTimeMillis(),
                lastVerifiedAt = testResult?.testedAt,
                lastSuccessfulConnectionAt = if (testResult?.status == ConnectionStatus.SERVICE_VERIFIED) {
                    testResult.testedAt
                } else {
                    null
                },
                lastConnectionStatus = testResult?.status ?: ConnectionStatus.NOT_TESTED,
                lastStatusDetail = testResult?.serviceDetail,
                isDefault = savedPrinters.value.isEmpty(),
                capabilitiesJson = app.printerRepository.encodeCapabilities(testResult?.capabilities),
                customSettingsJson = null
            )
            app.printerRepository.savePrinter(entity)
            app.diagnosticRepository.log(
                LogLevel.INFO,
                LogCategory.NSD,
                "Saved discovered printer: ${entity.name}",
                "${entity.host}:${entity.port} (${entity.protocol})"
            )
            onSaved(entity)
        }
    }

    // ---- Saved Printers & Manual Add/Edit ----

    suspend fun testManualConnection(
        host: String,
        port: Int,
        protocol: PrinterProtocol,
        resourcePath: String,
        username: String?,
        password: String?
    ): ConnectionTestResult {
        return app.ippClient.testConnection(
            host = host,
            port = port,
            protocol = protocol,
            resourcePath = resourcePath,
            username = username,
            password = password
        )
    }

    fun saveManualPrinter(
        existingId: String?,
        name: String,
        host: String,
        port: Int,
        protocol: PrinterProtocol,
        resourcePath: String,
        manufacturer: String?,
        model: String?,
        username: String?,
        password: String?,
        lastTestResult: ConnectionTestResult?,
        setAsDefault: Boolean,
        onSaved: (String) -> Unit
    ) {
        viewModelScope.launch {
            val existing = existingId?.let { app.printerRepository.getPrinter(it) }
            val id = existing?.id ?: UUID.randomUUID().toString()
            val encryptedCreds = if (!username.isNullOrBlank() || !password.isNullOrBlank()) {
                LocalCredentialCipher.encryptPair(username.orEmpty(), password.orEmpty())
            } else {
                existing?.encryptedCredentials
            }

            val cleanPath = resourcePath.trim().ifBlank {
                if (protocol == PrinterProtocol.RAW_SOCKET) "" else "/ipp/print"
            }.let { p -> if (p.isNotEmpty() && !p.startsWith("/")) "/$p" else p }

            // Never mark as connected just by entering IP — only if actually tested!
            val status = lastTestResult?.status ?: existing?.lastConnectionStatus ?: ConnectionStatus.NOT_TESTED
            val entity = SavedPrinterEntity(
                id = id,
                name = name.trim(),
                host = host.trim(),
                port = port,
                protocol = protocol,
                resourcePath = cleanPath,
                manufacturer = manufacturer?.trim()?.takeIf { it.isNotBlank() }
                    ?: lastTestResult?.detectedManufacturer,
                model = model?.trim()?.takeIf { it.isNotBlank() }
                    ?: lastTestResult?.detectedModel,
                discoverySource = existing?.discoverySource ?: DiscoverySource.MANUAL,
                addedAt = existing?.addedAt ?: System.currentTimeMillis(),
                lastVerifiedAt = lastTestResult?.testedAt ?: existing?.lastVerifiedAt,
                lastSuccessfulConnectionAt = if (lastTestResult?.status == ConnectionStatus.SERVICE_VERIFIED) {
                    lastTestResult.testedAt
                } else {
                    existing?.lastSuccessfulConnectionAt
                },
                lastConnectionStatus = status,
                lastStatusDetail = lastTestResult?.serviceDetail ?: existing?.lastStatusDetail,
                isDefault = setAsDefault || (existing?.isDefault == true) || savedPrinters.value.isEmpty(),
                capabilitiesJson = lastTestResult?.capabilities?.let {
                    app.printerRepository.encodeCapabilities(it)
                } ?: existing?.capabilitiesJson,
                customSettingsJson = existing?.customSettingsJson,
                encryptedCredentials = encryptedCreds
            )
            app.printerRepository.savePrinter(entity)
            onSaved(id)
        }
    }

    fun retestSavedPrinter(printerId: String) {
        viewModelScope.launch {
            val printer = app.printerRepository.getPrinter(printerId) ?: return@launch
            _testingPrinterIds.value = _testingPrinterIds.value + printerId
            try {
                val creds = LocalCredentialCipher.decryptPair(printer.encryptedCredentials)
                val result = app.ippClient.testConnection(
                    host = printer.host,
                    port = printer.port,
                    protocol = printer.protocol,
                    resourcePath = printer.resourcePath,
                    username = creds?.first,
                    password = creds?.second
                )
                app.printerRepository.updateConnectionTestResult(printerId, result)
            } finally {
                _testingPrinterIds.value = _testingPrinterIds.value - printerId
            }
        }
    }

    fun setDefaultPrinter(printerId: String) {
        viewModelScope.launch {
            app.printerRepository.setDefaultPrinter(printerId)
        }
    }

    fun deletePrinter(printerId: String) {
        viewModelScope.launch {
            app.printerRepository.deletePrinter(printerId)
            if (_selectedTargetPrinterId.value == printerId) {
                _selectedTargetPrinterId.value = null
            }
        }
    }

    // ---- Printing Execution & Job Tracking ----

    fun sendPrintJob(
        activity: Activity,
        document: SelectedDocument,
        onJobCreated: (String) -> Unit
    ) {
        if (_isSendingJob.value) return
        _isSendingJob.value = true

        viewModelScope.launch {
            try {
                // Re-validate document readability right before printing
                val rechecked = app.documentManager.inspectAndValidateUri(
                    uri = Uri.parse(document.uriString),
                    existingId = document.id,
                    existingRotation = document.previewRotationDegrees
                )
                _selectedDocuments.value = _selectedDocuments.value.map {
                    if (it.id == document.id) rechecked else it
                }
                if (!rechecked.isValid) {
                    _isSendingJob.value = false
                    return@launch
                }

                val path = _selectedPrintPath.value
                val settings = _activePrintSettings.value
                val now = System.currentTimeMillis()
                val jobId = UUID.randomUUID().toString()
                val summary = "${settings.paperSize.displayLabel} • ${settings.orientation.name} • ${settings.colorMode.name} • x${settings.copies}"

                if (path == PrintPath.ANDROID_PRINT_FRAMEWORK) {
                    val jobEntity = PrintJobEntity(
                        id = jobId,
                        fileName = rechecked.displayName,
                        fileMimeType = rechecked.mimeType,
                        fileSizeBytes = rechecked.fileSizeBytes,
                        printerId = null,
                        printerName = "Android Print Framework",
                        printPath = PrintPath.ANDROID_PRINT_FRAMEWORK,
                        createdAt = now,
                        updatedAt = now,
                        settingsSummary = summary,
                        copies = settings.copies,
                        status = PrintJobStatus.CREATED,
                        statusDetail = "Handing document to Android Print Framework",
                        errorMessage = null,
                        externalJobId = null,
                        externalJobUri = null
                    )
                    app.printJobRepository.upsertJob(jobEntity)
                    onJobCreated(jobId)

                    app.androidPrintEngine.startPrintJob(
                        activity = activity,
                        document = rechecked,
                        settings = settings,
                        scope = viewModelScope
                    ) { newStatus, detail, err, extId ->
                        viewModelScope.launch {
                            app.printJobRepository.updateJobStatus(
                                jobId = jobId,
                                status = newStatus,
                                statusDetail = detail,
                                errorMessage = err,
                                externalJobId = extId
                            )
                        }
                    }

                    // Observe Android PrintJob state briefly if active
                    viewModelScope.launch {
                        repeat(8) {
                            delay(2500L)
                            val current = app.printJobRepository.getJob(jobId) ?: return@launch
                            if (current.status in listOf(
                                    PrintJobStatus.COMPLETED,
                                    PrintJobStatus.FAILED,
                                    PrintJobStatus.CANCELLED
                                )
                            ) {
                                return@launch
                            }
                            if (!current.externalJobId.isNullOrBlank()) {
                                val (polledStatus, polledDetail) =
                                    app.androidPrintEngine.queryAndroidPrintJobStatus(current.externalJobId)
                                if (polledStatus != PrintJobStatus.UNKNOWN && polledStatus != current.status) {
                                    app.printJobRepository.updateJobStatus(
                                        jobId = jobId,
                                        status = polledStatus,
                                        statusDetail = polledDetail
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val targetPrinter = _selectedTargetPrinterId.value?.let {
                        app.printerRepository.getPrinter(it)
                    }
                    if (targetPrinter == null) {
                        _isSendingJob.value = false
                        return@launch
                    }
                    val jobEntity = PrintJobEntity(
                        id = jobId,
                        fileName = rechecked.displayName,
                        fileMimeType = rechecked.mimeType,
                        fileSizeBytes = rechecked.fileSizeBytes,
                        printerId = targetPrinter.id,
                        printerName = targetPrinter.name,
                        printPath = if (targetPrinter.protocol == PrinterProtocol.IPPS) PrintPath.DIRECT_IPP else PrintPath.DIRECT_IPP,
                        createdAt = now,
                        updatedAt = now,
                        settingsSummary = summary,
                        copies = settings.copies,
                        status = PrintJobStatus.SENDING,
                        statusDetail = "Sending via ${targetPrinter.protocol.name} to ${targetPrinter.host}:${targetPrinter.port}",
                        errorMessage = null,
                        externalJobId = null,
                        externalJobUri = null
                    )
                    app.printJobRepository.upsertJob(jobEntity)
                    onJobCreated(jobId)

                    val caps = app.printerRepository.parseCapabilities(targetPrinter.capabilitiesJson)
                    val outcome = app.ippClient.printDocument(
                        printer = targetPrinter,
                        document = rechecked,
                        settings = settings,
                        knownCapabilities = caps
                    )
                    app.printJobRepository.updateJobStatus(
                        jobId = jobId,
                        status = outcome.status,
                        statusDetail = outcome.statusDetail,
                        errorMessage = outcome.errorMessage,
                        externalJobId = outcome.externalJobId,
                        externalJobUri = outcome.externalJobUri
                    )

                    if (outcome.status == PrintJobStatus.ACCEPTED || outcome.status == PrintJobStatus.PROCESSING) {
                        viewModelScope.launch {
                            repeat(4) {
                                delay(3000L)
                                val current = app.printJobRepository.getJob(jobId) ?: return@launch
                                if (current.status in listOf(
                                        PrintJobStatus.COMPLETED,
                                        PrintJobStatus.FAILED,
                                        PrintJobStatus.CANCELLED
                                    )
                                ) return@launch
                                refreshPrintJobStatus(jobId)
                            }
                        }
                    }
                }
            } finally {
                _isSendingJob.value = false
                refreshStorageStats()
            }
        }
    }

    fun refreshPrintJobStatus(jobId: String) {
        viewModelScope.launch {
            val job = app.printJobRepository.getJob(jobId) ?: return@launch
            if (job.printPath == PrintPath.ANDROID_PRINT_FRAMEWORK) {
                val (status, detail) = app.androidPrintEngine.queryAndroidPrintJobStatus(job.externalJobId)
                app.printJobRepository.updateJobStatus(jobId, status, detail)
            } else {
                val printer = job.printerId?.let { app.printerRepository.getPrinter(it) }
                if (printer == null) {
                    app.printJobRepository.updateJobStatus(jobId, PrintJobStatus.UNKNOWN, "Printer record removed")
                    return@launch
                }
                val outcome = app.ippClient.queryJobStatus(printer, job.externalJobId, job.externalJobUri)
                app.printJobRepository.updateJobStatus(
                    jobId = jobId,
                    status = outcome.status,
                    statusDetail = outcome.statusDetail,
                    errorMessage = outcome.errorMessage
                )
            }
        }
    }

    fun cancelPrintJob(jobId: String) {
        viewModelScope.launch {
            val job = app.printJobRepository.getJob(jobId) ?: return@launch
            if (job.printPath == PrintPath.ANDROID_PRINT_FRAMEWORK) {
                val cancelled = app.androidPrintEngine.cancelAndroidPrintJob(job.externalJobId)
                if (cancelled) {
                    app.printJobRepository.updateJobStatus(jobId, PrintJobStatus.CANCELLED, "Cancelled in Android PrintManager")
                }
            } else {
                val printer = job.printerId?.let { app.printerRepository.getPrinter(it) } ?: return@launch
                val res = app.ippClient.cancelJob(printer, job.externalJobId, job.externalJobUri)
                if (res.getOrDefault(false)) {
                    app.printJobRepository.updateJobStatus(jobId, PrintJobStatus.CANCELLED, "Cancelled via IPP Cancel-Job")
                }
            }
        }
    }

    fun deleteJobRecord(jobId: String) {
        viewModelScope.launch { app.printJobRepository.deleteJob(jobId) }
    }

    fun clearAllJobHistory() {
        viewModelScope.launch { app.printJobRepository.clearAllJobs() }
    }

    // ---- Storage, Backup & Diagnostics ----

    fun clearTempCache(onCleared: () -> Unit = {}) {
        viewModelScope.launch {
            app.localBackupManager.clearTempCache()
            refreshStorageStats()
            onCleared()
        }
    }

    fun clearDiagnosticLogs() {
        viewModelScope.launch { app.diagnosticRepository.clearLogs() }
    }

    fun exportBackup(uri: Uri, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = app.localBackupManager.exportToUri(uri)
            onResult(res)
        }
    }

    fun restoreBackup(uri: Uri, onResult: (Result<RestoreSummary>) -> Unit) {
        viewModelScope.launch {
            val res = app.localBackupManager.restoreFromUri(uri)
            refreshStorageStats()
            onResult(res)
        }
    }

    fun exportDiagnosticsReport(uri: Uri, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val logs = app.diagnosticRepository.getAllLogsOnce()
                    val printers = app.printerRepository.getAllPrintersOnce()
                    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
                    val report = buildString {
                        appendLine("=== Yaseen Library Print - Diagnostics Report ===")
                        appendLine("Generated: ${sdf.format(Date())}")
                        appendLine("PrintManager Available: ${app.androidPrintEngine.isPrintFrameworkAvailable()}")
                        appendLine("Local Network (Wi-Fi/LAN) Connected: ${app.networkDiscoveryEngine.isLocalNetworkConnected()}")
                        appendLine("Saved Printers: ${printers.size}")
                        printers.forEach { p ->
                            appendLine(" - ${p.name} | ${p.protocol}://${p.host}:${p.port}${p.resourcePath} | status=${p.lastConnectionStatus} | mfg=${p.manufacturer ?: "-"} | model=${p.model ?: "-"}")
                        }
                        appendLine()
                        appendLine("=== Technical Logs (${logs.size}) ===")
                        logs.forEach { l ->
                            appendLine("[${sdf.format(Date(l.timestamp))}] [${l.level}] [${l.category}] ${l.message} ${l.technicalDetails?.let { "| $it" } ?: ""}")
                        }
                    }
                    app.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(report.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("Cannot open output file")
                }
            }
            onResult(res)
        }
    }

    class Factory(private val app: YaseenPrintApp) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(app) as T
        }
    }
}
