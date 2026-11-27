package com.xprox.sentinel.service

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Verifies that an EntryCore SOCKS5 gateway can complete a real end-to-end outbound connection
 * before MainCore / exit hops are launched in multi-hop mode.
 *
 * Uses raw RFC 1928 / RFC 1929 SOCKS5 framing over a plain Socket so it never depends on
 * JVM-global `java.net.Authenticator` or leaks DNS queries locally.
 */
object EntryGatewayProber {

    data class SocksEndpoint(
        val host: String,
        val port: Int,
        val username: String?,
        val password: String?
    )

    data class ProbeResult(
        val ready: Boolean,
        val attempts: Int,
        val elapsedMs: Long,
        val detail: String
    )

    private val probeTargets = listOf(
        "www.gstatic.com" to "/generate_204",
        "cp.cloudflare.com" to "/generate_204"
    )

    fun parseEntrySocksEndpoint(entryConfigJson: String): SocksEndpoint? {
        return try {
            val root = Json.parseToJsonElement(entryConfigJson) as? JsonObject ?: return null
            val inbounds = root["inbounds"] as? JsonArray ?: return null
            val socksInbound = inbounds.mapNotNull { it as? JsonObject }.firstOrNull {
                (it["tag"] as? JsonPrimitive)?.content == "socks-in"
            } ?: inbounds.mapNotNull { it as? JsonObject }.firstOrNull {
                (it["protocol"] as? JsonPrimitive)?.content == "socks"
            } ?: return null

            val port = (socksInbound["port"] as? JsonPrimitive)?.intOrNull ?: return null
            if (port !in 1..65535) return null

            val rawListen = (socksInbound["listen"] as? JsonPrimitive)?.content?.trim().orEmpty()
            val host = when (rawListen) {
                "", "0.0.0.0" -> "127.0.0.1"
                "::" -> "::1"
                else -> rawListen
            }

            val settings = socksInbound["settings"] as? JsonObject
            val authMode = (settings?.get("auth") as? JsonPrimitive)?.content ?: "noauth"
            var username: String? = null
            var password: String? = null
            if (authMode == "password") {
                val firstAcc = (settings?.get("accounts") as? JsonArray)
                    ?.firstOrNull() as? JsonObject
                username = (firstAcc?.get("user") as? JsonPrimitive)?.content
                password = (firstAcc?.get("pass") as? JsonPrimitive)?.content
            }

            SocksEndpoint(host = host, port = port, username = username, password = password)
        } catch (_: Exception) {
            null
        }
    }

    fun waitUntilReady(
        endpoint: SocksEndpoint,
        totalTimeoutMs: Long = 15_000L,
        perAttemptTimeoutMs: Int = 2_500,
        retryDelayMs: Long = 300L,
        isProcessAlive: () -> Boolean,
        onAttemptLog: (String) -> Unit = {},
        onProgress: (attempt: Int, targetHost: String, elapsedMs: Long) -> Unit = { _, _, _ -> }
    ): ProbeResult {
        val startMs = System.currentTimeMillis()
        val deadlineMs = startMs + totalTimeoutMs

        // Phase A: Wait until EntryCore binds its local SOCKS5 port (normally < 150ms)
        var listening = false
        while (System.currentTimeMillis() < deadlineMs && isProcessAlive()) {
            if (isTcpPortOpen(endpoint.host, endpoint.port, 150)) {
                listening = true
                break
            }
            Thread.sleep(50)
        }
        if (!isProcessAlive()) {
            return ProbeResult(false, 0, System.currentTimeMillis() - startMs, "EntryCore exited before binding SOCKS5 port")
        }
        if (!listening) {
            return ProbeResult(false, 0, System.currentTimeMillis() - startMs, "EntryCore SOCKS5 port ${endpoint.host}:${endpoint.port} did not bind in time")
        }

        // Phase B: Probe end-to-end connectivity through EntryCore's balancer/outbound.
        // Gives burstObservatory time to evict broken cost-priority nodes (e.g., REALITY errors).
        var attempt = 0
        var lastError = "unknown"
        while (System.currentTimeMillis() < deadlineMs && isProcessAlive()) {
            attempt++
            val (targetHost, targetPath) = probeTargets[(attempt - 1) % probeTargets.size]
            val elapsedBeforeAttempt = System.currentTimeMillis() - startMs
            onProgress(attempt, targetHost, elapsedBeforeAttempt)
            val remainingMs = (deadlineMs - System.currentTimeMillis()).toInt().coerceAtLeast(300)
            val attemptTimeout = minOf(perAttemptTimeoutMs, remainingMs)

            val outcome = probeSocks5Http(
                endpoint = endpoint,
                targetHost = targetHost,
                targetPort = 80,
                path = targetPath,
                timeoutMs = attemptTimeout
            )
            if (outcome.isSuccess) {
                val elapsed = System.currentTimeMillis() - startMs
                return ProbeResult(
                    ready = true,
                    attempts = attempt,
                    elapsedMs = elapsed,
                    detail = outcome.getOrThrow()
                )
            }

            lastError = outcome.exceptionOrNull()?.message ?: "probe failed"
            onAttemptLog("EntryCore probe #$attempt ($targetHost) failed: $lastError")

            if (!isProcessAlive()) break
            val sleepMs = minOf(retryDelayMs, (deadlineMs - System.currentTimeMillis()).coerceAtLeast(0L))
            if (sleepMs > 0) Thread.sleep(sleepMs)
        }

        val elapsed = System.currentTimeMillis() - startMs
        return ProbeResult(
            ready = false,
            attempts = attempt,
            elapsedMs = elapsed,
            detail = if (!isProcessAlive()) "EntryCore terminated ($lastError)" else lastError
        )
    }

    internal fun probeSocks5Http(
        endpoint: SocksEndpoint,
        targetHost: String,
        targetPort: Int = 80,
        path: String = "/generate_204",
        timeoutMs: Int = 2500
    ): Result<String> {
        val socket = Socket()
        return try {
            socket.connect(InetSocketAddress(endpoint.host, endpoint.port), timeoutMs)
            socket.soTimeout = timeoutMs

            val input = socket.getInputStream()
            val output = socket.getOutputStream()

            val userBytes = endpoint.username?.toByteArray(Charsets.UTF_8)
            val passBytes = endpoint.password?.toByteArray(Charsets.UTF_8)
            val useAuth = userBytes != null && passBytes != null

            // 1. SOCKS5 greeting
            if (useAuth) {
                output.write(byteArrayOf(0x05, 0x01, 0x02))
            } else {
                output.write(byteArrayOf(0x05, 0x01, 0x00))
            }
            output.flush()

            val greetingReply = readExact(input, 2)
            if (greetingReply[0] != 0x05.toByte()) {
                return Result.failure(IllegalStateException("Invalid SOCKS version: ${greetingReply[0]}"))
            }
            val method = greetingReply[1].toInt() and 0xFF
            if (method == 0xFF) {
                return Result.failure(IllegalStateException("SOCKS5 auth method rejected"))
            }

            if (method == 0x02) {
                if (userBytes == null || passBytes == null || userBytes.size > 255 || passBytes.size > 255) {
                    return Result.failure(IllegalStateException("Missing or oversized SOCKS5 credentials"))
                }
                val authReq = ByteArray(3 + userBytes.size + passBytes.size)
                authReq[0] = 0x01
                authReq[1] = userBytes.size.toByte()
                System.arraycopy(userBytes, 0, authReq, 2, userBytes.size)
                authReq[2 + userBytes.size] = passBytes.size.toByte()
                System.arraycopy(passBytes, 0, authReq, 3 + userBytes.size, passBytes.size)
                output.write(authReq)
                output.flush()

                val authReply = readExact(input, 2)
                if (authReply[1] != 0x00.toByte()) {
                    return Result.failure(IllegalStateException("SOCKS5 authentication failed (${authReply[1]})"))
                }
            }

            // 2. SOCKS5 CONNECT (ATYP = 0x03 DOMAINNAME so EntryCore resolves remotely)
            val hostBytes = targetHost.toByteArray(Charsets.US_ASCII)
            if (hostBytes.size > 255) {
                return Result.failure(IllegalArgumentException("Target host too long"))
            }
            val connectReq = ByteArray(7 + hostBytes.size)
            connectReq[0] = 0x05
            connectReq[1] = 0x01 // CONNECT
            connectReq[2] = 0x00 // RSV
            connectReq[3] = 0x03 // DOMAINNAME
            connectReq[4] = hostBytes.size.toByte()
            System.arraycopy(hostBytes, 0, connectReq, 5, hostBytes.size)
            connectReq[5 + hostBytes.size] = ((targetPort ushr 8) and 0xFF).toByte()
            connectReq[6 + hostBytes.size] = (targetPort and 0xFF).toByte()
            output.write(connectReq)
            output.flush()

            val connectHead = readExact(input, 4)
            if (connectHead[1] != 0x00.toByte()) {
                return Result.failure(IllegalStateException("SOCKS5 CONNECT failed with code ${connectHead[1].toInt() and 0xFF}"))
            }
            when (connectHead[3].toInt() and 0xFF) {
                0x01 -> readExact(input, 4 + 2) // IPv4 + port
                0x04 -> readExact(input, 16 + 2) // IPv6 + port
                0x03 -> {
                    val len = readExact(input, 1)[0].toInt() and 0xFF
                    readExact(input, len + 2)
                }
                else -> return Result.failure(IllegalStateException("Unknown SOCKS5 bind ATYP: ${connectHead[3]}"))
            }

            // 3. HTTP health check over the established tunnel
            val httpReq = "GET $path HTTP/1.1\r\nHost: $targetHost\r\nUser-Agent: SentinelProbe/1.0\r\nConnection: close\r\n\r\n"
            output.write(httpReq.toByteArray(Charsets.US_ASCII))
            output.flush()

            val statusLine = readAsciiLine(input)
                ?: return Result.failure(EOFException("Empty HTTP response from EntryCore"))
            if (!statusLine.startsWith("HTTP/1.") || !(statusLine.contains(" 20") || statusLine.contains(" 30"))) {
                return Result.failure(IllegalStateException("Unexpected HTTP response: $statusLine"))
            }
            Result.success(statusLine)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            try {
                socket.close()
            } catch (_: Exception) {}
        }
    }

    private fun isTcpPortOpen(host: String, port: Int, timeoutMs: Int): Boolean {
        val s = Socket()
        return try {
            s.connect(InetSocketAddress(host, port), timeoutMs)
            true
        } catch (_: Exception) {
            false
        } finally {
            try {
                s.close()
            } catch (_: Exception) {}
        }
    }

    private fun readExact(input: InputStream, count: Int): ByteArray {
        val buf = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(buf, offset, count - offset)
            if (read < 0) throw EOFException("Unexpected EOF after $offset/$count bytes")
            offset += read
        }
        return buf
    }

    private fun readAsciiLine(input: InputStream, maxBytes: Int = 512): String? {
        val out = ByteArrayOutputStream()
        while (out.size() < maxBytes) {
            val b = input.read()
            if (b < 0) break
            if (b == '\n'.code) break
            if (b != '\r'.code) out.write(b)
        }
        if (out.size() == 0) return null
        return out.toString(Charsets.US_ASCII.name())
    }
}
