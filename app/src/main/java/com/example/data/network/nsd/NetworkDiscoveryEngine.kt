package com.example.data.network.nsd

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import com.example.data.repository.DiagnosticRepository
import com.example.domain.model.DiscoveredPrinterService
import com.example.domain.model.LogCategory
import com.example.domain.model.LogLevel
import com.example.domain.model.PrinterProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

enum class DiscoveryState {
    IDLE,
    SEARCHING,
    FINISHED_WITH_RESULTS,
    FINISHED_EMPTY,
    NO_NETWORK,
    FAILED
}

data class NetworkDiscoverySnapshot(
    val state: DiscoveryState = DiscoveryState.IDLE,
    val services: List<DiscoveredPrinterService> = emptyList(),
    val errorDetail: String? = null
)

class NetworkDiscoveryEngine(
    private val context: Context,
    private val diagnosticRepository: DiagnosticRepository
) {
    private val nsdManager: NsdManager? by lazy {
        context.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    }

    private val _snapshot = MutableStateFlow(NetworkDiscoverySnapshot())
    val snapshot: StateFlow<NetworkDiscoverySnapshot> = _snapshot.asStateFlow()

    private val discoveredMap = ConcurrentHashMap<String, DiscoveredPrinterService>()
    private val activeListeners = mutableListOf<NsdManager.DiscoveryListener>()
    private var resolveChannel: Channel<Pair<NsdServiceInfo, PrinterProtocol>>? = null
    private var resolveWorkerJob: Job? = null
    private var timeoutJob: Job? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    fun isLocalNetworkConnected(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun startDiscovery(scope: CoroutineScope, timeoutMs: Long = 15_000L) {
        stopDiscovery()

        if (!isLocalNetworkConnected()) {
            _snapshot.value = NetworkDiscoverySnapshot(
                state = DiscoveryState.NO_NETWORK,
                services = emptyList()
            )
            scope.launch {
                diagnosticRepository.log(LogLevel.WARN, LogCategory.NSD, "NSD skipped: no Wi-Fi/LAN connection")
            }
            return
        }

        val manager = nsdManager
        if (manager == null) {
            _snapshot.value = NetworkDiscoverySnapshot(
                state = DiscoveryState.FAILED,
                errorDetail = "NsdManager unavailable on this device"
            )
            return
        }

        discoveredMap.clear()
        _snapshot.value = NetworkDiscoverySnapshot(state = DiscoveryState.SEARCHING, services = emptyList())

        acquireMulticastLock()

        val queue = Channel<Pair<NsdServiceInfo, PrinterProtocol>>(Channel.UNLIMITED)
        resolveChannel = queue

        resolveWorkerJob = scope.launch(Dispatchers.IO) {
            for ((info, protocol) in queue) {
                resolveSingleService(manager, info, protocol, scope)
            }
        }

        val targets = listOf(
            "_ipp._tcp." to PrinterProtocol.IPP,
            "_ipps._tcp." to PrinterProtocol.IPPS,
            "_pdl-datastream._tcp." to PrinterProtocol.RAW_SOCKET
        )

        scope.launch {
            diagnosticRepository.log(LogLevel.INFO, LogCategory.NSD, "Started NSD discovery for IPP, IPPS, PDL")
        }

        var startedAny = false
        for ((serviceType, protocol) in targets) {
            val listener = createDiscoveryListener(serviceType, protocol, queue, scope)
            val started = runCatching {
                manager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
            }
            if (started.isSuccess) {
                activeListeners.add(listener)
                startedAny = true
            } else {
                val errMsg = started.exceptionOrNull()?.message ?: "discoverServices failed"
                scope.launch {
                    diagnosticRepository.log(LogLevel.ERROR, LogCategory.NSD, "NSD start failed for $serviceType", errMsg)
                }
            }
        }

        if (!startedAny) {
            stopDiscovery()
            _snapshot.value = NetworkDiscoverySnapshot(
                state = DiscoveryState.FAILED,
                errorDetail = "Unable to start DNS-SD discovery"
            )
            return
        }

        timeoutJob = scope.launch {
            delay(timeoutMs)
            finishDiscovery()
        }
    }

    fun stopDiscovery() {
        timeoutJob?.cancel()
        timeoutJob = null

        val manager = nsdManager
        if (manager != null) {
            activeListeners.forEach { listener ->
                runCatching { manager.stopServiceDiscovery(listener) }
            }
        }
        activeListeners.clear()
        resolveChannel?.close()
        resolveChannel = null
        resolveWorkerJob?.cancel()
        resolveWorkerJob = null
        releaseMulticastLock()

        val current = _snapshot.value
        if (current.state == DiscoveryState.SEARCHING) {
            val services = discoveredMap.values.sortedByDescending { it.discoveredAt }
            _snapshot.value = current.copy(
                state = if (services.isEmpty()) DiscoveryState.FINISHED_EMPTY else DiscoveryState.FINISHED_WITH_RESULTS,
                services = services
            )
        }
    }

    fun updateDiscoveredService(updated: DiscoveredPrinterService) {
        discoveredMap[updated.serviceKey] = updated
        _snapshot.value = _snapshot.value.copy(
            services = discoveredMap.values.sortedByDescending { it.discoveredAt }
        )
    }

    private fun finishDiscovery() {
        stopDiscovery()
    }

    private fun createDiscoveryListener(
        serviceType: String,
        protocol: PrinterProtocol,
        queue: Channel<Pair<NsdServiceInfo, PrinterProtocol>>,
        scope: CoroutineScope
    ): NsdManager.DiscoveryListener = object : NsdManager.DiscoveryListener {
        override fun onDiscoveryStarted(regType: String) {}

        override fun onServiceFound(serviceInfo: NsdServiceInfo) {
            queue.trySend(serviceInfo to protocol)
        }

        override fun onServiceLost(serviceInfo: NsdServiceInfo) {
            val key = "${serviceInfo.serviceName}|$serviceType"
            discoveredMap.remove(key)
            _snapshot.value = _snapshot.value.copy(
                services = discoveredMap.values.sortedByDescending { it.discoveredAt }
            )
        }

        override fun onDiscoveryStopped(serviceType: String) {}

        override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
            scope.launch {
                diagnosticRepository.log(
                    LogLevel.ERROR,
                    LogCategory.NSD,
                    "onStartDiscoveryFailed ($serviceType)",
                    "errorCode=$errorCode"
                )
            }
        }

        override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveSingleService(
        manager: NsdManager,
        serviceInfo: NsdServiceInfo,
        protocol: PrinterProtocol,
        scope: CoroutineScope
    ) {
        kotlinx.coroutines.suspendCancellableCoroutine<Unit> { cont ->
            val listener = object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                    scope.launch {
                        diagnosticRepository.log(
                            LogLevel.WARN,
                            LogCategory.NSD,
                            "NSD resolve failed for ${info.serviceName}",
                            "errorCode=$errorCode"
                        )
                    }
                    if (cont.isActive) cont.resumeWith(Result.success(Unit))
                }

                override fun onServiceResolved(resolved: NsdServiceInfo) {
                    val txt = mutableMapOf<String, String>()
                    resolved.attributes?.forEach { (k, v) ->
                        if (v != null) txt[k] = String(v, Charsets.UTF_8)
                    }
                    val rp = txt["rp"]?.let { if (it.startsWith("/")) it else "/$it" }
                        ?: if (protocol == PrinterProtocol.RAW_SOCKET) "" else "/ipp/print"
                    val model = txt["ty"] ?: txt["usb_MDL"] ?: txt["product"]?.trim('(', ')')
                    val mfg = txt["usb_MFG"]
                    val ip = resolved.host?.hostAddress
                    val hostName = resolved.host?.canonicalHostName?.takeIf { it != ip }
                    val key = "${resolved.serviceName}|${resolved.serviceType}"

                    val entry = DiscoveredPrinterService(
                        serviceKey = key,
                        serviceName = resolved.serviceName,
                        printerName = txt["note"]?.takeIf { it.isNotBlank() } ?: resolved.serviceName,
                        hostName = hostName,
                        ipAddress = ip,
                        port = resolved.port,
                        serviceType = resolved.serviceType,
                        protocol = protocol,
                        resourcePath = rp,
                        manufacturer = mfg,
                        model = model,
                        discoveredAt = System.currentTimeMillis(),
                        txtAttributes = txt
                    )
                    discoveredMap[key] = entry
                    _snapshot.value = _snapshot.value.copy(
                        services = discoveredMap.values.sortedByDescending { it.discoveredAt }
                    )
                    scope.launch {
                        diagnosticRepository.log(
                            LogLevel.INFO,
                            LogCategory.NSD,
                            "Resolved ${resolved.serviceName}",
                            "${ip ?: hostName}:${resolved.port} (${resolved.serviceType})"
                        )
                    }
                    if (cont.isActive) cont.resumeWith(Result.success(Unit))
                }
            }
            val started = runCatching { manager.resolveService(serviceInfo, listener) }
            if (started.isFailure && cont.isActive) {
                cont.resumeWith(Result.success(Unit))
            }
        }
    }

    private fun acquireMulticastLock() {
        runCatching {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            if (multicastLock == null && wifiManager != null) {
                multicastLock = wifiManager.createMulticastLock("YaseenPrintNsdLock").apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
    }
}
