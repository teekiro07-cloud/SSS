package com.example.data.network.ipp

import android.content.Context
import android.net.Uri
import com.example.data.files.DocumentManager
import com.example.data.local.db.SavedPrinterEntity
import com.example.data.repository.DiagnosticRepository
import com.example.data.security.LocalCredentialCipher
import com.example.domain.model.ConnectionStatus
import com.example.domain.model.ConnectionTestResult
import com.example.domain.model.DuplexModeOption
import com.example.domain.model.LogCategory
import com.example.domain.model.LogLevel
import com.example.domain.model.PageRangeMode
import com.example.domain.model.PrintJobStatus
import com.example.domain.model.PrintSettings
import com.example.domain.model.PrinterCapabilities
import com.example.domain.model.PrinterProtocol
import com.example.domain.model.SelectedDocument
import com.example.domain.print.PageRangeParser
import com.example.domain.print.PageRangeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.SSLException

data class IppPrintOutcome(
    val status: PrintJobStatus,
    val statusDetail: String,
    val errorMessage: String? = null,
    val externalJobId: String? = null,
    val externalJobUri: String? = null
)

class IppClient(
    private val context: Context,
    private val documentManager: DocumentManager,
    private val diagnosticRepository: DiagnosticRepository
) {
    private val requestIdCounter = AtomicInteger(100)

    // Strict TLS certificate verification is preserved for IPPS (default OkHttp SSLSocketFactory)
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(35, TimeUnit.SECONDS)
        .build()

    fun buildHttpUrl(host: String, port: Int, protocol: PrinterProtocol, resourcePath: String): String {
        val scheme = if (protocol == PrinterProtocol.IPPS) "https" else "http"
        val cleanHost = if (host.contains(":") && !host.startsWith("[")) "[$host]" else host.trim()
        val path = if (resourcePath.startsWith("/")) resourcePath else "/$resourcePath"
        return "$scheme://$cleanHost:$port$path"
    }

    fun buildIppUri(host: String, port: Int, protocol: PrinterProtocol, resourcePath: String): String {
        val scheme = if (protocol == PrinterProtocol.IPPS) "ipps" else "ipp"
        val cleanHost = if (host.contains(":") && !host.startsWith("[")) "[$host]" else host.trim()
        val path = if (resourcePath.startsWith("/")) resourcePath else "/$resourcePath"
        return "$scheme://$cleanHost:$port$path"
    }

    suspend fun testConnection(
        host: String,
        port: Int,
        protocol: PrinterProtocol,
        resourcePath: String,
        username: String? = null,
        password: String? = null
    ): ConnectionTestResult = withContext(Dispatchers.IO) {
        val trimmedHost = host.trim()
        val cleanPath = resourcePath.trim().ifBlank { "/ipp/print" }.let {
            if (it.startsWith("/")) it else "/$it"
        }

        // Step 1: Real TCP socket reachability check
        val tcpResult = runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(trimmedHost, port), 4000)
            }
        }
        if (tcpResult.isFailure) {
            val err = tcpResult.exceptionOrNull()
            val isTimeout = err is SocketTimeoutException
            val status = if (isTimeout) ConnectionStatus.TIMEOUT else ConnectionStatus.UNREACHABLE
            val detail = when (err) {
                is UnknownHostException -> "DNS resolution failed for $trimmedHost"
                is SocketTimeoutException -> "TCP connection timed out ($trimmedHost:$port)"
                else -> err?.message ?: "TCP connection refused/unreachable ($trimmedHost:$port)"
            }
            diagnosticRepository.log(LogLevel.WARN, LogCategory.CONNECTION, "Host connection check failed", detail)
            return@withContext ConnectionTestResult(
                hostReachable = false,
                hostDetail = detail,
                serviceResponded = false,
                serviceDetail = "Skipped (host unreachable)",
                printPathReady = false,
                readyDetail = detail,
                status = status
            )
        }

        if (protocol == PrinterProtocol.RAW_SOCKET) {
            diagnosticRepository.log(
                LogLevel.INFO,
                LogCategory.CONNECTION,
                "RAW TCP port reachable, direct printing unsupported",
                "$trimmedHost:$port"
            )
            return@withContext ConnectionTestResult(
                hostReachable = true,
                hostDetail = "TCP port $port reachable on $trimmedHost",
                serviceResponded = false,
                serviceDetail = "RAW/9100 does not provide capability negotiation or status confirmation",
                printPathReady = false,
                readyDetail = "RAW Socket is not supported for direct PDF/image printing; use IPP/IPPS or Android Print Framework",
                status = ConnectionStatus.PROTOCOL_UNSUPPORTED
            )
        }

        // Step 2: Real IPP Get-Printer-Attributes query
        val httpUrl = buildHttpUrl(trimmedHost, port, protocol, cleanPath)
        val ippUri = buildIppUri(trimmedHost, port, protocol, cleanPath)

        val packet = IppPacketBuilder(
            operationId = IppConstants.OP_GET_PRINTER_ATTRIBUTES,
            requestId = requestIdCounter.incrementAndGet()
        )
            .startGroup(IppConstants.TAG_OPERATION_ATTRIBUTES)
            .addStringAttr(IppConstants.VALUE_CHARSET, "attributes-charset", "utf-8")
            .addStringAttr(IppConstants.VALUE_NATURAL_LANG, "attributes-natural-language", "en")
            .addStringAttr(IppConstants.VALUE_URI, "printer-uri", ippUri)
            .addStringListAttr(
                IppConstants.VALUE_KEYWORD,
                "requested-attributes",
                listOf(
                    "printer-name",
                    "printer-make-and-model",
                    "printer-info",
                    "printer-state",
                    "printer-state-reasons",
                    "document-format-supported",
                    "media-supported",
                    "color-supported",
                    "print-color-mode-supported",
                    "sides-supported",
                    "copies-supported",
                    "media-source-supported",
                    "print-quality-supported",
                    "ipp-versions-supported",
                    "uri-authentication-supported",
                    "marker-names",
                    "marker-levels"
                )
            )
            .build()

        val httpResult = executeIppRequest(httpUrl, packet, username, password)
        return@withContext httpResult.fold(
            onSuccess = { (httpCode, response) ->
                if (httpCode == 401 || httpCode == 403) {
                    diagnosticRepository.log(LogLevel.WARN, LogCategory.IPP, "IPP HTTP auth required", "$httpUrl -> HTTP $httpCode")
                    ConnectionTestResult(
                        hostReachable = true,
                        hostDetail = "TCP $trimmedHost:$port reachable",
                        serviceResponded = true,
                        serviceDetail = "HTTP $httpCode Authentication Required",
                        printPathReady = false,
                        readyDetail = "Printer requires HTTP credentials",
                        status = ConnectionStatus.AUTH_REQUIRED
                    )
                } else if (httpCode !in 200..299 || response == null) {
                    diagnosticRepository.log(LogLevel.WARN, LogCategory.IPP, "IPP endpoint did not return valid IPP", "$httpUrl -> HTTP $httpCode")
                    ConnectionTestResult(
                        hostReachable = true,
                        hostDetail = "TCP $trimmedHost:$port reachable",
                        serviceResponded = false,
                        serviceDetail = "HTTP $httpCode (not an active IPP endpoint at $cleanPath)",
                        printPathReady = false,
                        readyDetail = "Check resource path (e.g. /ipp/print) or printer IPP settings",
                        status = ConnectionStatus.HOST_REACHABLE_ONLY
                    )
                } else if (!response.isSuccess) {
                    val desc = response.statusDescription()
                    diagnosticRepository.log(LogLevel.WARN, LogCategory.IPP, "IPP returned error status", "$httpUrl -> $desc")
                    ConnectionTestResult(
                        hostReachable = true,
                        hostDetail = "TCP $trimmedHost:$port reachable",
                        serviceResponded = true,
                        serviceDetail = "IPP responded with $desc",
                        printPathReady = false,
                        readyDetail = "Service returned IPP status $desc",
                        status = ConnectionStatus.HOST_REACHABLE_ONLY
                    )
                } else {
                    val caps = IppPacketParser.extractCapabilities(response)
                    val detectedName = response.getFirstString("printer-name")
                        ?: response.getFirstString("printer-info")
                    val makeAndModel = response.getFirstString("printer-make-and-model")
                    val detectedMfg = makeAndModel?.substringBefore(' ')?.takeIf { it.isNotBlank() }
                    diagnosticRepository.log(
                        LogLevel.INFO,
                        LogCategory.IPP,
                        "IPP service verified",
                        "$ippUri formats=${caps.supportedDocumentFormats.joinToString()}"
                    )
                    ConnectionTestResult(
                        hostReachable = true,
                        hostDetail = "TCP $trimmedHost:$port reachable",
                        serviceResponded = true,
                        serviceDetail = "IPP ${response.majorVersion}.${response.minorVersion} (${response.statusDescription()})",
                        printPathReady = true,
                        readyDetail = if (caps.supportedDocumentFormats.isNotEmpty()) {
                            "Accepted formats: ${caps.supportedDocumentFormats.joinToString(", ")}"
                        } else {
                            "IPP service verified (formats list not advertised)"
                        },
                        status = ConnectionStatus.SERVICE_VERIFIED,
                        capabilities = caps,
                        detectedName = detectedName,
                        detectedManufacturer = detectedMfg,
                        detectedModel = makeAndModel
                    )
                }
            },
            onFailure = { err ->
                val isTimeout = err is SocketTimeoutException
                val isTls = err is SSLException
                val detail = if (isTls) {
                    "IPPS TLS certificate verification failed: ${err.message}"
                } else {
                    err.message ?: "IPP request failed"
                }
                diagnosticRepository.log(LogLevel.ERROR, LogCategory.IPP, "IPP connection failed", detail)
                ConnectionTestResult(
                    hostReachable = true,
                    hostDetail = "TCP $trimmedHost:$port reachable",
                    serviceResponded = false,
                    serviceDetail = detail,
                    printPathReady = false,
                    readyDetail = detail,
                    status = if (isTimeout) ConnectionStatus.TIMEOUT else ConnectionStatus.HOST_REACHABLE_ONLY
                )
            }
        )
    }

    suspend fun printDocument(
        printer: SavedPrinterEntity,
        document: SelectedDocument,
        settings: PrintSettings,
        knownCapabilities: PrinterCapabilities?,
        sessionUsername: String? = null,
        sessionPassword: String? = null
    ): IppPrintOutcome = withContext(Dispatchers.IO) {
        if (printer.protocol == PrinterProtocol.RAW_SOCKET) {
            return@withContext IppPrintOutcome(
                status = PrintJobStatus.FAILED,
                statusDetail = "RAW Socket is not supported for direct PDF/image printing",
                errorMessage = "Unsupported protocol: RAW_SOCKET"
            )
        }

        val savedCreds = LocalCredentialCipher.decryptPair(printer.encryptedCredentials)
        val authUser = sessionUsername?.takeIf { it.isNotBlank() } ?: savedCreds?.first
        val authPass = sessionPassword?.takeIf { it.isNotBlank() } ?: savedCreds?.second

        // Probe live capabilities if missing
        val caps = knownCapabilities ?: run {
            val probe = testConnection(
                host = printer.host,
                port = printer.port,
                protocol = printer.protocol,
                resourcePath = printer.resourcePath,
                username = authUser,
                password = authPass
            )
            if (probe.status != ConnectionStatus.SERVICE_VERIFIED) {
                return@withContext IppPrintOutcome(
                    status = PrintJobStatus.FAILED,
                    statusDetail = probe.serviceDetail,
                    errorMessage = probe.readyDetail
                )
            }
            probe.capabilities
        }

        val supportedFormats = caps?.supportedDocumentFormats?.map { it.lowercase() }.orEmpty()
        val uri = Uri.parse(document.uriString)
        val tempFilesToClean = mutableListOf<File>()

        try {
            // Prepare payload and choose an actually supported document-format
            val (payloadBytes, sendMime) = preparePayloadForIpp(
                uri = uri,
                document = document,
                settings = settings,
                supportedFormats = supportedFormats,
                tempFilesToClean = tempFilesToClean
            )

            val httpUrl = buildHttpUrl(printer.host, printer.port, printer.protocol, printer.resourcePath)
            val ippUri = buildIppUri(printer.host, printer.port, printer.protocol, printer.resourcePath)

            val builder = IppPacketBuilder(
                operationId = IppConstants.OP_PRINT_JOB,
                requestId = requestIdCounter.incrementAndGet()
            )
                .startGroup(IppConstants.TAG_OPERATION_ATTRIBUTES)
                .addStringAttr(IppConstants.VALUE_CHARSET, "attributes-charset", "utf-8")
                .addStringAttr(IppConstants.VALUE_NATURAL_LANG, "attributes-natural-language", "en")
                .addStringAttr(IppConstants.VALUE_URI, "printer-uri", ippUri)
                .addStringAttr(IppConstants.VALUE_NAME_WITHOUT_LANG, "requesting-user-name", "YaseenPrint")
                .addStringAttr(IppConstants.VALUE_NAME_WITHOUT_LANG, "job-name", document.displayName)
                .addStringAttr(IppConstants.VALUE_MIME_MEDIA_TYPE, "document-format", sendMime)
                .startGroup(IppConstants.TAG_JOB_ATTRIBUTES)
                .addIntAttr(IppConstants.VALUE_INTEGER, "copies", settings.copies.coerceAtLeast(1))

            // Only attach attributes verified/supported or safe standard attributes
            if (caps == null || caps.supportedMediaRaw.isEmpty() ||
                caps.supportedMediaRaw.any { it.equals(settings.paperSize.pwgMediaName, ignoreCase = true) }
            ) {
                builder.addStringAttr(IppConstants.VALUE_KEYWORD, "media", settings.paperSize.pwgMediaName)
            }

            if (settings.duplexMode != DuplexModeOption.NONE &&
                (caps == null || caps.supportedSides.any { it.equals(settings.duplexMode.ippSides, ignoreCase = true) })
            ) {
                builder.addStringAttr(IppConstants.VALUE_KEYWORD, "sides", settings.duplexMode.ippSides)
            } else if (settings.duplexMode == DuplexModeOption.NONE &&
                (caps == null || caps.supportedSides.any { it.equals("one-sided", ignoreCase = true) })
            ) {
                builder.addStringAttr(IppConstants.VALUE_KEYWORD, "sides", "one-sided")
            }

            if (caps != null && caps.supportedColorModes.any { it.equals(settings.colorMode.ippColorMode, ignoreCase = true) }) {
                builder.addStringAttr(IppConstants.VALUE_KEYWORD, "print-color-mode", settings.colorMode.ippColorMode)
            }

            if (!settings.selectedTray.isNullOrBlank() &&
                caps != null && caps.supportedTrays.contains(settings.selectedTray)
            ) {
                builder.addStringAttr(IppConstants.VALUE_KEYWORD, "media-source", settings.selectedTray)
            }

            builder.addIntAttr(IppConstants.VALUE_ENUM, "orientation-requested", settings.orientation.ippValue)

            if (caps == null || caps.supportedQualities.isEmpty() ||
                caps.supportedQualities.contains(settings.quality.ippQuality)
            ) {
                builder.addIntAttr(IppConstants.VALUE_ENUM, "print-quality", settings.quality.ippQuality)
            }

            val packet = builder.build(payloadBytes)
            val result = executeIppRequest(httpUrl, packet, authUser, authPass)

            result.fold(
                onSuccess = { (httpCode, response) ->
                    if (httpCode == 401 || httpCode == 403) {
                        IppPrintOutcome(
                            status = PrintJobStatus.FAILED,
                            statusDetail = "HTTP $httpCode authentication failed",
                            errorMessage = "Authentication required by printer"
                        )
                    } else if (httpCode !in 200..299 || response == null) {
                        IppPrintOutcome(
                            status = PrintJobStatus.FAILED,
                            statusDetail = "HTTP $httpCode",
                            errorMessage = "Invalid HTTP response ($httpCode)"
                        )
                    } else if (!response.isSuccess) {
                        val desc = response.statusDescription()
                        val msg = response.getFirstString("status-message") ?: desc
                        diagnosticRepository.log(LogLevel.ERROR, LogCategory.IPP, "IPP Print-Job rejected", "$desc: $msg")
                        IppPrintOutcome(
                            status = PrintJobStatus.FAILED,
                            statusDetail = desc,
                            errorMessage = msg
                        )
                    } else {
                        val jobId = response.getFirstInt("job-id")?.toString()
                        val jobUri = response.getFirstString("job-uri")
                        val jobStateCode = response.getFirstInt("job-state")
                        val jobReasons = response.getStrings("job-state-reasons").joinToString(", ")
                        val mappedStatus = mapIppJobState(jobStateCode, defaultWhenAccepted = PrintJobStatus.ACCEPTED)
                        diagnosticRepository.log(
                            LogLevel.INFO,
                            LogCategory.IPP,
                            "IPP Print-Job accepted",
                            "jobId=$jobId, state=$jobStateCode, reasons=$jobReasons"
                        )
                        IppPrintOutcome(
                            status = mappedStatus,
                            statusDetail = "IPP ${response.statusDescription()}" +
                                (if (jobReasons.isNotBlank()) " ($jobReasons)" else ""),
                            externalJobId = jobId,
                            externalJobUri = jobUri
                        )
                    }
                },
                onFailure = { err ->
                    diagnosticRepository.log(LogLevel.ERROR, LogCategory.IPP, "IPP Print-Job transport error", err.message)
                    IppPrintOutcome(
                        status = PrintJobStatus.FAILED,
                        statusDetail = err.message ?: "Transport error",
                        errorMessage = err.message
                    )
                }
            )
        } catch (t: Throwable) {
            diagnosticRepository.log(LogLevel.ERROR, LogCategory.IPP, "IPP job preparation error", t.message)
            IppPrintOutcome(
                status = PrintJobStatus.FAILED,
                statusDetail = t.message ?: "Job preparation failed",
                errorMessage = t.message
            )
        } finally {
            tempFilesToClean.forEach { runCatching { it.delete() } }
        }
    }

    suspend fun queryJobStatus(
        printer: SavedPrinterEntity,
        externalJobId: String?,
        externalJobUri: String?
    ): IppPrintOutcome = withContext(Dispatchers.IO) {
        val jobIdInt = externalJobId?.toIntOrNull()
        if (jobIdInt == null && externalJobUri.isNullOrBlank()) {
            return@withContext IppPrintOutcome(
                status = PrintJobStatus.UNKNOWN,
                statusDetail = "No IPP job-id or job-uri recorded"
            )
        }
        val savedCreds = LocalCredentialCipher.decryptPair(printer.encryptedCredentials)
        val httpUrl = buildHttpUrl(printer.host, printer.port, printer.protocol, printer.resourcePath)
        val ippUri = buildIppUri(printer.host, printer.port, printer.protocol, printer.resourcePath)

        val builder = IppPacketBuilder(
            operationId = IppConstants.OP_GET_JOB_ATTRIBUTES,
            requestId = requestIdCounter.incrementAndGet()
        ).startGroup(IppConstants.TAG_OPERATION_ATTRIBUTES)
            .addStringAttr(IppConstants.VALUE_CHARSET, "attributes-charset", "utf-8")
            .addStringAttr(IppConstants.VALUE_NATURAL_LANG, "attributes-natural-language", "en")

        if (!externalJobUri.isNullOrBlank()) {
            builder.addStringAttr(IppConstants.VALUE_URI, "job-uri", externalJobUri)
        } else {
            builder.addStringAttr(IppConstants.VALUE_URI, "printer-uri", ippUri)
                .addIntAttr(IppConstants.VALUE_INTEGER, "job-id", jobIdInt!!)
        }
        builder.addStringListAttr(
            IppConstants.VALUE_KEYWORD,
            "requested-attributes",
            listOf("job-id", "job-state", "job-state-reasons", "job-impressions-completed")
        )

        val result = executeIppRequest(httpUrl, builder.build(), savedCreds?.first, savedCreds?.second)
        result.fold(
            onSuccess = { (httpCode, response) ->
                if (httpCode !in 200..299 || response == null || !response.isSuccess) {
                    IppPrintOutcome(
                        status = PrintJobStatus.UNKNOWN,
                        statusDetail = response?.statusDescription() ?: "HTTP $httpCode",
                        externalJobId = externalJobId,
                        externalJobUri = externalJobUri
                    )
                } else {
                    val stateCode = response.getFirstInt("job-state")
                    val reasons = response.getStrings("job-state-reasons").joinToString(", ")
                    val impressions = response.getFirstInt("job-impressions-completed")
                    val mapped = mapIppJobState(stateCode, defaultWhenAccepted = PrintJobStatus.UNKNOWN)
                    val detail = buildString {
                        append("job-state=${stateCode ?: "?"}")
                        if (reasons.isNotBlank()) append(" ($reasons)")
                        if (impressions != null) append(", pages=$impressions")
                    }
                    IppPrintOutcome(
                        status = mapped,
                        statusDetail = detail,
                        externalJobId = externalJobId,
                        externalJobUri = externalJobUri
                    )
                }
            },
            onFailure = { err ->
                IppPrintOutcome(
                    status = PrintJobStatus.UNKNOWN,
                    statusDetail = err.message ?: "Query failed",
                    externalJobId = externalJobId,
                    externalJobUri = externalJobUri
                )
            }
        )
    }

    suspend fun cancelJob(
        printer: SavedPrinterEntity,
        externalJobId: String?,
        externalJobUri: String?
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val jobIdInt = externalJobId?.toIntOrNull()
            require(jobIdInt != null || !externalJobUri.isNullOrBlank()) { "Missing job reference" }
            val savedCreds = LocalCredentialCipher.decryptPair(printer.encryptedCredentials)
            val httpUrl = buildHttpUrl(printer.host, printer.port, printer.protocol, printer.resourcePath)
            val ippUri = buildIppUri(printer.host, printer.port, printer.protocol, printer.resourcePath)

            val builder = IppPacketBuilder(
                operationId = IppConstants.OP_CANCEL_JOB,
                requestId = requestIdCounter.incrementAndGet()
            ).startGroup(IppConstants.TAG_OPERATION_ATTRIBUTES)
                .addStringAttr(IppConstants.VALUE_CHARSET, "attributes-charset", "utf-8")
                .addStringAttr(IppConstants.VALUE_NATURAL_LANG, "attributes-natural-language", "en")

            if (!externalJobUri.isNullOrBlank()) {
                builder.addStringAttr(IppConstants.VALUE_URI, "job-uri", externalJobUri)
            } else {
                builder.addStringAttr(IppConstants.VALUE_URI, "printer-uri", ippUri)
                    .addIntAttr(IppConstants.VALUE_INTEGER, "job-id", jobIdInt!!)
            }

            val (httpCode, response) = executeIppRequest(
                httpUrl,
                builder.build(),
                savedCreds?.first,
                savedCreds?.second
            ).getOrThrow()

            httpCode in 200..299 && response?.isSuccess == true
        }
    }

    private suspend fun preparePayloadForIpp(
        uri: Uri,
        document: SelectedDocument,
        settings: PrintSettings,
        supportedFormats: List<String>,
        tempFilesToClean: MutableList<File>
    ): Pair<ByteArray, String> {
        val acceptsAll = supportedFormats.isEmpty() || "application/octet-stream" in supportedFormats

        if (document.isPdf) {
            val acceptsPdf = acceptsAll || "application/pdf" in supportedFormats
            require(acceptsPdf) {
                "Printer does not advertise application/pdf support (${supportedFormats.joinToString()})"
            }
            val totalPages = document.pageCount ?: 1
            if (settings.pageRangeMode == PageRangeMode.ALL) {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Cannot read PDF bytes")
                return bytes to "application/pdf"
            } else {
                val resolved = PageRangeParser.resolvePages(
                    mode = settings.pageRangeMode,
                    singlePage = settings.singlePageNumber,
                    customRangeText = settings.customPageRangeText,
                    totalPages = totalPages
                )
                val valid = resolved as? PageRangeResult.Valid
                    ?: throw IllegalArgumentException((resolved as PageRangeResult.Invalid).reason)
                val subsetFile = documentManager.createSubsetPdfFile(uri, valid.zeroBasedPages).getOrThrow()
                tempFilesToClean.add(subsetFile)
                return subsetFile.readBytes() to "application/pdf"
            }
        } else {
            val rawMime = document.mimeType.lowercase()
            val directlyAccepted = acceptsAll || rawMime in supportedFormats
            if (directlyAccepted && document.previewRotationDegrees % 360 == 0) {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Cannot read image bytes")
                return bytes to rawMime
            }
            // Convert WEBP or rotated image into PNG or PDF depending on what printer supports
            if ("image/png" in supportedFormats || acceptsAll) {
                val pngFile = documentManager.convertImageToPngFile(uri, document.previewRotationDegrees).getOrThrow()
                tempFilesToClean.add(pngFile)
                return pngFile.readBytes() to "image/png"
            }
            if ("application/pdf" in supportedFormats) {
                val pdfFile = documentManager.convertImageToPdfFile(
                    uri = uri,
                    pageWidthPts = 595,
                    pageHeightPts = 842,
                    rotationDegrees = document.previewRotationDegrees
                ).getOrThrow()
                tempFilesToClean.add(pdfFile)
                return pdfFile.readBytes() to "application/pdf"
            }
            throw IllegalArgumentException(
                "Printer does not support $rawMime or PNG/PDF fallback (${supportedFormats.joinToString()})"
            )
        }
    }

    private fun executeIppRequest(
        httpUrl: String,
        payload: ByteArray,
        username: String?,
        password: String?
    ): Result<Pair<Int, IppParsedResponse?>> = runCatching {
        val reqBuilder = Request.Builder()
            .url(httpUrl)
            .post(payload.toRequestBody("application/ipp".toMediaType()))
            .header("Accept", "application/ipp")

        if (!username.isNullOrBlank() || !password.isNullOrBlank()) {
            reqBuilder.header("Authorization", Credentials.basic(username.orEmpty(), password.orEmpty()))
        }

        httpClient.newCall(reqBuilder.build()).execute().use { resp ->
            val code = resp.code
            val bodyBytes = resp.body?.bytes()
            val parsed = if (bodyBytes != null && bodyBytes.size >= 8) {
                runCatching { IppPacketParser.parse(bodyBytes) }.getOrNull()
            } else {
                null
            }
            code to parsed
        }
    }

    private fun mapIppJobState(stateCode: Int?, defaultWhenAccepted: PrintJobStatus): PrintJobStatus = when (stateCode) {
        3 -> PrintJobStatus.ACCEPTED // pending
        4 -> PrintJobStatus.PENDING // pending-held
        5 -> PrintJobStatus.PROCESSING // processing
        6 -> PrintJobStatus.PROCESSING // processing-stopped
        7 -> PrintJobStatus.CANCELLED // canceled
        8 -> PrintJobStatus.FAILED // aborted
        9 -> PrintJobStatus.COMPLETED // completed
        else -> defaultWhenAccepted
    }
}
