package com.xprox.sentinel.service.xray
import com.xprox.sentinel.core.SentinelCore

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.net.InetAddress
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

    data class NextHopTarget(
        val host: String,
        val port: Int,
        val isUdpProtocol: Boolean = false
    ) {
        companion object {
            private val UDP_TYPES = setOf("HYSTERIA2", "HY2", "TUIC", "WIREGUARD", "WG")

            fun isUdpProtocolType(type: String): Boolean {
                return type.trim().uppercase() in UDP_TYPES
            }
        }
    }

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

    private val defaultUdpFallbackTargets = listOf(
        "1.1.1.1" to 443,
        "www.gstatic.com" to 443,
        "cp.cloudflare.com" to 443
    )

    private val ipv4Regex = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")
    private val ipv6CharsRegex = Regex("""^[0-9a-fA-F:.]+$""")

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
        onProgress: (attempt: Int, targetHost: String, elapsedMs: Long) -> Unit = { _, _, _ -> },
        nextHop: NextHopTarget? = null,
        udpFallbackTargets: List<Pair<String, Int>> = defaultUdpFallbackTargets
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

        // Phase B: Probe outbound connectivity through EntryCore's balancer/outbound.
        // For multi-hop chains with a TCP Hop 2, test direct SOCKS5 CONNECT to Hop 2 so blocked port-80
        // internet checks never falsely reject restricted relays. For UDP Hop 2, fall back to TCP/443 endpoints.
        var attempt = 0
        var lastError = "unknown"
        while (System.currentTimeMillis() < deadlineMs && isProcessAlive()) {
            attempt++
            val elapsedBeforeAttempt = System.currentTimeMillis() - startMs
            val remainingMs = (deadlineMs - System.currentTimeMillis()).toInt().coerceAtLeast(300)
            val attemptTimeout = minOf(perAttemptTimeoutMs, remainingMs)

            val (targetLabel, outcome) = when {
                nextHop != null && !nextHop.isUdpProtocol -> {
                    val label = "${nextHop.host}:${nextHop.port}"
                    onProgress(attempt, label, elapsedBeforeAttempt)
                    label to probeSocks5TcpConnect(
                        endpoint = endpoint,
                        targetHost = nextHop.host,
                        targetPort = nextHop.port,
                        timeoutMs = attemptTimeout
                    )
                }
                nextHop != null && nextHop.isUdpProtocol && udpFallbackTargets.isNotEmpty() -> {
                    val (fbHost, fbPort) = udpFallbackTargets[(attempt - 1) % udpFallbackTargets.size]
                    val label = "$fbHost:$fbPort"
                    onProgress(attempt, label, elapsedBeforeAttempt)
                    label to probeSocks5TcpConnect(
                        endpoint = endpoint,
                        targetHost = fbHost,
                        targetPort = fbPort,
                        timeoutMs = attemptTimeout
                    )
                }
                else -> {
                    val (targetHost, targetPath) = probeTargets[(attempt - 1) % probeTargets.size]
                    onProgress(attempt, targetHost, elapsedBeforeAttempt)
                    targetHost to probeSocks5Http(
                        endpoint = endpoint,
                        targetHost = targetHost,
                        targetPort = 80,
                        path = targetPath,
                        timeoutMs = attemptTimeout
                    )
                }
            }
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
            onAttemptLog("EntryCore probe #$attempt ($targetLabel) failed: $lastError")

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

    internal fun probeSocks5TcpConnect(
        endpoint: SocksEndpoint,
        targetHost: String,
        targetPort: Int,
        timeoutMs: Int = 2500
    ): Result<String> {
        val cleanHost = targetHost.trim()
        if (cleanHost.isEmpty()) {
            return Result.failure(IllegalArgumentException("Target host is empty"))
        }
        if (targetPort !in 1..65535) {
            return Result.failure(IllegalArgumentException("Invalid target port: $targetPort"))
        }

        val startedAtNs = System.nanoTime()
        return try {
            Socket().use { socket ->
                socket.soTimeout = timeoutMs
                socket.connect(InetSocketAddress(endpoint.host, endpoint.port), timeoutMs)
                val out = socket.getOutputStream()
                val inp = socket.getInputStream()

                val hasUserPass = !endpoint.username.isNullOrEmpty() || !endpoint.password.isNullOrEmpty()
                val greeting = if (hasUserPass) {
                    byteArrayOf(0x05, 0x02, 0x00, 0x02)
                } else {
                    byteArrayOf(0x05, 0x01, 0x00)
                }
                out.write(greeting)
                out.flush()

                val methodResp = readExact(inp, 2)
                if (methodResp[0] != 0x05.toByte()) {
                    return Result.failure(IllegalStateException("Invalid SOCKS5 greeting version: ${methodResp[0].toInt() and 0xFF}"))
                }
                when (val selectedMethod = methodResp[1].toInt() and 0xFF) {
                    0x00 -> Unit
                    0x02 -> {
                        val userBytes = (endpoint.username ?: "").toByteArray(Charsets.UTF_8)
                        val passBytes = (endpoint.password ?: "").toByteArray(Charsets.UTF_8)
                        if (userBytes.size > 255 || passBytes.size > 255) {
                            return Result.failure(IllegalArgumentException("SOCKS5 credentials exceed 255 bytes"))
                        }
                        val authReq = ByteArrayOutputStream(3 + userBytes.size + passBytes.size).apply {
                            write(0x01)
                            write(userBytes.size)
                            write(userBytes)
                            write(passBytes.size)
                            write(passBytes)
                        }
                        out.write(authReq.toByteArray())
                        out.flush()

                        val authResp = readExact(inp, 2)
                        if ((authResp[1].toInt() and 0xFF) != 0x00) {
                            return Result.failure(IllegalStateException("SOCKS5 auth failed (status=${authResp[1].toInt() and 0xFF})"))
                        }
                    }
                    0xFF -> return Result.failure(IllegalStateException("SOCKS5 proxy rejected all auth methods"))
                    else -> return Result.failure(IllegalStateException("Unsupported SOCKS5 auth method: $selectedMethod"))
                }

                val connectReq = ByteArrayOutputStream(32)
                connectReq.write(0x05)
                connectReq.write(0x01) // CONNECT
                connectReq.write(0x00)

                val literalIp = parseNumericIpLiteralOrNull(cleanHost)
                when {
                    literalIp != null && literalIp.size == 4 -> {
                        connectReq.write(0x01)
                        connectReq.write(literalIp)
                    }
                    literalIp != null && literalIp.size == 16 -> {
                        connectReq.write(0x04)
                        connectReq.write(literalIp)
                    }
                    else -> {
                        val hostBytes = cleanHost.toByteArray(Charsets.UTF_8)
                        if (hostBytes.size > 255) {
                            return Result.failure(IllegalArgumentException("Target domain exceeds 255 bytes"))
                        }
                        connectReq.write(0x03)
                        connectReq.write(hostBytes.size)
                        connectReq.write(hostBytes)
                    }
                }
                connectReq.write((targetPort ushr 8) and 0xFF)
                connectReq.write(targetPort and 0xFF)
                out.write(connectReq.toByteArray())
                out.flush()

                val replyHeader = readExact(inp, 4)
                if (replyHeader[0] != 0x05.toByte()) {
                    return Result.failure(IllegalStateException("Invalid SOCKS5 reply version: ${replyHeader[0].toInt() and 0xFF}"))
                }
                val replyCode = replyHeader[1].toInt() and 0xFF
                val bindAddrType = replyHeader[3].toInt() and 0xFF
                val remainingAddrLen = when (bindAddrType) {
                    0x01 -> 4
                    0x04 -> 16
                    0x03 -> readExact(inp, 1)[0].toInt() and 0xFF
                    else -> -1
                }
                if (remainingAddrLen >= 0) {
                    readExact(inp, remainingAddrLen + 2)
                }

                if (replyCode != 0x00) {
                    return Result.failure(IllegalStateException(socks5ReplyError(replyCode)))
                }

                val elapsedMs = ((System.nanoTime() - startedAtNs) / 1_000_000L).coerceAtLeast(1L)
                Result.success("SOCKS5 CONNECT $cleanHost:$targetPort (${elapsedMs}ms)")
            }
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.message ?: "SOCKS5 TCP probe failed", e))
        }
    }

    private fun parseNumericIpLiteralOrNull(host: String): ByteArray? {
        val unbracketed = host.trim().removePrefix("[").removeSuffix("]")
        val v4Match = ipv4Regex.matchEntire(unbracketed)
        if (v4Match != null) {
            val out = ByteArray(4)
            for (i in 0..3) {
                val octet = v4Match.groupValues[i + 1].toIntOrNull() ?: return null
                if (octet !in 0..255) return null
                out[i] = octet.toByte()
            }
            return out
        }
        val cleanV6 = unbracketed.substringBefore('%')
        if (cleanV6.contains(':') && ipv6CharsRegex.matches(cleanV6)) {
            return try {
                InetAddress.getByName(cleanV6).address.takeIf { it.size == 16 }
            } catch (_: Exception) {
                null
            }
        }
        return null
    }

    private fun readExact(input: InputStream, count: Int): ByteArray {
        val buf = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(buf, offset, count - offset)
            if (read < 0) throw EOFException("Unexpected EOF from SOCKS5 gateway ($offset/$count bytes)")
            offset += read
        }
        return buf
    }

    private fun socks5ReplyError(code: Int): String = when (code) {
        0x01 -> "SOCKS5 CONNECT failed: general failure (0x01)"
        0x02 -> "SOCKS5 CONNECT failed: not allowed by ruleset (0x02)"
        0x03 -> "SOCKS5 CONNECT failed: network unreachable (0x03)"
        0x04 -> "SOCKS5 CONNECT failed: host unreachable (0x04)"
        0x05 -> "SOCKS5 CONNECT failed: connection refused (0x05)"
        0x06 -> "SOCKS5 CONNECT failed: TTL expired (0x06)"
        0x07 -> "SOCKS5 CONNECT failed: command not supported (0x07)"
        0x08 -> "SOCKS5 CONNECT failed: address type not supported (0x08)"
        else -> "SOCKS5 CONNECT failed (reply=0x${code.toString(16)})"
    }

    internal fun probeSocks5Http(
        endpoint: SocksEndpoint,
        targetHost: String,
        targetPort: Int = 80,
        path: String = "/generate_204",
        timeoutMs: Int = 2500
    ): Result<String> {
        val targetUrl = "http://$targetHost:$targetPort$path"
        val res = SentinelCore.proxyPing(
            socksPort = endpoint.port,
            authUsername = endpoint.username ?: "",
            authPassword = endpoint.password ?: "",
            targetUrl = targetUrl,
            timeoutMs = timeoutMs
        )
        return if (res.success) {
            Result.success("HTTP/1.1 204 (${res.latencyMs.toInt()}ms)")
        } else {
            Result.failure(IllegalStateException(res.error ?: "SOCKS5 HTTP probe failed"))
        }
    }

    private fun isTcpPortOpen(host: String, port: Int, timeoutMs: Int): Boolean {
        return SentinelCore.pingHost(host, port, timeoutMs).success
    }
}
