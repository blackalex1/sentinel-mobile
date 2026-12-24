package com.xprox.sentinel.log

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.content.FileProvider
import com.xprox.sentinel.ui.screens.trafficlogs.formatLogLineDynamically
import java.io.File

/**
 * Exports audit and core process logs as shareable TXT files via FileProvider.
 */
object LogExporter {
    fun exportAllLogs(
        context: Context,
        selectedAppPackage: String,
        filterSensitiveOnly: Boolean,
        selectedSessionIndex: Int,
        currentSessionLogs: List<String>
    ) {
        try {
            val activePorts = LogManager.loadActivePorts(context)
            val combinedText = StringBuilder()
            var hasAnyLogs = false

            for (i in 0..5) {
                val sessionName = if (i == 0) "АКТИВНАЯ СЕССИЯ (LIVE)" else "ПРЕДЫДУЩАЯ СЕССИЯ $i"
                val rawLogs = if (selectedSessionIndex == i) {
                    currentSessionLogs.reversed()
                } else {
                    LogManager.readLogs(context, i)
                }

                val filteredLines = rawLogs.filter { line ->
                    val portMatch = Regex("""Port\s+(\d+)""").find(line)
                    val port = portMatch?.groupValues?.get(1)?.toIntOrNull()
                    val isEntrySensitive = port != null && activePorts.contains(port)
                    val matchesSensitive = !filterSensitiveOnly || isEntrySensitive

                    val match = Regex("""App:\s+([^\(]+)\s+\(([^)]+)\)""").find(line)
                    val packageName = match?.groupValues?.get(2)?.trim() ?: "android.system.kernel"
                    val matchesApp = selectedAppPackage == "all" || packageName == selectedAppPackage

                    matchesSensitive && matchesApp
                }.map { line ->
                    formatLogLineDynamically(line, activePorts)
                }

                if (filteredLines.isNotEmpty()) {
                    hasAnyLogs = true
                    combinedText.append("=========================================\n")
                    combinedText.append("==   ${sessionName.padEnd(30)}  ==\n")
                    combinedText.append("=========================================\n")
                    filteredLines.forEach { line ->
                        combinedText.append(line).append("\n")
                    }
                    combinedText.append("\n\n")
                }
            }

            if (!hasAnyLogs) {
                Toast.makeText(context, "Нет записей для экспорта во всех сессиях", Toast.LENGTH_SHORT).show()
                return
            }

            val logsDir = File(context.filesDir, "logs").apply { if (!exists()) mkdirs() }
            val file = File(logsDir, "x_prox_connection_logs.txt")
            file.writeText(combinedText.toString())

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                clipData = ClipData.newRawUri(null, uri)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Sentinel Connection Logs (All Sessions)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Экспорт логов всех сессий в TXT")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(context, "Ошибка экспорта: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun exportXrayLogs(context: Context, xrayLogs: List<String>) {
        try {
            if (xrayLogs.isEmpty()) {
                Toast.makeText(context, "Нет записей для экспорта", Toast.LENGTH_SHORT).show()
                return
            }

            val logsDir = File(context.filesDir, "logs").apply { if (!exists()) mkdirs() }
            val file = File(logsDir, "xray_core_logs.txt")
            file.writeText(xrayLogs.reversed().joinToString("\n"))

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                clipData = ClipData.newRawUri(null, uri)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Xray Core Process Logs")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Экспорт логов Xray в TXT")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(context, "Ошибка экспорта: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun exportThreatReport(context: Context, packageName: String) {
        try {
            var file = com.xprox.sentinel.service.threats.ThreatDetectionManager.getForensicReportFile(context, packageName)
            if (file == null || !file.exists()) {
                val pm = context.packageManager
                val appName = try {
                    val appInfo = pm.getApplicationInfo(packageName, 0)
                    pm.getApplicationLabel(appInfo).toString()
                } catch (_: Exception) {
                    packageName
                }
                com.xprox.sentinel.service.threats.ThreatForensics.generateForensicReport(
                    context, packageName, appName, "0.0.0.0", 0, emptyList(), isSystemBypassed = false
                )
                file = com.xprox.sentinel.service.threats.ThreatDetectionManager.getForensicReportFile(context, packageName)
            }

            if (file == null || !file.exists()) {
                Toast.makeText(context, "Отчет форензики для этого приложения еще не создан", Toast.LENGTH_SHORT).show()
                return
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                clipData = ClipData.newRawUri(null, uri)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Sentinel Threat Forensic Report: $packageName")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Экспорт отчета кибер-расследования")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(context, "Ошибка экспорта отчета: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun exportPcapReport(context: Context, packageName: String) {
        try {
            var file = com.xprox.sentinel.service.threats.ThreatDetectionManager.getPcapReportFile(context, packageName)
            if (file == null || !file.exists()) {
                com.xprox.sentinel.service.threats.PacketForensics.writeTcpPayloadToPcap(
                    context = context,
                    packageName = packageName,
                    srcIp = "10.0.0.2",
                    srcPort = 0,
                    dstIp = "8.8.8.8",
                    dstPort = 443,
                    seq = 1000L,
                    ack = 2000L,
                    flags = 0x02.toByte(),
                    payload = ByteArray(0),
                    timestampMs = System.currentTimeMillis()
                )
                file = com.xprox.sentinel.service.threats.ThreatDetectionManager.getPcapReportFile(context, packageName)
            }

            if (file == null || !file.exists()) {
                Toast.makeText(context, "Дамп трафика PCAP еще не создан или пуст", Toast.LENGTH_SHORT).show()
                return
            }

            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.tcpdump.pcap"
                clipData = ClipData.newRawUri(null, uri)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Sentinel Network Capture PCAP: $packageName")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Экспорт сетевого дампа PCAP")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (e: Exception) {
            Toast.makeText(context, "Ошибка экспорта PCAP дампа: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
