package com.xprox.sentinel.service.xray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class EntryGatewayProberTest {

    @Test
    fun `parseEntrySocksEndpoint extracts ipv6 localhost and password auth credentials`() {
        val configJson = """
            {
              "inbounds": [
                {
                  "tag": "socks-in",
                  "listen": "::1",
                  "port": 10818,
                  "protocol": "socks",
                  "settings": {
                    "auth": "password",
                    "accounts": [
                      { "user": "entry-u", "pass": "entry-p" }
                    ],
                    "udp": true
                  }
                }
              ]
            }
        """.trimIndent()

        val endpoint = EntryGatewayProber.parseEntrySocksEndpoint(configJson)
        assertNotNull(endpoint)
        assertEquals("::1", endpoint!!.host)
        assertEquals(10818, endpoint.port)
        assertEquals("entry-u", endpoint.username)
        assertEquals("entry-p", endpoint.password)
    }

    @Test
    fun `parseEntrySocksEndpoint normalizes wildcard listen addresses and handles noauth`() {
        val configJson = """
            {
              "inbounds": [
                {
                  "listen": "0.0.0.0",
                  "port": 2080,
                  "protocol": "socks",
                  "settings": {
                    "auth": "noauth"
                  }
                }
              ]
            }
        """.trimIndent()

        val endpoint = EntryGatewayProber.parseEntrySocksEndpoint(configJson)
        assertNotNull(endpoint)
        assertEquals("127.0.0.1", endpoint!!.host)
        assertEquals(2080, endpoint.port)
        assertNull(endpoint.username)
        assertNull(endpoint.password)
    }

    @Test
    fun `parseEntrySocksEndpoint returns null when no valid socks inbound exists`() {
        assertNull(EntryGatewayProber.parseEntrySocksEndpoint("{ invalid"))
        assertNull(EntryGatewayProber.parseEntrySocksEndpoint("""{"inbounds":[{"protocol":"http","port":8080}]}"""))
    }

    @Test
    fun `waitUntilReady retries failed attempts and succeeds once mock SOCKS5 gateway returns 204`() {
        val attemptCounter = AtomicInteger(0)
        val server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newCachedThreadPool()

        val acceptFuture = executor.submit {
            while (!server.isClosed) {
                val client = try {
                    server.accept()
                } catch (_: Exception) {
                    break
                }
                executor.submit {
                    client.use { sock ->
                        val input = BufferedInputStream(sock.getInputStream())
                        val output = BufferedOutputStream(sock.getOutputStream())

                        // Greeting: VER=5, NMETHODS, METHODS... (Phase A isTcpPortOpen closes cleanly with -1)
                        val ver = input.read()
                        if (ver == -1) return@use
                        val nMethods = input.read()
                        if (ver != 0x05 || nMethods <= 0) return@use
                        val attempt = attemptCounter.incrementAndGet()
                        val methods = ByteArray(nMethods)
                        input.read(methods)

                        // Select username/password auth (0x02)
                        output.write(byteArrayOf(0x05, 0x02))
                        output.flush()

                        // RFC 1929 auth packet: VER=1, ULEN, UNAME, PLEN, PASSWD
                        val authVer = input.read()
                        val uLen = input.read()
                        if (authVer != 0x01 || uLen <= 0) return@use
                        val uname = ByteArray(uLen).also { input.read(it) }
                        val pLen = input.read()
                        val passwd = ByteArray(pLen).also { input.read(it) }
                        val authOk = String(uname) == "u1" && String(passwd) == "p1"
                        output.write(byteArrayOf(0x01, if (authOk) 0x00 else 0x01))
                        output.flush()
                        if (!authOk) return@use

                        // SOCKS5 CONNECT header: VER, CMD, RSV, ATYP, DST...
                        val reqHeader = ByteArray(4)
                        if (input.read(reqHeader) != 4) return@use
                        val atyp = reqHeader[3].toInt() and 0xFF
                        when (atyp) {
                            0x01 -> input.read(ByteArray(4))
                            0x03 -> {
                                val domLen = input.read()
                                input.read(ByteArray(domLen))
                            }
                            0x04 -> input.read(ByteArray(16))
                        }
                        input.read(ByteArray(2)) // port

                        if (attempt < 3) {
                            // Simulate dead cost 0.1 Reality node / upstream connect failure on first 2 probes
                            output.write(byteArrayOf(0x05, 0x04, 0x00, 0x01, 0, 0, 0, 0, 0, 0))
                            output.flush()
                            return@use
                        }

                        // Attempt 3 succeeds: grant SOCKS5 tunnel and answer HTTP 204
                        output.write(byteArrayOf(0x05, 0x00, 0x00, 0x01, 0, 0, 0, 0, 0, 0))
                        output.flush()

                        // Drain client HTTP GET request headers briefly
                        val reqBuf = ByteArray(512)
                        input.read(reqBuf)

                        val http204 = "HTTP/1.1 204 No Content\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                        output.write(http204.toByteArray(Charsets.US_ASCII))
                        output.flush()
                    }
                }
            }
        }

        try {
            val logs = mutableListOf<String>()
            val progressAttempts = mutableListOf<Int>()
            val result = EntryGatewayProber.waitUntilReady(
                endpoint = EntryGatewayProber.SocksEndpoint(
                    host = "127.0.0.1",
                    port = server.localPort,
                    username = "u1",
                    password = "p1"
                ),
                totalTimeoutMs = 5_000L,
                perAttemptTimeoutMs = 1_000,
                retryDelayMs = 50L,
                isProcessAlive = { true },
                onAttemptLog = { logs.add(it) },
                onProgress = { attempt, _, _ -> progressAttempts.add(attempt) }
            )

            assertTrue("Expected prober to become ready on attempt #3, got: ${result.detail}", result.ready)
            assertEquals(3, result.attempts)
            assertEquals(2, logs.size)
            assertEquals(listOf(1, 2, 3), progressAttempts)
            assertTrue("Expected 204 detail, got: ${result.detail}", result.detail.contains("204"))
        } finally {
            server.close()
            acceptFuture.cancel(true)
            executor.shutdownNow()
        }
    }

    @Test
    fun `waitUntilReady aborts immediately when entry process dies`() {
        val server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val port = server.localPort
        server.close()

        val result = EntryGatewayProber.waitUntilReady(
            endpoint = EntryGatewayProber.SocksEndpoint("127.0.0.1", port, null, null),
            totalTimeoutMs = 5_000L,
            perAttemptTimeoutMs = 200,
            retryDelayMs = 50L,
            isProcessAlive = { false }
        )

        assertFalse(result.ready)
        assertTrue(result.detail.contains("exited", ignoreCase = true))
    }

    @Test
    fun `waitUntilReady returns false after timeout when gateway closes connections without 204`() {
        val server = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        executor.submit {
            while (!server.isClosed) {
                try {
                    val s = server.accept()
                    s.close()
                } catch (_: Exception) {
                    break
                }
            }
        }

        try {
            val result = EntryGatewayProber.waitUntilReady(
                endpoint = EntryGatewayProber.SocksEndpoint("127.0.0.1", server.localPort, null, null),
                totalTimeoutMs = 350L,
                perAttemptTimeoutMs = 150,
                retryDelayMs = 40L,
                isProcessAlive = { true }
            )
            assertFalse(result.ready)
            assertTrue(result.attempts >= 1)
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    @Test
    fun `waitUntilReady uses direct SOCKS5 CONNECT with auth to TCP nextHop without hitting port 80`() {
        val requestedPorts = mutableListOf<Int>()
        val requestedHosts = mutableListOf<String>()
        var sawAuth = false

        val mockSocks = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        val future = executor.submit {
            while (!mockSocks.isClosed) {
                try {
                    mockSocks.accept().use { client ->
                        client.soTimeout = 2000
                        val inp = client.getInputStream()
                        val out = client.getOutputStream()

                        val ver = inp.read()
                        val nMethods = inp.read()
                        if (ver != 0x05 || nMethods <= 0) return@use
                        val methods = ByteArray(nMethods)
                        var mOff = 0
                        while (mOff < nMethods) {
                            val r = inp.read(methods, mOff, nMethods - mOff)
                            if (r < 0) return@use
                            mOff += r
                        }
                        if (methods.any { it.toInt() == 0x02 }) {
                            out.write(byteArrayOf(0x05, 0x02))
                            out.flush()
                            val authVer = inp.read()
                            val uLen = inp.read()
                            val uBytes = ByteArray(uLen).also { inp.read(it) }
                            val pLen = inp.read()
                            val pBytes = ByteArray(pLen).also { inp.read(it) }
                            sawAuth = authVer == 0x01 &&
                                String(uBytes, Charsets.UTF_8) == "entry-u" &&
                                String(pBytes, Charsets.UTF_8) == "entry-p"
                            out.write(byteArrayOf(0x01, if (sawAuth) 0x00 else 0x01))
                            out.flush()
                            if (!sawAuth) return@use
                        } else {
                            out.write(byteArrayOf(0x05, 0x00))
                            out.flush()
                        }

                        val reqHdr = ByteArray(4)
                        var hOff = 0
                        while (hOff < 4) {
                            val r = inp.read(reqHdr, hOff, 4 - hOff)
                            if (r < 0) return@use
                            hOff += r
                        }
                        val atyp = reqHdr[3].toInt() and 0xFF
                        val host = when (atyp) {
                            0x01 -> {
                                val ip = ByteArray(4).also { inp.read(it) }
                                InetAddress.getByAddress(ip).hostAddress ?: ""
                            }
                            0x03 -> {
                                val dLen = inp.read()
                                val dom = ByteArray(dLen).also { inp.read(it) }
                                String(dom, Charsets.UTF_8)
                            }
                            else -> ""
                        }
                        val pHi = inp.read()
                        val pLo = inp.read()
                        val dstPort = ((pHi and 0xFF) shl 8) or (pLo and 0xFF)
                        synchronized(requestedHosts) {
                            requestedHosts.add(host)
                            requestedPorts.add(dstPort)
                        }

                        out.write(byteArrayOf(0x05, 0x00, 0x00, 0x01, 127, 0, 0, 1, 0, 0))
                        out.flush()
                    }
                } catch (_: Exception) {
                    if (mockSocks.isClosed) break
                }
            }
        }

        try {
            val result = EntryGatewayProber.waitUntilReady(
                endpoint = EntryGatewayProber.SocksEndpoint("127.0.0.1", mockSocks.localPort, "entry-u", "entry-p"),
                totalTimeoutMs = 3_000L,
                perAttemptTimeoutMs = 1_000,
                retryDelayMs = 50L,
                isProcessAlive = { true },
                nextHop = EntryGatewayProber.NextHopTarget("hop2.example.org", 8443, isUdpProtocol = false)
            )
            assertTrue("Expected SOCKS5 CONNECT readiness, got: ${result.detail}", result.ready)
            assertTrue("Expected RFC 1929 SOCKS5 auth to be used", sawAuth)
            assertTrue("Expected ATYP=0x03 target host hop2.example.org, got $requestedHosts", requestedHosts.contains("hop2.example.org"))
            assertTrue("Expected target port 8443 (never port 80), got $requestedPorts", requestedPorts.contains(8443) && !requestedPorts.contains(80))
        } finally {
            mockSocks.close()
            future.cancel(true)
            executor.shutdownNow()
        }
    }

    @Test
    fun `waitUntilReady uses fallback TCP endpoints when nextHop is UDP protocol`() {
        assertTrue(EntryGatewayProber.NextHopTarget.isUdpProtocolType("HYSTERIA2"))
        assertTrue(EntryGatewayProber.NextHopTarget.isUdpProtocolType("WireGuard"))
        assertFalse(EntryGatewayProber.NextHopTarget.isUdpProtocolType("VLESS"))

        val requestedTargets = mutableListOf<String>()
        val mockSocks = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val executor = Executors.newSingleThreadExecutor()
        val future = executor.submit {
            while (!mockSocks.isClosed) {
                try {
                    mockSocks.accept().use { client ->
                        val inp = client.getInputStream()
                        val out = client.getOutputStream()
                        val ver = inp.read()
                        val n = inp.read()
                        if (ver != 0x05 || n <= 0) return@use
                        inp.read(ByteArray(n))
                        out.write(byteArrayOf(0x05, 0x00))
                        out.flush()

                        val hdr = ByteArray(4)
                        inp.read(hdr)
                        val host = when (hdr[3].toInt() and 0xFF) {
                            0x01 -> InetAddress.getByAddress(ByteArray(4).also { inp.read(it) }).hostAddress ?: ""
                            0x03 -> String(ByteArray(inp.read()).also { inp.read(it) }, Charsets.UTF_8)
                            else -> ""
                        }
                        val dstPort = ((inp.read() and 0xFF) shl 8) or (inp.read() and 0xFF)
                        synchronized(requestedTargets) { requestedTargets.add("$host:$dstPort") }
                        out.write(byteArrayOf(0x05, 0x00, 0x00, 0x01, 127, 0, 0, 1, 0, 0))
                        out.flush()
                    }
                } catch (_: Exception) {
                    if (mockSocks.isClosed) break
                }
            }
        }

        try {
            val result = EntryGatewayProber.waitUntilReady(
                endpoint = EntryGatewayProber.SocksEndpoint("127.0.0.1", mockSocks.localPort, null, null),
                totalTimeoutMs = 3_000L,
                perAttemptTimeoutMs = 1_000,
                retryDelayMs = 50L,
                isProcessAlive = { true },
                nextHop = EntryGatewayProber.NextHopTarget("udp-hop2.example.org", 51820, isUdpProtocol = true),
                udpFallbackTargets = listOf("1.1.1.1" to 443)
            )
            assertTrue("Expected UDP fallback probe readiness, got: ${result.detail}", result.ready)
            assertTrue("Expected fallback target 1.1.1.1:443 instead of UDP port 51820, got $requestedTargets", requestedTargets == listOf("1.1.1.1:443"))
        } finally {
            mockSocks.close()
            future.cancel(true)
            executor.shutdownNow()
        }
    }
}
