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
