package com.xprox.sentinel.ui.screens.trafficlogs

import com.xprox.sentinel.core.models.AndroidLogEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrafficLogsDataHelperTest {

    @Test
    fun testFormatCoreVisualLogEntryMarksSensitiveAndBlockedTraffic() {
        val sensitive = AndroidLogEntry(
            timestamp = 1700000000000L,
            packageName = "com.sensitive.ssh",
            appName = "SSH Client",
            destinationIp = "203.0.113.4",
            destinationPort = 22,
            serviceName = "SSH"
        )
        val visualSensitive = formatCoreVisualLogEntry(sensitive, activePortsSet = setOf(22, 443))
        assertTrue(visualSensitive.isSensitive)
        assertEquals("com.sensitive.ssh", visualSensitive.packageName)
        assertTrue(visualSensitive.line.contains("[ALERT: SSH (Port 22)]"))
        assertTrue(visualSensitive.line.contains("203.0.113.4:22"))

        val regular = AndroidLogEntry(
            timestamp = 1700000000000L,
            packageName = "com.normal.chat",
            appName = "Chat",
            destinationIp = "203.0.113.5",
            destinationPort = 12345,
            serviceName = "Unknown Service"
        )
        val visualRegular = formatCoreVisualLogEntry(regular, activePortsSet = setOf(22, 443))
        assertFalse(visualRegular.isSensitive)
        assertTrue(visualRegular.line.contains("[INFO: Port 12345]"))
    }
}
