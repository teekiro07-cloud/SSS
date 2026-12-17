package com.example.domain.model

data class SelectedDocument(
    val id: String,
    val uriString: String,
    val displayName: String,
    val mimeType: String,
    val extension: String,
    val fileSizeBytes: Long,
    val isValid: Boolean,
    val errorResId: Int? = null,
    val errorDetail: String? = null,
    val pageCount: Int? = null,
    val imageWidth: Int? = null,
    val imageHeight: Int? = null,
    val previewRotationDegrees: Int = 0
) {
    val isPdf: Boolean
        get() = mimeType.equals("application/pdf", ignoreCase = true) || extension.equals("pdf", ignoreCase = true)

    val isImage: Boolean
        get() = !isPdf && mimeType.startsWith("image/", ignoreCase = true)
}

data class ConnectionTestResult(
    val hostReachable: Boolean,
    val hostDetail: String,
    val serviceResponded: Boolean,
    val serviceDetail: String,
    val printPathReady: Boolean,
    val readyDetail: String,
    val status: ConnectionStatus,
    val capabilities: PrinterCapabilities? = null,
    val detectedName: String? = null,
    val detectedManufacturer: String? = null,
    val detectedModel: String? = null,
    val testedAt: Long = System.currentTimeMillis()
)

data class DiscoveredPrinterService(
    val serviceKey: String,
    val serviceName: String,
    val printerName: String?,
    val hostName: String?,
    val ipAddress: String?,
    val port: Int,
    val serviceType: String,
    val protocol: PrinterProtocol,
    val resourcePath: String,
    val manufacturer: String?,
    val model: String?,
    val discoveredAt: Long,
    val txtAttributes: Map<String, String> = emptyMap(),
    val testResult: ConnectionTestResult? = null,
    val isTesting: Boolean = false
)
