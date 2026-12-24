package com.xprox.sentinel.log

import android.content.Context
import android.util.Log
import com.xprox.sentinel.config.persistence.SecurityAuditPrefs
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.core.models.AndroidLogEntry
import com.xprox.sentinel.core.models.PortShieldCatalogItem
import com.xprox.sentinel.service.threats.ThreatDetectionManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Coordinates connection security audit policy, native RingBuffer log ingestion, and disk session persistence.
 */
object LogManager {
    private const val TAG = "LogManager"

    private var activePortsSet: Set<Int> = emptySet()
    private var customPortsMap: Map<Int, String>? = null

    private val _logUpdatedFlow = MutableSharedFlow<Unit>(extraBufferCapacity = 64)
    val logUpdatedFlow: SharedFlow<Unit> = _logUpdatedFlow.asSharedFlow()

    private val _logSequenceFlow = MutableStateFlow(0L)
    val logSequenceFlow: StateFlow<Long> = _logSequenceFlow.asStateFlow()

    data class SessionInfo(
        val index: Int,
        val name: String,
        val exists: Boolean,
        val sizeBytes: Long,
        val logCount: Int
    )

    fun loadShieldMode(context: Context): String =
        SecurityAuditPrefs.loadShieldMode(context)

    fun saveShieldMode(context: Context, mode: String) {
        SecurityAuditPrefs.saveShieldMode(context, mode)
        syncPolicyWithNativeCore(context)
    }

    fun loadBlockThreshold(context: Context): Int =
        SecurityAuditPrefs.loadBlockThreshold(context)

    fun saveBlockThreshold(context: Context, threshold: Int) {
        SecurityAuditPrefs.saveBlockThreshold(context, threshold)
        syncPolicyWithNativeCore(context)
    }

    fun loadAutoPcap(context: Context): Boolean =
        SecurityAuditPrefs.loadAutoPcap(context)

    fun saveAutoPcap(context: Context, auto: Boolean) {
        SecurityAuditPrefs.saveAutoPcap(context, auto)
        syncPolicyWithNativeCore(context)
    }

    fun syncPolicyWithNativeCore(context: Context) {
        try {
            val mode = loadShieldMode(context)
            val blockThreshold = loadBlockThreshold(context)
            val autoPcap = loadAutoPcap(context)
            val activePorts = loadActivePorts(context).toList()
            val pcapDir = File(context.filesDir, "threat_pcaps").apply { mkdirs() }.absolutePath

            val json = JSONObject().apply {
                put("mode", mode)
                put("block_threshold", blockThreshold)
                put("pcap_threshold", 3)
                put("port_scan_threshold", 5)
                put("window_seconds", 30)
                put("auto_pcap_capture", autoPcap)
                put("pcap_directory", pcapDir)
                put("protected_ports", JSONArray(activePorts))
            }

            SentinelCore.configureSecurityPolicy(context, json.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Failed to sync policy with native core", e)
        }
    }

    fun loadCustomPorts(context: Context): Map<Int, String> {
        customPortsMap?.let { return it }
        val loaded = SecurityAuditPrefs.loadCustomPorts(context)
        customPortsMap = loaded
        return loaded
    }

    fun addCustomPort(context: Context, port: Int, serviceName: String) {
        val current = loadCustomPorts(context).toMutableMap()
        current[port] = serviceName
        customPortsMap = current
        SecurityAuditPrefs.saveCustomPorts(context, current)

        val active = loadActivePorts(context).toMutableSet()
        active.add(port)
        saveActivePorts(context, active)
    }

    fun deleteCustomPort(context: Context, port: Int) {
        val current = loadCustomPorts(context).toMutableMap()
        current.remove(port)
        customPortsMap = current
        SecurityAuditPrefs.saveCustomPorts(context, current)

        val active = loadActivePorts(context).toMutableSet()
        active.remove(port)
        saveActivePorts(context, active)
    }

    fun getSensitivePortCatalog(lang: String = "ru"): List<PortShieldCatalogItem> =
        SentinelCore.getPortShieldCatalog(lang)

    fun getAvailableSensitivePorts(lang: String = "en"): Map<Int, String> =
        getSensitivePortCatalog(lang).associate { it.port to "${it.name} (${it.protocol})" }

    val ALL_AVAILABLE_SENSITIVE_PORTS: Map<Int, String>
        get() = getAvailableSensitivePorts("en")

    fun loadActivePorts(context: Context): Set<Int> {
        if (activePortsSet.isNotEmpty()) return activePortsSet
        val loaded = SecurityAuditPrefs.loadActivePorts(context)
        activePortsSet = loaded
        return loaded
    }

    fun saveActivePorts(context: Context, ports: Set<Int>) {
        activePortsSet = ports
        SecurityAuditPrefs.saveActivePorts(context, ports)
        syncPolicyWithNativeCore(context)
    }

    fun logConnection(
        context: Context,
        packageName: String,
        appName: String,
        destinationIp: String,
        port: Int,
        protocol: String = "TCP",
        ipLength: Int = 0,
        ttl: Int = 0,
        ipFlags: String = "N/A",
        tcpFlags: String = "N/A",
        tcpSeq: Long = 0L,
        tcpAck: Long = 0L,
        tcpWindow: Int = 0,
        rawBytes: ByteArray? = null
    ) {
        val isThreatBlocked = ThreatDetectionManager.registerConnectionAttempt(
            context = context,
            packageName = packageName,
            appName = appName,
            destinationIp = destinationIp,
            port = port,
            protocol = protocol,
            ipLength = ipLength,
            ttl = ttl,
            ipFlags = ipFlags,
            tcpFlags = tcpFlags,
            tcpSeq = tcpSeq,
            tcpAck = tcpAck,
            tcpWindow = tcpWindow,
            rawBytes = rawBytes
        )

        val activePorts = loadActivePorts(context)
        val isSensitive = activePorts.contains(port)
        val service = ALL_AVAILABLE_SENSITIVE_PORTS[port] ?: "Unknown Service"
        val effectiveService = if (isThreatBlocked) "BLOCKED / BLACKHOLED" else service
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())

        try {
            SentinelCore.pushLog(
                AndroidLogEntry(
                    timestamp = System.currentTimeMillis(),
                    packageName = packageName,
                    appName = appName,
                    destinationIp = destinationIp,
                    destinationPort = port,
                    protocol = protocol,
                    serviceName = if (isThreatBlocked) "BLOCKED" else service,
                    action = if (isThreatBlocked) "block" else "direct",
                    threatType = if (isThreatBlocked) "THREAT" else "NONE"
                )
            )
        } catch (_: Throwable) {
            // Ignore native push error when library unavailable
        }
        _logSequenceFlow.update { it + 1L }
        _logUpdatedFlow.tryEmit(Unit)

        val saveAll = SecurityAuditPrefs.isSaveAllLogsEnabled(context)
        if (saveAll || (isSensitive && !isThreatBlocked) || isThreatBlocked) {
            ConnectionLogRepository.writeLogAsyncOrSync(
                context = context,
                timestamp = timestamp,
                appName = appName,
                packageName = packageName,
                destination = "$destinationIp:$port",
                port = port,
                service = effectiveService
            )
        }
    }

    fun readLogs(context: Context, sessionIndex: Int = 0): List<String> =
        ConnectionLogRepository.readLogs(context, sessionIndex)

    fun getSessionHistory(context: Context): List<SessionInfo> =
        ConnectionLogRepository.getSessionHistory(context)

    @Synchronized
    fun clearLogs(context: Context): Boolean = ConnectionLogRepository.clearDiskLogs(context)

    @Synchronized
    fun rotateLogs(context: Context) {
        LogRotator.rotateLogs(context)
    }

    fun getLogFilePath(context: Context): String = ConnectionLogRepository.getLogFilePath(context)
}
