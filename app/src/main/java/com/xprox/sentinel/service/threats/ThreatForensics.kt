package com.xprox.sentinel.service.threats
import android.content.Context
import android.util.Log
import com.xprox.sentinel.service.threats.ThreatLogBuffer
import com.xprox.sentinel.service.threats.ThreatPackageInspector
import com.xprox.sentinel.service.threats.ThreatReportFormatter
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Facade for compiling and persisting security threat forensic reports and blocked traffic logs.
 */
object ThreatForensics {
    private const val TAG = "ThreatForensics"

    /**
     * Gathers extremely thorough, system-wide hardware, OS, and status metadata for security forensics.
     */
    fun getDeviceMetadata(context: Context): JSONObject {
        return ThreatLogBuffer.getDeviceMetadata(context)
    }

    /**
     * Gathers active process runtime specifications (PID, importance, memory usage) for threat forensics.
     */
    fun getTriggeringProcessMetadata(context: Context, packageName: String): JSONObject {
        return ThreatPackageInspector.getTriggeringProcessMetadata(context, packageName)
    }

    fun isPermissionDangerous(permission: String): Boolean {
        return ThreatPackageInspector.isPermissionDangerous(permission)
    }

    /**
     * Generates a thorough, structured JSON & text report containing rich package metadata.
     */
    fun generateForensicReport(
        context: Context,
        packageName: String,
        appName: String,
        destinationIp: String,
        port: Int,
        attempts: List<ConnectionRecord>,
        isSystemBypassed: Boolean = false
    ) {
        try {
            val directory = File(context.filesDir, "threats")
            if (!directory.exists()) {
                directory.mkdirs()
            }

            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val timestampStr = dateFormat.format(Date())
            val snapshot = ThreatPackageInspector.inspectPackage(context, packageName, dateFormat)
            val appSessionHistory = ThreatReportFormatter.collectAppSessionHistory(context, packageName)

            val jsonReport = ThreatReportFormatter.buildJsonReport(
                context = context,
                snapshot = snapshot,
                timestampStr = timestampStr,
                packageName = packageName,
                appName = appName,
                destinationIp = destinationIp,
                port = port,
                attempts = attempts,
                appSessionHistory = appSessionHistory,
                isSystemBypassed = isSystemBypassed,
                dateFormat = dateFormat
            )
            File(directory, "report_${packageName}.json")
                .writeText(jsonReport.toString(4), Charsets.UTF_8)

            val textReport = ThreatReportFormatter.buildTextReport(
                snapshot = snapshot,
                timestampStr = timestampStr,
                packageName = packageName,
                appName = appName,
                destinationIp = destinationIp,
                port = port,
                attempts = attempts,
                appSessionHistory = appSessionHistory,
                isSystemBypassed = isSystemBypassed,
                dateFormat = dateFormat
            )
            File(directory, "report_${packageName}.txt")
                .writeText(textReport, Charsets.UTF_8)

            Log.d(TAG, "Successfully generated forensic files for threat app: $packageName")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to compile forensic reports", e)
        }
    }

    fun logBlockedTraffic(
        context: Context,
        packageName: String,
        appName: String,
        destinationIp: String,
        port: Int,
        isTrigger: Boolean = false,
        protocol: String = "TCP",
        ipLength: Int = 0,
        ttl: Int = 0,
        ipFlags: String = "N/A",
        tcpFlags: String = "N/A",
        tcpSeq: Long = 0L,
        tcpAck: Long = 0L,
        tcpWindow: Int = 0
    ) {
        try {
            val directory = File(context.filesDir, "threats")
            if (!directory.exists()) {
                directory.mkdirs()
            }
            val logFile = File(directory, "threat_${packageName}.log")

            val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            val timestamp = dateFormat.format(Date())
            val packetDetails =
                "[$protocol (Flags: $tcpFlags, Seq: $tcpSeq, Ack: $tcpAck, Win: $tcpWindow) Size: $ipLength bytes, TTL: $ttl, IPFlags: $ipFlags]"

            val logLine = if (isTrigger) {
                "[$timestamp] [ALERT: THREAT TRIGGERED (Port $port)] App: $appName ($packageName) -> Dest: $destinationIp:$port $packetDetails (LIMIT EXCEEDED. TOTAL NETWORK BLACKHOLE APPLIED)\n"
            } else {
                "[$timestamp] [BLOCKED NETWORK PACKET (Port $port)] App: $appName ($packageName) -> Dest: $destinationIp:$port $packetDetails (ACCESS DENIED)\n"
            }

            FileOutputStream(logFile, true).use { stream ->
                stream.write(logLine.toByteArray(Charsets.UTF_8))
            }

            // Also append to the user-readable forensic text file if it's not the trigger
            if (!isTrigger) {
                writeToForensicReport(context, packageName, logLine)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to write isolated threat log", e)
        }
    }

    fun writeToForensicReport(context: Context, packageName: String, logLine: String) {
        try {
            val directory = File(context.filesDir, "threats")
            val textFile = File(directory, "report_${packageName}.txt")
            if (textFile.exists()) {
                FileOutputStream(textFile, true).use { stream ->
                    stream.write(logLine.toByteArray(Charsets.UTF_8))
                }
            }
        } catch (_: Exception) {
        }
    }

    fun deleteThreatReport(context: Context, packageName: String) {
        try {
            val directory = File(context.filesDir, "threats")
            File(directory, "threat_${packageName}.log").delete()
            File(directory, "report_${packageName}.json").delete()
            File(directory, "report_${packageName}.txt").delete()
            File(directory, "report_${packageName}.pcap").delete()
        } catch (_: Exception) {
        }
    }

    /**
     * Reads all logged blocked traffic for a given package name.
     */
    fun readThreatLogs(context: Context, packageName: String): List<String> {
        return try {
            val file = File(File(context.filesDir, "threats"), "threat_${packageName}.log")
            if (file.exists()) file.readLines(Charsets.UTF_8) else emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Returns the human-readable text forensic report path if it exists.
     */
    fun getForensicReportFile(context: Context, packageName: String): File? {
        val file = File(File(context.filesDir, "threats"), "report_${packageName}.txt")
        return if (file.exists()) file else null
    }

    /**
     * Returns the binary PCAP report path if it exists.
     */
    fun getPcapReportFile(context: Context, packageName: String): File? {
        val file = File(File(context.filesDir, "threats"), "report_${packageName}.pcap")
        return if (file.exists()) file else null
    }
}
