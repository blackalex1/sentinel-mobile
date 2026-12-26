package com.xprox.sentinel.config

import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import com.xprox.sentinel.config.model.LocalProxyCredentials
import com.xprox.sentinel.config.model.ServerProfile
import com.xprox.sentinel.core.SentinelCore
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

class MultihopSentinelConnectTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var mockContext: Context
    private lateinit var prefsMap: MutableMap<String, InMemorySharedPreferences>
    private val json = Json { ignoreUnknownKeys = true }
    private val compactJson = Json { encodeDefaults = false }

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
    fun compileEntryGatewayConfig_omitsDefaultSmartRoutingPolicy() {
        assertTrue("Native Sentinel-Core engine must be loaded!", SentinelCore.isAvailable())

        val hop1 = ServerProfile(
            id = "hop-1",
            name = "EntryHop",
            address = "hop1.example.com",
            port = 443,
            type = "VLESS",
            uuid = "11111111-1111-1111-1111-111111111111",
            security = "tls",
            sni = "hop1.example.com",
            network = "tcp"
        )
        val entryCreds = LocalProxyCredentials(
            port = 18991,
            username = "entryuser",
            token = "entrypass123456"
        )

        val entryFile = XrayConfigManager.compileEntryGatewayConfig(mockContext, hop1, entryCreds)
        assertTrue("entry_xray_config.json should exist", entryFile.exists())

        val compiledText = entryFile.readText(Charsets.UTF_8)
        assertFalse("Entry gateway must NOT inject DefaultSmartPolicy geosite:category-ru", compiledText.contains("geosite:category-ru"))
        assertFalse("Entry gateway must NOT inject DefaultSmartPolicy geoip:ru", compiledText.contains("geoip:ru"))
        assertFalse("Entry gateway must NOT inject DefaultSmartPolicy geoip:private", compiledText.contains("geoip:private"))
        assertFalse("Entry gateway must NOT inject DefaultSmartPolicy ads block", compiledText.contains("geosite:category-ads-all"))

        val root = json.parseToJsonElement(compiledText).jsonObject
        val inbounds = root["inbounds"]?.jsonArray.orEmpty()
        val socksIn = inbounds.firstOrNull {
            it.jsonObject["tag"]?.jsonPrimitive?.content == "socks-in"
        }?.jsonObject
        assertNotNull("Entry gateway must expose socks-in inbound", socksIn)
        assertEquals(18991, socksIn!!["port"]?.jsonPrimitive?.intOrNull)

        val outboundsText = root["outbounds"].toString()
        assertTrue("Entry gateway outbounds must contain Hop 1 host", outboundsText.contains("hop1.example.com"))
    }

    @Test
    fun ensureEntryGatewaySocksForwarding_prependsSocksInboundRuleBeforeCustomRules() {
        val rawConfigWithBlockFirst = """
            {
              "inbounds": [{"tag": "socks-in", "port": 18080, "protocol": "socks"}],
              "outbounds": [
                {"tag": "proxy", "protocol": "vless"},
                {"tag": "direct", "protocol": "freedom"},
                {"tag": "block", "protocol": "blackhole"}
              ],
              "routing": {
                "rules": [
                  {"type": "field", "domain": ["geosite:category-ru"], "outboundTag": "direct"},
                  {"type": "field", "domain": ["geosite:category-ads-all"], "outboundTag": "block"}
                ]
              }
            }
        """.trimIndent()

        val patched = XrayConfigManager.ensureEntryGatewaySocksForwarding(rawConfigWithBlockFirst)
        val root = json.parseToJsonElement(patched).jsonObject
        val rules = root["routing"]!!.jsonObject["rules"]!!.jsonArray
        assertEquals(3, rules.size)
        val firstRule = rules[0].jsonObject
        assertEquals(listOf("socks-in"), firstRule["inboundTag"]!!.jsonArray.map { it.jsonPrimitive.content })
        assertEquals("proxy", firstRule["outboundTag"]!!.jsonPrimitive.content)

        val balancerConfig = """
            {
              "inbounds": [{"tag": "socks-in", "port": 18080, "protocol": "socks"}],
              "outbounds": [{"tag": "proxy-a", "protocol": "vless"}],
              "routing": {
                "balancers": [{"tag": "bal-main", "selector": ["proxy-"]}],
                "rules": [{"type": "field", "ip": ["geoip:private"], "outboundTag": "direct"}]
              }
            }
        """.trimIndent()

        val patchedBalancer = XrayConfigManager.ensureEntryGatewaySocksForwarding(balancerConfig)
        val balancerRules = json.parseToJsonElement(patchedBalancer).jsonObject["routing"]!!.jsonObject["rules"]!!.jsonArray
        assertEquals("bal-main", balancerRules[0].jsonObject["balancerTag"]!!.jsonPrimitive.content)
        assertNull(balancerRules[0].jsonObject["outboundTag"])
    }

    @Test
    fun buildConfigSpec_multihopWithLanSharingAndExitRawJson_setsChainNodesStripsRawJsonAndKeepsLanInbounds() {
        assertTrue("Native Sentinel-Core engine must be loaded!", SentinelCore.isAvailable())

        XrayProfilePersistence.saveLanSharing(mockContext, true)
        XrayProfilePersistence.saveLanSharingHttp(mockContext, true)
        XrayProfilePersistence.saveLanSharingSocks(mockContext, true)

        val rawStubJson = """{"outbounds":[{"tag":"proxy","protocol":"vless"}]}"""
        val entryHop = ServerProfile(
            id = "hop-entry",
            name = "Hop1",
            address = "hop1.example.com",
            port = 443,
            type = "VLESS",
            uuid = "11111111-1111-1111-1111-111111111111",
            security = "tls",
            sni = "hop1.example.com",
            network = "tcp",
            fullJsonConfig = rawStubJson
        )
        val exitHop = ServerProfile(
            id = "hop-exit",
            name = "Hop2Exit",
            address = "hop2-exit.example.com",
            port = 8443,
            type = "VLESS",
            uuid = "22222222-2222-2222-2222-222222222222",
            security = "tls",
            sni = "hop2-exit.example.com",
            network = "tcp",
            fullJsonConfig = rawStubJson
        )

        val mainCreds = LocalProxyCredentials(port = 10808, username = "mainu", token = "maintok123456")
        val lanCreds = LocalProxyCredentials(port = 10911, username = "lanuser", token = "lantoken123456")
        val entryCreds = LocalProxyCredentials(port = 18992, username = "hopuser", token = "hoptoken123456")

        val spec = XrayConfigManager.buildConfigSpec(
            context = mockContext,
            profile = exitHop,
            creds = mainCreds,
            lanAuthEnabled = true,
            lanCreds = lanCreds,
            tetheringIps = listOf("192.168.43.1"),
            lanHttpPort = 10910,
            lanSocksPort = 10911,
            chainProfiles = listOf(entryHop, exitHop),
            entryHopCreds = entryCreds
        )

        assertNull("Chain mode must strip serverNode.rawJsonConfig so Sentinel-Core builds chain", spec.serverNode?.rawJsonConfig)
        val chainNodes = spec.chainNodes
        assertNotNull("Chain mode must populate chainNodes", chainNodes)
        assertEquals(2, chainNodes!!.size)
        assertTrue(
            "Chain mode must strip chainNodes rawJsonConfig",
            chainNodes.all { it.rawJsonConfig == null }
        )
        assertEquals("entry-gateway", chainNodes[0].name)
        assertEquals("socks", chainNodes[0].protocol.lowercase())
        assertEquals(18992, chainNodes[0].port)
        assertEquals("hopuser", chainNodes[0].username)
        assertEquals("hoptoken123456", chainNodes[0].password)
        assertEquals("hop2-exit.example.com", chainNodes[1].address)
        assertEquals(8443, chainNodes[1].port)

        val clientInbound = spec.clientInbound
        assertNotNull("ConfigSpec must contain clientInbound", clientInbound)
        assertTrue("clientInbound.lanSharingEnabled must be true", clientInbound!!.lanSharingEnabled)
        assertEquals(10910, clientInbound.lanHttpPort)
        assertEquals(10911, clientInbound.lanSocksPort)
        assertTrue("clientInbound.lanAuthEnabled must be true", clientInbound.lanAuthEnabled)
        assertEquals("lanuser", clientInbound.lanUsername)
        assertEquals("lantoken123456", clientInbound.lanPassword)

        val serializedSpec = compactJson.encodeToString(
            com.xprox.sentinel.core.models.ConfigSpec.serializer(),
            spec
        )
        assertFalse("Serialized chain ConfigSpec must not carry rawJsonConfig", serializedSpec.contains("\"rawJsonConfig\""))
        assertTrue("Serialized chain ConfigSpec must carry chainNodes", serializedSpec.contains("\"chainNodes\""))
        assertTrue("Serialized chain ConfigSpec must carry lanSocksPort", serializedSpec.contains("\"lanSocksPort\""))

        val buildResult = SentinelCore.buildConfig(spec)
        assertTrue("Expected compiled MainCore configJson, got error=${buildResult.error}", buildResult.configJson.isNotEmpty())

        val root = json.parseToJsonElement(buildResult.configJson).jsonObject
        val inbounds = root["inbounds"]?.jsonArray ?: JsonArray(emptyList())
        val inboundTags = inbounds.mapNotNull { it.jsonObject["tag"]?.jsonPrimitive?.content }.toSet()
        assertTrue("Multihop Sentinel Connect config must include lan-http-in (got $inboundTags)", "lan-http-in" in inboundTags)
        assertTrue("Multihop Sentinel Connect config must include lan-socks-in (got $inboundTags)", "lan-socks-in" in inboundTags)

        val lanSocks = inbounds.first { it.jsonObject["tag"]?.jsonPrimitive?.content == "lan-socks-in" }.jsonObject
        assertEquals(10911, lanSocks["port"]?.jsonPrimitive?.intOrNull)
        assertTrue("lan-socks-in must contain configured LAN password", lanSocks.toString().contains("lantoken123456"))

        val outboundsText = root["outbounds"].toString()
        assertTrue("Compiled outbounds must include exit hop address", outboundsText.contains("hop2-exit.example.com"))
        val outboundsArr = root["outbounds"]!!.jsonArray
        for (obEl in outboundsArr) {
            val ob = obEl.jsonObject
            val proto = ob["protocol"]?.jsonPrimitive?.content
            if (proto == "vless" || proto == "socks") {
                val st = ob["settings"]!!.jsonObject
                assertNull("Xray 26.12+ $proto outbound must use flat settings without vnext", st["vnext"])
                assertNull("Xray 26.12+ $proto outbound must use flat settings without servers", st["servers"])
                assertNotNull("Xray 26.12+ $proto outbound must have flat address", st["address"])
                assertNotNull("Xray 26.12+ $proto outbound must have flat port", st["port"])
            }
        }
    }

    @Test
    fun deleteEntryConfigIfExists_removesStaleEntryConfigFile() {
        val hop1 = ServerProfile(
            id = "hop-1",
            name = "EntryHop",
            address = "hop1.example.com",
            port = 443,
            type = "VLESS",
            uuid = "11111111-1111-1111-1111-111111111111",
            security = "tls",
            sni = "hop1.example.com"
        )
        val entryFile = XrayConfigManager.compileEntryGatewayConfig(
            mockContext,
            hop1,
            LocalProxyCredentials(port = 18993, username = "u", token = "token12345678")
        )
        assertTrue(entryFile.exists())

        XrayConfigManager.deleteEntryConfigIfExists(mockContext)
        assertFalse("deleteEntryConfigIfExists must remove stale entry_xray_config.json", entryFile.exists())
    }

    @Test
    fun compileSecureConfig_hysteria2ExitInChain_preservesCredentialsAndUsesUdpBridge() {
        assertTrue("Native Sentinel-Core engine must be loaded!", SentinelCore.isAvailable())

        val hop1 = ServerProfile(
            id = "hop-1",
            name = "EntryHop",
            address = "hop1.example.com",
            port = 443,
            type = "VLESS",
            uuid = "11111111-1111-1111-1111-111111111111",
            security = "tls",
            sni = "hop1.example.com"
        )
        val hop2 = com.xprox.sentinel.config.parser.ProxyLinkParser.parse(
            "hysteria2://test_user:test_pass_123@exit.example.com:8443?sni=cdn.example.com&pinSHA256=0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef&insecure=1&obfs=salamander&obfs-password=obfs_secret_456&mport=8443-20443#Hyst2Exit"
        )
        assertNotNull("Parsed Hysteria2 exit profile must not be null", hop2)

        val localCreds = LocalProxyCredentials(port = 18995, username = "local", token = "localpass123")
        val entryCreds = LocalProxyCredentials(port = 18996, username = "entry", token = "entrypass123")

        val mainFile = XrayConfigManager.compileSecureConfig(
            context = mockContext,
            profile = hop2!!,
            creds = localCreds,
            chainProfiles = listOf(hop1, hop2),
            entryHopCreds = entryCreds
        )
        val root = json.parseToJsonElement(mainFile.readText(Charsets.UTF_8)).jsonObject
        val inbounds = root["inbounds"]?.jsonArray.orEmpty()
        val bridgeIn = inbounds.firstOrNull {
            it.jsonObject["tag"]?.jsonPrimitive?.content == "hy2-udp-bridge-2"
        }?.jsonObject
        assertNotNull("Expected hy2-udp-bridge-2 dokodemo-door inbound", bridgeIn)
        assertEquals("dokodemo-door", bridgeIn!!["protocol"]?.jsonPrimitive?.content)
        val bridgeSettings = bridgeIn["settings"]?.jsonObject!!
        assertEquals("exit.example.com", bridgeSettings["address"]?.jsonPrimitive?.content)
        assertEquals(8443, bridgeSettings["port"]?.jsonPrimitive?.intOrNull)

        val outbounds = root["outbounds"]?.jsonArray.orEmpty()
        val hy2Ob = outbounds[0].jsonObject
        assertEquals("hysteria", hy2Ob["protocol"]?.jsonPrimitive?.content)
        val hy2Settings = hy2Ob["settings"]?.jsonObject!!
        assertEquals("127.0.0.1", hy2Settings["address"]?.jsonPrimitive?.content)
        assertEquals(bridgeIn["port"]?.jsonPrimitive?.intOrNull, hy2Settings["port"]?.jsonPrimitive?.intOrNull)

        val stream = hy2Ob["streamSettings"]?.jsonObject!!
        assertNull("Hysteria2 bridged outbound must not set sockopt.dialerProxy", stream["sockopt"])
        assertEquals("test_user:test_pass_123", stream["hysteriaSettings"]?.jsonObject?.get("auth")?.jsonPrimitive?.content)
        assertEquals("cdn.example.com", stream["tlsSettings"]?.jsonObject?.get("serverName")?.jsonPrimitive?.content)
        val udpMasks = stream["finalmask"]?.jsonObject?.get("udp")?.jsonArray
        assertNotNull("Expected finalmask.udp array", udpMasks)
        assertEquals("salamander", udpMasks!![0].jsonObject["type"]?.jsonPrimitive?.content)
        assertEquals("obfs_secret_456", udpMasks[0].jsonObject["settings"]?.jsonObject?.get("password")?.jsonPrimitive?.content)
    }

    @Test
    fun hardenEntryGatewayConfig_stripsTunInboundAndGuaranteesDirectFreedomOutbound() {
        val rawConfig = """
            {
              "inbounds": [
                { "tag": "tun-custom", "protocol": "tun", "port": 0 },
                { "tag": "socks-in", "protocol": "socks", "listen": "127.0.0.1", "port": 18999 }
              ],
              "outbounds": [
                { "tag": "proxy", "protocol": "vless" }
              ]
            }
        """.trimIndent()

        val hardened = XrayConfigManager.hardenEntryGatewayConfig(rawConfig)
        val root = json.parseToJsonElement(hardened).jsonObject

        val inbounds = root["inbounds"]?.jsonArray.orEmpty()
        assertEquals(1, inbounds.size)
        assertEquals("socks-in", inbounds[0].jsonObject["tag"]?.jsonPrimitive?.content)
        assertFalse(inbounds.any { it.jsonObject["protocol"]?.jsonPrimitive?.content == "tun" })

        val outbounds = root["outbounds"]?.jsonArray.orEmpty()
        assertTrue(
            "EntryCore must always contain a freedom direct outbound",
            outbounds.any {
                it.jsonObject["protocol"]?.jsonPrimitive?.content == "freedom" &&
                    it.jsonObject["tag"]?.jsonPrimitive?.content == "direct"
            }
        )
    }

    @Test
    fun buildConfigSpec_multiHopWithDirectSelectedProfile_forcesProxyDefaultAction() {
        val directProfile = ServerProfile(
            id = "direct-1",
            name = "DirectSelected",
            address = "127.0.0.1",
            port = 10808,
            type = "DIRECT"
        )
        val hop1 = ServerProfile(
            id = "hop-1",
            name = "EntryHop",
            address = "hop1.example.com",
            port = 443,
            type = "VLESS",
            uuid = "11111111-1111-1111-1111-111111111111",
            security = "tls",
            network = "tcp"
        )
        val hop2 = ServerProfile(
            id = "hop-2",
            name = "ExitHop",
            address = "hop2.example.com",
            port = 443,
            type = "TROJAN",
            password = "secret",
            security = "tls",
            network = "tcp"
        )
        val creds = LocalProxyCredentials(port = 10808, username = "u", token = "p")
        val entryCreds = LocalProxyCredentials(port = 18991, username = "eu", token = "ep")

        val singleDirectSpec = XrayConfigManager.buildConfigSpec(
            context = mockContext,
            profile = directProfile,
            creds = creds,
            chainProfiles = null
        )
        assertEquals("direct", singleDirectSpec.routing?.defaultAction)

        val chainSpec = XrayConfigManager.buildConfigSpec(
            context = mockContext,
            profile = directProfile,
            creds = creds,
            chainProfiles = listOf(hop1, hop2),
            entryHopCreds = entryCreds
        )
        assertEquals("proxy", chainSpec.routing?.defaultAction)
        assertEquals("IPOnDemand", chainSpec.routing?.domainStrategy)
    }

    @Test
    fun compileEntryGatewayConfig_rawJsonEntryNode_addsExplicitProxyFallbackRouting() {
        assertTrue("Native Sentinel-Core engine must be loaded!", SentinelCore.isAvailable())
        val rawHop1 = """
            {
              "inbounds": [{"tag": "tun-in", "protocol": "tun"}],
              "outbounds": [{"tag": "vless-entry", "protocol": "vless", "settings": {}}]
            }
        """.trimIndent()
        val hop1 = ServerProfile(
            id = "hop-raw",
            name = "RawEntry",
            address = "hop1.example.com",
            port = 443,
            type = "VLESS",
            fullJsonConfig = rawHop1
        )
        val entryCreds = LocalProxyCredentials(port = 18992, username = "eu2", token = "ep2")

        val entryFile = XrayConfigManager.compileEntryGatewayConfig(mockContext, hop1, entryCreds)
        val root = json.parseToJsonElement(entryFile.readText(Charsets.UTF_8)).jsonObject
        val routingObj = root["routing"]?.jsonObject
        assertNotNull("Raw EntryCore config must receive explicit routing object", routingObj)
        val rules = routingObj!!["rules"]?.jsonArray.orEmpty()
        assertTrue(
            "EntryCore raw JSON must route fallback socks-in traffic to vless-entry",
            rules.any {
                val r = it.jsonObject
                r["outboundTag"]?.jsonPrimitive?.content == "vless-entry"
            }
        )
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
                if (clearAll) {
                    data.clear()
                }
                for ((k, v) in pending) {
                    if (v == null) data.remove(k) else data[k] = v
                }
            }
        }
    }
}
