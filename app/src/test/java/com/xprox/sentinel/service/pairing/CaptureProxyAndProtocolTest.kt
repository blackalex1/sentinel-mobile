package com.xprox.sentinel.service.pairing

import android.content.Context
import android.content.SharedPreferences
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.crypto.SentinelCrypto
import com.xprox.sentinel.service.vpn.VpnManagerService
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

class CaptureProxyAndProtocolTest {

    private lateinit var mockContext: Context
    private lateinit var prefsData: ConcurrentHashMap<String, Any?>

    private class FakeSocket(rawRequest: ByteArray) : Socket() {
        private val input = ByteArrayInputStream(rawRequest)
        private val output = ByteArrayOutputStream()
        override fun getInputStream(): InputStream = input
        override fun getOutputStream(): OutputStream = output
    }

    private class FakePrefs(private val data: ConcurrentHashMap<String, Any?>) : SharedPreferences {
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
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = HashMap<String, Any?>()
            private var clearAll = false
            override fun putString(key: String, value: String?) = apply { pending[key] = value }
            override fun putStringSet(key: String, values: MutableSet<String>?) = apply { pending[key] = values?.toSet() }
            override fun putInt(key: String, value: Int) = apply { pending[key] = value }
            override fun putLong(key: String, value: Long) = apply { pending[key] = value }
            override fun putFloat(key: String, value: Float) = apply { pending[key] = value }
            override fun putBoolean(key: String, value: Boolean) = apply { pending[key] = value }
            override fun remove(key: String) = apply { pending[key] = null }
            override fun clear() = apply { clearAll = true }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() {
                if (clearAll) data.clear()
                pending.forEach { (k, v) -> if (v == null) data.remove(k) else data[k] = v }
            }
        }
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    }

    @Before
    fun setUp() {
        XrayProfilePersistence.resetCacheForTesting()
        prefsData = ConcurrentHashMap()
        mockContext = mock(Context::class.java)
        val fakePrefs = FakePrefs(prefsData)
        `when`(mockContext.applicationContext).thenReturn(mockContext)
        `when`(mockContext.getSharedPreferences(anyString(), anyInt())).thenReturn(fakePrefs)
    }

    @After
    fun tearDown() {
        SentinelPairingManager.rejectCurrent()
        VpnManagerService._isRunningFlow.value = false
        VpnManagerService._activeLanSharingCompiled.value = false
        VpnManagerService._activeLanHttpPort.value = 0
        VpnManagerService._activeLanSocksPort.value = 0
        VpnManagerService._activeLanCredentials.value = null
        XrayProfilePersistence.setHotspotActiveSession(null)
        XrayProfilePersistence.resetCacheForTesting()
    }

    @Test
    fun testCaptureProxySocksAuthAndDomainEncoding() {
        assertTrue(CaptureProxyServer.verifyClientPassword("secret-token".toByteArray(), "secret-token"))
        assertFalse(CaptureProxyServer.verifyClientPassword("wrong-token".toByteArray(), "secret-token"))
        assertFalse(CaptureProxyServer.verifyClientPassword(ByteArray(0), "secret-token"))
        assertFalse(CaptureProxyServer.verifyClientPassword("anything".toByteArray(), ""))

        val domain = "example.org".toByteArray(Charsets.UTF_8)
        val encodedAddr = CaptureProxyServer.buildDomainAddressBytes(domain)
        assertEquals(1 + domain.size, encodedAddr.size)
        assertEquals(domain.size.toByte(), encodedAddr[0])
        assertArrayEquals(domain, encodedAddr.copyOfRange(1, encodedAddr.size))

        val connectReq = CaptureProxyServer.buildSocks5ConnectRequest(
            atyp = 0x03,
            addressBytes = encodedAddr,
            portBytes = byteArrayOf(0x01, 0xBB.toByte())
        )
        // Must have a single ATYP=0x03 followed by length byte, never double 0x03
        assertArrayEquals(
            byteArrayOf(0x05, 0x01, 0x00, 0x03, domain.size.toByte()) + domain + byteArrayOf(0x01, 0xBB.toByte()),
            connectReq
        )
    }

    @Test
    fun testSyntheticDomainIpDeterministicInRfc2544RangeWithoutDns() {
        val ip1 = CaptureProxyServer.resolveSyntheticDomainIp("nonexistent.example.invalid")
        val ip2 = CaptureProxyServer.resolveSyntheticDomainIp("NONEXISTENT.EXAMPLE.INVALID")
        assertEquals(ip1, ip2)
        val parts = ip1.split(".")
        assertEquals(4, parts.size)
        assertEquals("198", parts[0])
        val secondOctet = parts[1].toInt()
        assertTrue(secondOctet == 18 || secondOctet == 19)
        assertTrue(parts[3].toInt() in 1..253)
    }

    @Test
    fun testPairingHttpProtocolRejectsOversizedPayload() {
        val validReq = "POST /pair/init HTTP/1.1\r\nContent-Length: 13\r\n\r\n{\"ping\":true}"
        val parsedValid = PairingHttpProtocol.readRequest(FakeSocket(validReq.toByteArray()))
        assertNotNull(parsedValid)
        assertFalse(parsedValid!!.payloadTooLarge)
        assertEquals("{\"ping\":true}", parsedValid.requestBody)

        val oversizedLen = PairingHttpProtocol.MAX_CONTENT_LENGTH_BYTES + 1
        val oversizedReq = "POST /pair/init HTTP/1.1\r\nContent-Length: $oversizedLen\r\n\r\n"
        val parsedOversized = PairingHttpProtocol.readRequest(FakeSocket(oversizedReq.toByteArray()))
        assertNotNull(parsedOversized)
        assertTrue(parsedOversized!!.payloadTooLarge)

        val utf8Json = "{\"clientName\":\"ПК-Иван\"}"
        val utf8Bytes = utf8Json.toByteArray(Charsets.UTF_8)
        val utf8Req = ("POST /pair/init HTTP/1.1\r\nContent-Length: ${utf8Bytes.size}\r\n\r\n").toByteArray(Charsets.UTF_8) + utf8Bytes
        val parsedUtf8 = PairingHttpProtocol.readRequest(FakeSocket(utf8Req))
        assertNotNull(parsedUtf8)
        assertEquals(utf8Json, parsedUtf8!!.requestBody)
    }

    @Test
    fun testPairingRouteHandlerLifecycleSyncAndHttpMode() {
        // User explicitly selected HTTP-only sharing
        XrayProfilePersistence.saveLanSharingSocks(mockContext, false)
        XrayProfilePersistence.saveLanSharingHttp(mockContext, true)
        XrayProfilePersistence.saveLanSharingHttpPort(mockContext, 10910)
        XrayProfilePersistence.saveLanSharingAuth(mockContext, false)

        val reloadCount = AtomicInteger(0)
        val handler = PairingRouteHandler(
            context = mockContext,
            activePortProvider = { 18080 },
            onReloadSync = {
                reloadCount.incrementAndGet()
                VpnManagerService._activeLanHttpPort.value = 10910
                VpnManagerService._activeLanSharingCompiled.value = true
                true
            },
            onTryEnsureVpnRunning = { false }
        )

        fun dispatch(requestLine: String, body: String = "", bearer: String? = null): Pair<Int, JsonObject> {
            val out = ByteArrayOutputStream()
            handler.handle(
                ParsedPairingHttpRequest(
                    requestLine = requestLine,
                    bearerToken = bearer,
                    originHeader = null,
                    requestBody = body
                ),
                out,
                socksPort = 0,
                httpPort = 0,
                username = null,
                token = null
            )
            val raw = out.toString(Charsets.UTF_8.name())
            val statusCode = raw.lineSequence().first().split(" ")[1].toInt()
            val jsonPart = raw.substringAfter("\r\n\r\n")
            return statusCode to (Json.parseToJsonElement(jsonPart) as JsonObject)
        }

        // 1. Ping while VPN is off reports vpnActive=false
        val (pingCode1, pingJson1) = dispatch("GET /pair/ping HTTP/1.1")
        assertEquals(200, pingCode1)
        assertFalse(pingJson1["vpnActive"]!!.jsonPrimitive.boolean)

        // 2. ECDH /pair/init + /pair/request works even before VPN starts and preserves HTTP-only preference
        val clientEcdh = SentinelCrypto.generateEcdhP256KeyPair()
        val initBody = buildJsonObject {
            put("clientPublicKey", clientEcdh.publicKeySpkiBase64)
            put("clientName", "ПК-Тест")
            put("timestamp", System.currentTimeMillis() / 1000L)
            put("nonce", SentinelCrypto.generateNonce())
        }.toString()
        val (initCode, initResp) = dispatch("POST /pair/init HTTP/1.1", initBody)
        assertEquals(200, initCode)
        val sessionId = initResp["pairSessionId"]!!.jsonPrimitive.content
        val serverPubKey = initResp["serverPublicKey"]!!.jsonPrimitive.content
        val derived = SentinelCrypto.deriveEcdhSessionKeys(
            clientEcdh.privateKey,
            serverPubKey,
            clientEcdh.publicKeySpkiBase64,
            serverPubKey
        )

        val approver = Thread {
            val deadline = System.currentTimeMillis() + 3000L
            while (!SentinelPairingManager.hasPendingRequest() && System.currentTimeMillis() < deadline) {
                Thread.sleep(10)
            }
            SentinelPairingManager.approveCurrent()
        }
        approver.start()

        val innerPairReq = buildJsonObject {
            put("clientName", "ПК-Тест")
            put("timestamp", System.currentTimeMillis() / 1000L)
            put("nonce", SentinelCrypto.generateNonce())
            put("sasCode", derived.sasCode)
        }.toString()
        val reqBody = buildJsonObject {
            put("pairSessionId", sessionId)
            put("encryptedPayload", SentinelCrypto.encrypt(innerPairReq, derived.aesKey))
        }.toString()
        val (pairCode, pairResp) = dispatch("POST /pair/request HTTP/1.1", reqBody)
        approver.join()
        assertEquals(200, pairCode)

        val pairedDec = Json.parseToJsonElement(
            SentinelCrypto.decrypt(pairResp["encryptedPayload"]!!.jsonPrimitive.content, derived.aesKey)
        ) as JsonObject
        val deviceToken = pairedDec["token"]!!.jsonPrimitive.content
        val masterKeyBytes = java.util.Base64.getDecoder().decode(pairedDec["masterKey"]!!.jsonPrimitive.content)
        assertEquals("HTTP", pairedDec["proxyType"]!!.jsonPrimitive.content)
        assertEquals(10910, pairedDec["port"]!!.jsonPrimitive.int)
        assertFalse(XrayProfilePersistence.loadLanSharingSocks(mockContext))

        // 3. Session start fails cleanly with 503 if VPN is off
        fun signedSessionPayload(): String {
            val inner = buildJsonObject {
                put("client", "ПК-Тест")
                put("timestamp", System.currentTimeMillis() / 1000L)
                put("nonce", SentinelCrypto.generateNonce())
            }.toString()
            return buildJsonObject {
                put("token", deviceToken)
                put("encryptedPayload", SentinelCrypto.encrypt(inner, masterKeyBytes))
            }.toString()
        }
        val (startOffCode, _) = dispatch("POST /hotspot/session/start HTTP/1.1", signedSessionPayload(), bearer = deviceToken)
        assertEquals(503, startOffCode)

        // 4. With VPN running, session start synchronously triggers onReloadSync before responding 200 OK
        VpnManagerService._isRunningFlow.value = true
        VpnManagerService._activeLanSharingCompiled.value = false
        val (startOnCode, startOnResp) = dispatch("POST /hotspot/session/start HTTP/1.1", signedSessionPayload(), bearer = deviceToken)
        assertEquals(200, startOnCode)
        assertEquals(1, reloadCount.get())
        val startDec = Json.parseToJsonElement(
            SentinelCrypto.decrypt(startOnResp["encryptedPayload"]!!.jsonPrimitive.content, masterKeyBytes)
        ) as JsonObject
        assertEquals("HTTP", startDec["proxyType"]!!.jsonPrimitive.content)
        assertEquals(10910, startDec["httpPort"]!!.jsonPrimitive.int)

        // 5. Session stop disables LAN sharing
        val (stopCode, _) = dispatch("POST /hotspot/session/stop HTTP/1.1", signedSessionPayload(), bearer = deviceToken)
        assertEquals(200, stopCode)
        assertFalse(XrayProfilePersistence.loadLanSharing(mockContext))
    }
}
