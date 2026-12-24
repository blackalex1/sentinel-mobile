package com.xprox.sentinel.service.threats

import android.content.Context
import android.util.Log
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import java.io.File
import java.util.concurrent.ConcurrentHashMap

internal object ThreatForensicDispatcher {
    private const val TAG = "ThreatForensicDispatch"

    fun buildRecord(
        timestamp: Long,
        destinationIp: String,
        port: Int,
        protocol: String,
        ipLength: Int,
        ttl: Int,
        ipFlags: String,
        tcpFlags: String,
        tcpSeq: Long,
        tcpAck: Long,
        tcpWindow: Int,
        rawBytes: ByteArray?
    ): ConnectionRecord = ConnectionRecord(
        timestamp = timestamp,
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

    fun isStandardDnsOrWeb(destinationIp: String, port: Int): Boolean =
        port == 53 || port == 80 || port == 443 || port == 853 ||
            destinationIp == "8.8.8.8" || destinationIp == "8.8.4.4" ||
            destinationIp == "1.1.1.1" || destinationIp == "1.0.0.1" ||
            destinationIp.startsWith("2001:4860:") || destinationIp.startsWith("2606:4700:") ||
            destinationIp == "127.0.0.1" || destinationIp == "localhost"

    fun dispatchBlockedAttempt(
        context: Context,
        packageName: String,
        appName: String,
        destinationIp: String,
        port: Int,
        protocol: String,
        ipLength: Int,
        ttl: Int,
        ipFlags: String,
        tcpFlags: String,
        tcpSeq: Long,
        tcpAck: Long,
        tcpWindow: Int,
        rawBytes: ByteArray?,
        triggerTimes: ConcurrentHashMap<String, Long>,
        lastLogTimes: ConcurrentHashMap<String, Long>
    ) {
        val logKey = "$packageName:$destinationIp:$port"
        val lastTime = lastLogTimes[logKey] ?: 0L
        val currentTime = System.currentTimeMillis()
        if (currentTime - lastTime >= 1000L) {
            lastLogTimes[logKey] = currentTime
            ThreatForensics.logBlockedTraffic(
                context, packageName, appName, destinationIp, port,
                protocol = protocol, ipLength = ipLength, ttl = ttl,
                ipFlags = ipFlags, tcpFlags = tcpFlags, tcpSeq = tcpSeq,
                tcpAck = tcpAck, tcpWindow = tcpWindow
            )
        }

        val triggerTime = triggerTimes[packageName]
        if (triggerTime != null && System.currentTimeMillis() - triggerTime <= 300000L) {
            PacketForensics.writeTcpPayloadToPcap(
                context = context,
                packageName = packageName,
                srcIp = "10.0.0.2",
                srcPort = 0,
                dstIp = destinationIp,
                dstPort = port,
                seq = tcpSeq,
                ack = tcpAck,
                flags = 0x18.toByte(),
                payload = rawBytes ?: ByteArray(0),
                timestampMs = System.currentTimeMillis()
            )
        }
    }

    fun dispatchSystemFlagged(
        context: Context,
        packageName: String,
        appName: String,
        destinationIp: String,
        port: Int,
        tcpSeq: Long,
        tcpAck: Long,
        record: ConnectionRecord,
        triggerTime: Long,
        isNewlyFlagged: Boolean,
        flaggedSystemApps: MutableSet<String>,
        onUpdatedFlagged: (List<String>) -> Unit
    ) {
        if (isNewlyFlagged) {
            XrayProfilePersistence.saveFlaggedSystemApps(context, flaggedSystemApps)
            onUpdatedFlagged(flaggedSystemApps.toList())
        }

        ThreatForensics.generateForensicReport(
            context, packageName, appName, destinationIp, port, listOf(record), isSystemBypassed = true
        )

        try {
            val pcapFile = File(File(context.filesDir, "threats"), "report_${packageName}.pcap")
            if (isNewlyFlagged) pcapFile.delete()
            PacketForensics.writeTcpPayloadToPcap(
                context = context,
                packageName = packageName,
                srcIp = "10.0.0.2",
                srcPort = 0,
                dstIp = destinationIp,
                dstPort = port,
                seq = tcpSeq,
                ack = tcpAck,
                flags = 0x02.toByte(),
                payload = record.rawBytes ?: ByteArray(0),
                timestampMs = triggerTime
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to write system trigger flow to PCAP", e)
        }

        ThreatNotificationHelper.showSystemSecurityAlertNotification(context, appName, packageName, port)
    }

    fun dispatchNewQuarantine(
        context: Context,
        packageName: String,
        appName: String,
        destinationIp: String,
        port: Int,
        protocol: String,
        ipLength: Int,
        ttl: Int,
        ipFlags: String,
        tcpFlags: String,
        tcpSeq: Long,
        tcpAck: Long,
        tcpWindow: Int,
        record: ConnectionRecord,
        triggerTime: Long,
        blockedApps: MutableSet<String>,
        onUpdatedBlocked: (List<String>) -> Unit
    ) {
        XrayProfilePersistence.saveBlockedApps(context, blockedApps)
        onUpdatedBlocked(blockedApps.toList())

        ThreatForensics.generateForensicReport(
            context, packageName, appName, destinationIp, port, listOf(record), isSystemBypassed = false
        )

        ThreatForensics.logBlockedTraffic(
            context, packageName, appName, destinationIp, port, isTrigger = true,
            protocol = protocol, ipLength = ipLength, ttl = ttl,
            ipFlags = ipFlags, tcpFlags = tcpFlags, tcpSeq = tcpSeq,
            tcpAck = tcpAck, tcpWindow = tcpWindow
        )

        try {
            File(File(context.filesDir, "threats"), "report_${packageName}.pcap").delete()
            PacketForensics.writeTcpPayloadToPcap(
                context = context,
                packageName = packageName,
                srcIp = "10.0.0.2",
                srcPort = 0,
                dstIp = destinationIp,
                dstPort = port,
                seq = tcpSeq,
                ack = tcpAck,
                flags = 0x02.toByte(),
                payload = record.rawBytes ?: ByteArray(0),
                timestampMs = triggerTime
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to write trigger flow to PCAP", e)
        }

        ThreatNotificationHelper.showSecurityAlertNotification(context, appName, packageName)
    }
}
