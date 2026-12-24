package com.xprox.sentinel.service.downloader

import android.content.Context
import android.content.SharedPreferences
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import java.io.File
import java.nio.file.Files

class XrayCoreDownloaderTest {

    private lateinit var mockContext: Context
    private lateinit var mockPrefs: SharedPreferences
    private lateinit var mockEditor: SharedPreferences.Editor
    private val prefMap = mutableMapOf<String, Any>()

    @Before
    fun setUp() {
        mockContext = mock(Context::class.java)
        mockPrefs = mock(SharedPreferences::class.java)
        mockEditor = mock(SharedPreferences.Editor::class.java)

        prefMap.clear()

        `when`(mockContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mockPrefs)
        `when`(mockPrefs.edit()).thenReturn(mockEditor)

        `when`(mockEditor.putBoolean(anyString(), anyBoolean())).thenAnswer { invocation ->
            val key = invocation.getArgument<String>(0)
            val value = invocation.getArgument<Boolean>(1)
            prefMap[key] = value
            mockEditor
        }
        `when`(mockEditor.putString(anyString(), any())).thenAnswer { invocation ->
            val key = invocation.getArgument<String>(0)
            val value = invocation.getArgument<String?>(1)
            if (value != null) prefMap[key] = value
            mockEditor
        }

        `when`(mockPrefs.getBoolean(anyString(), anyBoolean())).thenAnswer { invocation ->
            val key = invocation.getArgument<String>(0)
            val defaultVal = invocation.getArgument<Boolean>(1)
            (prefMap[key] as? Boolean) ?: defaultVal
        }
        `when`(mockPrefs.getString(anyString(), any())).thenAnswer { invocation ->
            val key = invocation.getArgument<String>(0)
            val defaultVal = invocation.getArgument<String?>(1)
            (prefMap[key] as? String) ?: defaultVal
        }
    }

    @Test
    fun testSentinelCoreArtifactCatalogAndVersionTags() {
        assertTrue(com.xprox.sentinel.core.SentinelCore.isPrereleaseTag("v26.3.27-pre1"))
        assertFalse(com.xprox.sentinel.core.SentinelCore.isPrereleaseTag("v26.3.27"))
        val cmpFourPart = com.xprox.sentinel.core.SentinelCore.compareVersions("v0.0.0.5-beta", "v0.0.0.4-beta")
        assertTrue("4-part beta tags must be recognized as valid versions", cmpFourPart.validA && cmpFourPart.validB)
        assertTrue("v0.0.0.5-beta must be newer than v0.0.0.4-beta", cmpFourPart.isNewer)

        val progress = com.xprox.sentinel.core.SentinelCore.getDownloadProgress("xray")
        assertFalse(progress.active)

        val catalog = com.xprox.sentinel.core.SentinelCore.getPortShieldCatalog("ru")
        assertEquals("Full 20-port catalog must come from SentinelCore", 20, catalog.size)
        assertTrue(catalog.any { it.port == 853 })

        val badPin = com.xprox.sentinel.core.SentinelCore.fetchCertPinSha256("", 443)
        assertFalse(badPin.success)
        assertTrue(com.xprox.sentinel.core.SentinelCore.validateRuleOrConfig("2001:db8::/32").first)
        assertFalse(com.xprox.sentinel.core.SentinelCore.validateRuleOrConfig("not_an_ip/99").first)
    }

    @Test
    fun testDatabaseStatusViaSentinelCore() {
        val tempRoot = Files.createTempDirectory("xray_db_test").toFile()
        try {
            val binDir = File(tempRoot, "bin").apply { mkdirs() }
            File(binDir, "geoip.dat").writeBytes(ByteArray(2048))
            File(binDir, "geosite.dat").writeBytes(ByteArray(4096))
            `when`(mockContext.filesDir).thenReturn(tempRoot)

            val status = XrayCoreDownloader.getDatabaseStatus(mockContext)
            assertTrue(status.geoipExists)
            assertTrue(status.geositeExists)
            assertTrue(status.isComplete)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun testBundledXrayInfoVersionGeneratedAtCompileTime() {
        val version = XrayCoreDownloader.getBundledVersion()
        assertTrue("Bundled Xray version must be populated at compile time: $version", version.startsWith("v"))
        assertEquals(version, XrayCoreDownloader.getInstalledVersion(mockContext))
    }
}
