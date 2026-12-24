package com.xprox.sentinel.config

import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import com.xprox.sentinel.config.model.LocalProxyCredentials
import com.xprox.sentinel.config.model.ServerProfile
import com.xprox.sentinel.service.vpn.VpnManagerService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.util.concurrent.ConcurrentHashMap

class AppRoutingPolicyTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var mockContext: Context
    private lateinit var prefsMap: MutableMap<String, FakeSharedPreferences>

    private val installed = listOf(
        "org.telegram.messenger",
        "com.google.android.youtube",
        "com.bank.app",
        "com.browser.app"
    )

    @Before
    fun setUp() {
        XrayProfilePersistence.resetCacheForTesting()
        VpnManagerService.isBypassMode = true
        VpnManagerService.allowedAppsList = emptyList()
        VpnManagerService.blockedAppsList = emptyList()

        prefsMap = ConcurrentHashMap()
        mockContext = mock(Context::class.java)
        val mockPm = mock(PackageManager::class.java)
        `when`(mockContext.filesDir).thenReturn(tempFolder.root)
        `when`(mockContext.packageName).thenReturn("com.xprox.sentinel")
        `when`(mockContext.packageManager).thenReturn(mockPm)
        `when`(mockContext.applicationContext).thenReturn(mockContext)
        `when`(mockContext.getSharedPreferences(anyString(), anyInt())).thenAnswer { invocation ->
            val name = invocation.getArgument<String>(0)
            prefsMap.getOrPut(name) { FakeSharedPreferences() }
        }
    }

    @After
    fun tearDown() {
        XrayProfilePersistence.resetCacheForTesting()
        VpnManagerService.isBypassMode = true
        VpnManagerService.allowedAppsList = emptyList()
        VpnManagerService.blockedAppsList = emptyList()
    }

    @Test
    fun allDirectThenSelectTwoProxyApps_switchesToSelectionModeAndProxiesOnlySelected() {
        val (bypassAfterAllDirect, allDirectActions) = AppRoutingPolicy.setAllAppsAction(
            context = mockContext,
            targetAction = AppRoutingPolicy.ACTION_DIRECT,
            installedPackages = installed
        )

        assertFalse(bypassAfterAllDirect)
        assertTrue(allDirectActions.values.all { it == AppRoutingPolicy.ACTION_DIRECT })
        assertFalse(XrayProfilePersistence.loadBypassMode(mockContext))
        assertTrue(XrayProfilePersistence.loadAllowedApps(mockContext).isEmpty())
        assertFalse(VpnManagerService.isBypassMode)
        assertTrue(VpnManagerService.allowedAppsList.isEmpty())

        AppRoutingPolicy.setAppAction(
            context = mockContext,
            packageName = "org.telegram.messenger",
            action = AppRoutingPolicy.ACTION_PROXY,
            installedPackages = installed
        )
        val (bypassAfterPick, actionsAfterPick) = AppRoutingPolicy.setAppAction(
            context = mockContext,
            packageName = "com.google.android.youtube",
            action = AppRoutingPolicy.ACTION_PROXY,
            installedPackages = installed
        )

        assertFalse(bypassAfterPick)
        assertEquals(AppRoutingPolicy.ACTION_PROXY, actionsAfterPick["org.telegram.messenger"])
        assertEquals(AppRoutingPolicy.ACTION_PROXY, actionsAfterPick["com.google.android.youtube"])
        assertEquals(AppRoutingPolicy.ACTION_DIRECT, actionsAfterPick["com.bank.app"])
        assertEquals(AppRoutingPolicy.ACTION_DIRECT, actionsAfterPick["com.browser.app"])

        val expectedAllowed = listOf("com.google.android.youtube", "org.telegram.messenger")
        assertEquals(expectedAllowed, XrayProfilePersistence.loadAllowedApps(mockContext))
        assertEquals(expectedAllowed, VpnManagerService.allowedAppsList)

        val (loadedBypass, loadedWithNewApp) = AppRoutingPolicy.loadState(
            context = mockContext,
            installedPackages = installed + "com.newly.installed"
        )
        assertFalse(loadedBypass)
        assertEquals(AppRoutingPolicy.ACTION_DIRECT, loadedWithNewApp["com.newly.installed"])
    }

    @Test
    fun allProxyThenMarkOneDirectException_switchesToBypassModeWithSingleExclusion() {
        AppRoutingPolicy.setAllAppsAction(
            context = mockContext,
            targetAction = AppRoutingPolicy.ACTION_DIRECT,
            installedPackages = installed
        )

        val (bypassAfterAllProxy, allProxyActions) = AppRoutingPolicy.setAllAppsAction(
            context = mockContext,
            targetAction = AppRoutingPolicy.ACTION_PROXY,
            installedPackages = installed
        )

        assertTrue(bypassAfterAllProxy)
        assertTrue(allProxyActions.values.all { it == AppRoutingPolicy.ACTION_PROXY })
        assertTrue(XrayProfilePersistence.loadBypassMode(mockContext))
        assertTrue(XrayProfilePersistence.loadAllowedApps(mockContext).isEmpty())
        assertTrue(VpnManagerService.isBypassMode)

        val (bypassAfterException, actionsAfterException) = AppRoutingPolicy.setAppAction(
            context = mockContext,
            packageName = "com.bank.app",
            action = AppRoutingPolicy.ACTION_DIRECT,
            installedPackages = installed
        )

        assertTrue(bypassAfterException)
        assertEquals(AppRoutingPolicy.ACTION_DIRECT, actionsAfterException["com.bank.app"])
        assertEquals(listOf("com.bank.app"), XrayProfilePersistence.loadAllowedApps(mockContext))
        assertEquals(listOf("com.bank.app"), VpnManagerService.allowedAppsList)

        val (_, loadedWithNewApp) = AppRoutingPolicy.loadState(
            context = mockContext,
            installedPackages = installed + "com.newly.installed"
        )
        assertEquals(AppRoutingPolicy.ACTION_PROXY, loadedWithNewApp["com.newly.installed"])
    }

    @Test
    fun allDirectWithZeroProxyApps_emitsTunInDirectRuleInConfigSpec() {
        val sampleProfile = ServerProfile(
            id = "test-vless",
            name = "Test VLESS",
            type = "VLESS",
            address = "198.51.100.10",
            port = 443,
            password = "11111111-1111-1111-1111-111111111111"
        )
        val creds = LocalProxyCredentials(port = 23456, username = "u", token = "p")

        AppRoutingPolicy.setAllAppsAction(
            context = mockContext,
            targetAction = AppRoutingPolicy.ACTION_DIRECT,
            installedPackages = installed
        )

        val allDirectSpec = XrayConfigManager.buildConfigSpec(
            context = mockContext,
            profile = sampleProfile,
            creds = creds,
            allowedApps = XrayProfilePersistence.loadAllowedApps(mockContext)
        )
        assertTrue(
            "Expected tun-in -> direct rule when Selection mode has 0 selected apps",
            allDirectSpec.routing?.rules?.any {
                it.action == "direct" && it.inboundTags == listOf("tun-in")
            } == true
        )

        AppRoutingPolicy.setAppAction(
            context = mockContext,
            packageName = "org.telegram.messenger",
            action = AppRoutingPolicy.ACTION_PROXY,
            installedPackages = installed
        )

        val oneAppSpec = XrayConfigManager.buildConfigSpec(
            context = mockContext,
            profile = sampleProfile,
            creds = creds,
            allowedApps = XrayProfilePersistence.loadAllowedApps(mockContext)
        )
        assertFalse(
            "Did not expect tun-in -> direct fallback rule when an app is selected for PROXY",
            oneAppSpec.routing?.rules?.any {
                it.action == "direct" && it.inboundTags == listOf("tun-in")
            } == true
        )
    }

    @Test
    fun selectionModeIncludesBlockedAppInVpnAndResetsOnAllProxy() {
        AppRoutingPolicy.setAllAppsAction(
            context = mockContext,
            targetAction = AppRoutingPolicy.ACTION_DIRECT,
            installedPackages = installed
        )
        AppRoutingPolicy.setAppAction(
            context = mockContext,
            packageName = "org.telegram.messenger",
            action = AppRoutingPolicy.ACTION_PROXY,
            installedPackages = installed
        )
        AppRoutingPolicy.setAppAction(
            context = mockContext,
            packageName = "com.bank.app",
            action = AppRoutingPolicy.ACTION_BLOCK,
            installedPackages = installed
        )

        assertEquals(
            listOf("com.bank.app", "org.telegram.messenger"),
            XrayProfilePersistence.loadAllowedApps(mockContext)
        )
        assertTrue(XrayProfilePersistence.loadBlockedApps(mockContext).contains("com.bank.app"))

        val (bypassAfterReset, actionsAfterReset) = AppRoutingPolicy.setAllAppsAction(
            context = mockContext,
            targetAction = AppRoutingPolicy.ACTION_PROXY,
            installedPackages = installed
        )
        assertTrue(bypassAfterReset)
        assertEquals(AppRoutingPolicy.ACTION_PROXY, actionsAfterReset["com.bank.app"])
        assertFalse(XrayProfilePersistence.loadBlockedApps(mockContext).contains("com.bank.app"))
    }

    private class FakeSharedPreferences : SharedPreferences {
        private val data = ConcurrentHashMap<String, Any?>()

        override fun getAll(): MutableMap<String, *> = HashMap(data)
        override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = data[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = data[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = data[key] as? Float ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = data[key] as? Boolean ?: defValue
        override fun contains(key: String?): Boolean = key != null && data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = FakeEditor()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        private inner class FakeEditor : SharedPreferences.Editor {
            private val pending = HashMap<String, Any?>()
            private var clearRequested = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = values?.toSet()
            }
            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = value
            }
            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) pending[key] = null
            }
            override fun clear(): SharedPreferences.Editor = apply {
                clearRequested = true
            }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (clearRequested) data.clear()
                for ((k, v) in pending) {
                    if (v == null) data.remove(k) else data[k] = v
                }
            }
        }
    }
}
