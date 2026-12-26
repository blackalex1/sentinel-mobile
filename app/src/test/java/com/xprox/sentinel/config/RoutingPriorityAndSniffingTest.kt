package com.xprox.sentinel.config

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import com.xprox.sentinel.config.model.LocalProxyCredentials
import com.xprox.sentinel.config.model.RoutingTableRule
import com.xprox.sentinel.config.model.ServerProfile
import com.xprox.sentinel.config.persistence.QuickActionsPrefs
import com.xprox.sentinel.config.persistence.RoutingTablePrefs
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.core.SentinelCore
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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

class RoutingPriorityAndSniffingTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var mockContext: Context
    private lateinit var prefsMap: MutableMap<String, InMemorySharedPreferences>
    private val json = Json { ignoreUnknownKeys = true }

    @Before
    fun setUp() {
        XrayProfilePersistence.resetCacheForTesting()
        prefsMap = ConcurrentHashMap()
        mockContext = mock(Context::class.java)
        val mockPm = mock(PackageManager::class.java)
        `when`(mockContext.filesDir).thenReturn(tempFolder.root)
        `when`(mockContext.packageName).thenReturn("com.xprox.sentinel")
        `when`(mockContext.packageManager).thenReturn(mockPm)
        `when`(mockContext.applicationContext).thenReturn(mockContext)
        `when`(mockContext.getSharedPreferences(anyString(), anyInt())).thenAnswer { invocation ->
            val name = invocation.getArgument<String>(0)
            prefsMap.getOrPut(name) { InMemorySharedPreferences() }
        }
    }

    @After
    fun tearDown() {
        XrayProfilePersistence.resetCacheForTesting()
    }

    @Test
    fun routingTablePrefs_defaultAndLegacyMigration_andBidirectionalPresetSync() {
        val defaults = RoutingTablePrefs.load(mockContext, isRu = true)
        assertEquals(5, defaults.size)
        assertEquals(RoutingTablePrefs.CUSTOM_RULES_ID, defaults.first().id)
        assertTrue(defaults.first().enabled)

        // Move custom_rules after "2" (IP Checkers) and flip "2" to VPN + disabled
        val reordered = listOf(
            defaults[1],
            defaults[2].copy(enabled = false, action = "VPN"),
            defaults[0],
            defaults[3],
            defaults[4]
        )
        RoutingTablePrefs.save(mockContext, reordered, syncPresets = true)

        assertFalse(QuickActionsPrefs.isPresetEnabled(mockContext, "ip_checkers"))
        assertEquals("proxy", QuickActionsPrefs.tableActionToCoreAction(QuickActionsPrefs.getPresetAction(mockContext, "ip_checkers", "DIRECT")))

        // Now flip from QuickActions card -> syncPresetState must update RoutingTablePrefs too
        QuickActionsPrefs.syncIpServiceAction(mockContext, enabled = true, action = "DIRECT")
        RoutingTablePrefs.syncPresetState(mockContext, "ip_checkers", isRu = true, enabled = true, action = "DIRECT")

        val reloaded = RoutingTablePrefs.load(mockContext, isRu = true)
        val ipRow = reloaded.first { it.id == "2" }
        assertTrue(ipRow.enabled)
        assertEquals("DIRECT", ipRow.action)
        assertEquals(RoutingTablePrefs.CUSTOM_RULES_ID, reloaded[2].id)

        // Verify legacy 4-row storage migration prepends custom_rules
        val rawLegacyPrefs = mockContext.getSharedPreferences("sentinel_routing_priority_prefs", Context.MODE_PRIVATE)
        rawLegacyPrefs.edit().putString(
            "table_rules_json",
            """
            [
              {"id":"1","name":"BitTorrent","conditions":"BitTorrent","action":"BLOCKED","enabled":true},
              {"id":"2","name":"IP Checkers","conditions":"IP Checkers","action":"DIRECT","enabled":true},
              {"id":"3","name":"RU Sites","conditions":"RU Sites","action":"DIRECT","enabled":true},
              {"id":"4","name":"Local Private IPs","conditions":"Local IPs","action":"DIRECT","enabled":true}
            ]
            """.trimIndent()
        ).apply()
        val migrated = RoutingTablePrefs.load(mockContext, isRu = false)
        assertEquals(5, migrated.size)
        assertEquals(RoutingTablePrefs.CUSTOM_RULES_ID, migrated.first().id)
    }

    @Test
    fun xrayRoutingCompiler_respectsCustomRulesPositionAndToggleInTable() {
        assertTrue("Native Sentinel-Core engine must be loaded!", SentinelCore.isAvailable())

        XrayProfilePersistence.saveCustomDirectRules(mockContext, listOf("direct.custom.test"))
        XrayProfilePersistence.saveCustomProxyRules(mockContext, listOf("proxy.custom.test"))
        XrayProfilePersistence.saveCustomBlockRules(mockContext, listOf("198.51.100.77/32"))

        val initial = RoutingTablePrefs.load(mockContext, isRu = false)
        val bittorrent = initial.first { it.id == "1" }.copy(enabled = false)
        val ipCheckers = initial.first { it.id == "2" }.copy(enabled = false)
        val ruSites = initial.first { it.id == "3" }.copy(enabled = true, action = "DIRECT")
        val lan = initial.first { it.id == "4" }.copy(enabled = false)
        val custom = initial.first { it.id == RoutingTablePrefs.CUSTOM_RULES_ID }.copy(enabled = true)

        // Case 1: Custom Rules BELOW RU Sites
        RoutingTablePrefs.save(mockContext, listOf(ruSites, custom, bittorrent, ipCheckers, lan))
        val rulesBelow = XrayRoutingCompiler.buildRoutingRules(mockContext, emptyList(), emptyList(), "xray")
        val ruIndexBelow = rulesBelow.indexOfFirst { it.domains?.any { d -> d.contains("ru") || d.contains("yandex") } == true || it.ips?.contains("geoip:ru") == true }
        val customIndexBelow = rulesBelow.indexOfFirst { it.domains?.contains("proxy.custom.test") == true }
        assertTrue("Expected RU preset and custom rule in rulesBelow", ruIndexBelow >= 0 && customIndexBelow >= 0)
        assertTrue("Expected RU rule ($ruIndexBelow) BEFORE custom rule ($customIndexBelow)", ruIndexBelow < customIndexBelow)

        // Case 2: Custom Rules ABOVE RU Sites
        RoutingTablePrefs.save(mockContext, listOf(custom, ruSites, bittorrent, ipCheckers, lan))
        val rulesAbove = XrayRoutingCompiler.buildRoutingRules(mockContext, emptyList(), emptyList(), "xray")
        val ruIndexAbove = rulesAbove.indexOfFirst { it.domains?.any { d -> d.contains("ru") || d.contains("yandex") } == true || it.ips?.contains("geoip:ru") == true }
        val customIndexAbove = rulesAbove.indexOfFirst { it.domains?.contains("proxy.custom.test") == true }
        assertTrue("Expected custom rule ($customIndexAbove) BEFORE RU rule ($ruIndexAbove)", customIndexAbove in 0 until ruIndexAbove)

        // Case 3: Custom Rules toggle OFF disables all custom rules
        RoutingTablePrefs.save(mockContext, listOf(custom.copy(enabled = false), ruSites, bittorrent, ipCheckers, lan))
        val rulesDisabled = XrayRoutingCompiler.buildRoutingRules(mockContext, emptyList(), emptyList(), "xray")
        assertFalse(rulesDisabled.any { it.domains?.contains("proxy.custom.test") == true || it.domains?.contains("direct.custom.test") == true })
        assertFalse(rulesDisabled.any { it.ips?.contains("198.51.100.77/32") == true })

        // Case 4: Custom Rules validate and route geoip:!private, geosite:!cn, and ext: rules into proper domains/ips buckets
        val negatedGeoValidation = SentinelCore.validateRuleOrConfig("geoip:!private")
        assertTrue("geoip:!private must validate: ${negatedGeoValidation.second}", negatedGeoValidation.first)
        val extValidation = SentinelCore.validateRuleOrConfig("ext:geosite.dat:!cn")
        assertTrue("ext:geosite.dat:!cn must validate: ${extValidation.second}", extValidation.first)

        XrayProfilePersistence.saveCustomDirectRules(mockContext, listOf("ext:geosite.dat:cn", "ext:geoip.dat:!private", "geoip:!private"))
        XrayProfilePersistence.saveCustomProxyRules(mockContext, emptyList())
        XrayProfilePersistence.saveCustomBlockRules(mockContext, emptyList())
        RoutingTablePrefs.save(mockContext, listOf(custom.copy(enabled = true), ruSites, bittorrent, ipCheckers, lan))
        val extRules = XrayRoutingCompiler.buildRoutingRules(mockContext, emptyList(), emptyList(), "xray")
        assertTrue("Expected ext:geosite.dat:cn in domains", extRules.any { it.domains?.contains("ext:geosite.dat:cn") == true })
        assertTrue("Expected ext:geoip.dat:!private and geoip:!private in ips", extRules.any {
            val ips = it.ips.orEmpty()
            "ext:geoip.dat:!private" in ips && "geoip:!private" in ips
        })
    }

    @Test
    fun xrayConfigManager_appliesGlobalSniffingFlagsAndIpOnDemandToCoreJson() {
        assertTrue("Native Sentinel-Core engine must be loaded!", SentinelCore.isAvailable())

        val profile = ServerProfile(
            id = "vless-test",
            name = "TestNode",
            address = "198.51.100.5",
            port = 443,
            type = "VLESS",
            uuid = "11111111-1111-1111-1111-111111111111",
            security = "tls",
            network = "tcp"
        )
        val creds = LocalProxyCredentials(port = 10808, username = "u", token = "secret123456")

        XrayProfilePersistence.saveSniffingEnabled(mockContext, true)
        XrayProfilePersistence.saveSniffHttp(mockContext, true)
        XrayProfilePersistence.saveSniffTls(mockContext, false)
        XrayProfilePersistence.saveSniffQuic(mockContext, false)
        XrayProfilePersistence.saveSniffRouteOnly(mockContext, true)

        val spec = XrayConfigManager.buildConfigSpec(mockContext, profile, creds)
        assertEquals("IPOnDemand", spec.routing?.domainStrategy)
        assertEquals(false, spec.clientInbound?.sniffingDisabled)
        assertEquals(listOf("http"), spec.clientInbound?.sniffDestOverride)
        assertEquals(true, spec.clientInbound?.sniffRouteOnly)

        val compiled = SentinelCore.buildConfig(spec)
        assertTrue("buildConfig error: ${compiled.error}", compiled.configJson.isNotEmpty())
        val root = json.parseToJsonElement(compiled.configJson).jsonObject
        assertEquals("IPOnDemand", root["routing"]?.jsonObject?.get("domainStrategy")?.jsonPrimitive?.content)

        val vlessOut = root["outbounds"]!!.jsonArray.first { it.jsonObject["protocol"]?.jsonPrimitive?.content == "vless" }.jsonObject
        val vlessSettings = vlessOut["settings"]!!.jsonObject
        assertEquals(null, vlessSettings["vnext"])
        assertEquals("198.51.100.5", vlessSettings["address"]?.jsonPrimitive?.content)
        assertEquals("11111111-1111-1111-1111-111111111111", vlessSettings["id"]?.jsonPrimitive?.content)
        assertEquals("none", vlessSettings["encryption"]?.jsonPrimitive?.content)

        val inbounds = root["inbounds"]?.jsonArray.orEmpty()
        val tunIn = inbounds.first { it.jsonObject["tag"]?.jsonPrimitive?.content == "tun-in" }.jsonObject
        val tunSniff = tunIn["sniffing"]?.jsonObject
        assertEquals(true, tunSniff?.get("enabled")?.jsonPrimitive?.booleanOrNull)
        assertEquals(true, tunSniff?.get("routeOnly")?.jsonPrimitive?.booleanOrNull)
        val dests = tunSniff?.get("destOverride")?.jsonArray?.map { it.jsonPrimitive.content }
        assertEquals(listOf("http"), dests)

        val socksIn = inbounds.first { it.jsonObject["tag"]?.jsonPrimitive?.content == "socks-in" }.jsonObject
        // Authenticated socks-in preserves health-probe isolation (sniffing stays disabled)
        assertEquals(false, socksIn["sniffing"]?.jsonObject?.get("enabled")?.jsonPrimitive?.booleanOrNull)

        // Unauthenticated socks-in honors GlobalSniffingCard settings directly
        val unauthSocksSpec = spec.copy(
            clientInbound = spec.clientInbound?.copy(authEnabled = false, authUsername = null, authPassword = null)
        )
        val unauthRoot = json.parseToJsonElement(SentinelCore.buildConfig(unauthSocksSpec).configJson).jsonObject
        val unauthSocks = unauthRoot["inbounds"]!!.jsonArray.first { it.jsonObject["tag"]?.jsonPrimitive?.content == "socks-in" }.jsonObject
        assertEquals(true, unauthSocks["sniffing"]?.jsonObject?.get("enabled")?.jsonPrimitive?.booleanOrNull)
        assertEquals(true, unauthSocks["sniffing"]?.jsonObject?.get("routeOnly")?.jsonPrimitive?.booleanOrNull)
        assertEquals(listOf("http"), unauthSocks["sniffing"]?.jsonObject?.get("destOverride")?.jsonArray?.map { it.jsonPrimitive.content })

        // Disable sniffing globally -> compiled tun-in sniffing.enabled must become false
        XrayProfilePersistence.saveSniffingEnabled(mockContext, false)
        val disabledSpec = XrayConfigManager.buildConfigSpec(mockContext, profile, creds)
        val disabledCompiled = SentinelCore.buildConfig(disabledSpec)
        val disabledRoot = json.parseToJsonElement(disabledCompiled.configJson).jsonObject
        val disabledTun = disabledRoot["inbounds"]!!.jsonArray.first { it.jsonObject["tag"]?.jsonPrimitive?.content == "tun-in" }.jsonObject
        assertEquals(false, disabledTun["sniffing"]?.jsonObject?.get("enabled")?.jsonPrimitive?.booleanOrNull)
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = ConcurrentHashMap<String, Any?>()

        override fun getAll(): MutableMap<String, *> = HashMap(data)
        override fun getString(key: String, defValue: String?): String? = data[key] as? String ?: defValue
        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
            (data[key] as? Set<String>)?.toMutableSet() ?: defValues
        override fun getInt(key: String, defValue: Int): Int = data[key] as? Int ?: defValue
        override fun getLong(key: String, defValue: Long): Long = data[key] as? Long ?: defValue
        override fun getFloat(key: String, defValue: Float): Float = data[key] as? Float ?: defValue
        override fun getBoolean(key: String, defValue: Boolean): Boolean = data[key] as? Boolean ?: defValue
        override fun contains(key: String): Boolean = data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = Editor(data)
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        private class Editor(private val data: MutableMap<String, Any?>) : SharedPreferences.Editor {
            private val pending = HashMap<String, Any?>()
            private var clearAll = false

            override fun putString(key: String, value: String?): SharedPreferences.Editor = apply { pending[key] = value }
            override fun putStringSet(key: String, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                pending[key] = values?.toSet()
            }
            override fun putInt(key: String, value: Int): SharedPreferences.Editor = apply { pending[key] = value }
            override fun putLong(key: String, value: Long): SharedPreferences.Editor = apply { pending[key] = value }
            override fun putFloat(key: String, value: Float): SharedPreferences.Editor = apply { pending[key] = value }
            override fun putBoolean(key: String, value: Boolean): SharedPreferences.Editor = apply { pending[key] = value }
            override fun remove(key: String): SharedPreferences.Editor = apply { pending[key] = null }
            override fun clear(): SharedPreferences.Editor = apply { clearAll = true }
            override fun commit(): Boolean {
                apply()
                return true
            }
            override fun apply() {
                if (clearAll) data.clear()
                for ((k, v) in pending) {
                    if (v == null) data.remove(k) else data[k] = v
                }
            }
        }
    }
}
