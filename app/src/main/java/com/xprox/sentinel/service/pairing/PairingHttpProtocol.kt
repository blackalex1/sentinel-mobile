package com.xprox.sentinel.service.pairing

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket

internal data class ParsedPairingHttpRequest(
    val requestLine: String,
    val bearerToken: String?,
    val originHeader: String?,
    val requestBody: String,
    val payloadTooLarge: Boolean = false
)

/**
 * Low-level HTTP framing helpers for [com.xprox.sentinel.service.pairing.SentinelPairingServer].
 */
internal object PairingHttpProtocol {
    internal const val MAX_CONTENT_LENGTH_BYTES = 64 * 1024
    private const val MAX_HEADER_BYTES = 16 * 1024

    fun readRequest(socket: Socket): ParsedPairingHttpRequest? {
        val input = BufferedInputStream(socket.getInputStream())
        val requestLine = readHeaderLine(input) ?: return null
        var contentLength = 0
        var invalidContentLength = false
        var authHeader: String? = null
        var originHeader: String? = null
        var totalHeaderBytes = requestLine.length
        var line = readHeaderLine(input)
        while (!line.isNullOrEmpty()) {
            totalHeaderBytes += line.length
            if (totalHeaderBytes > MAX_HEADER_BYTES) {
                invalidContentLength = true
                break
            }
            when {
                line.startsWith("Content-Length:", ignoreCase = true) -> {
                    val parsed = line.substring(15).trim().toIntOrNull()
                    if (parsed == null || parsed < 0 || parsed > MAX_CONTENT_LENGTH_BYTES) {
                        invalidContentLength = true
                    } else {
                        contentLength = parsed
                    }
                }
                line.startsWith("Authorization:", ignoreCase = true) -> {
                    authHeader = line.substring(14).trim()
                }
                line.startsWith("Origin:", ignoreCase = true) -> {
                    originHeader = line.substring(7).trim()
                }
            }
            line = readHeaderLine(input)
        }

        val bearerToken = if (authHeader?.startsWith("Bearer ", ignoreCase = true) == true) {
            authHeader.substring(7).trim()
        } else {
            null
        }

        if (invalidContentLength) {
            return ParsedPairingHttpRequest(
                requestLine = requestLine,
                bearerToken = bearerToken,
                originHeader = originHeader,
                requestBody = "",
                payloadTooLarge = true
            )
        }

        var requestBody = ""
        if (contentLength > 0) {
            val bodyBytes = ByteArray(contentLength)
            var readSoFar = 0
            while (readSoFar < contentLength) {
                val r = input.read(bodyBytes, readSoFar, contentLength - readSoFar)
                if (r == -1) break
                readSoFar += r
            }
            requestBody = String(bodyBytes, 0, readSoFar, Charsets.UTF_8)
        }

        return ParsedPairingHttpRequest(
            requestLine = requestLine,
            bearerToken = bearerToken,
            originHeader = originHeader,
            requestBody = requestBody
        )
    }

    private fun readHeaderLine(input: InputStream): String? {
        val out = ByteArrayOutputStream(128)
        var sawAny = false
        while (out.size() < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b == -1) {
                return if (sawAny) String(out.toByteArray(), Charsets.UTF_8) else null
            }
            sawAny = true
            if (b == '\n'.code) {
                val bytes = out.toByteArray()
                val len = if (bytes.isNotEmpty() && bytes[bytes.size - 1] == '\r'.code.toByte()) bytes.size - 1 else bytes.size
                return String(bytes, 0, len, Charsets.UTF_8)
            }
            out.write(b)
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }

    fun extractTokenFromRawBody(body: String): String? {
        return try {
            val obj = parseJsonObjectOrNull(body) ?: return null
            (obj["token"] as? JsonPrimitive)?.content?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }

    fun extractEncryptedPayload(body: String): String {
        return try {
            val obj = parseJsonObjectOrNull(body) ?: return ""
            val ep = (obj["encryptedPayload"] as? JsonPrimitive)?.content
            if (!ep.isNullOrEmpty()) ep else (obj["payload"] as? JsonPrimitive)?.content.orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    internal fun parseJsonObjectOrNull(body: String): JsonObject? {
        if (body.isBlank()) return null
        return Json.parseToJsonElement(body) as? JsonObject
    }

    fun sendJsonResponse(out: OutputStream, statusCode: Int, statusText: String, jsonBytes: ByteArray) {
        val response = "HTTP/1.1 $statusCode $statusText\r\n" +
            "Content-Type: application/json; charset=UTF-8\r\n" +
            "X-Content-Type-Options: nosniff\r\n" +
            "Content-Length: ${jsonBytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        out.write(response.toByteArray(Charsets.UTF_8))
        out.write(jsonBytes)
        out.flush()
    }

    fun sendError(out: OutputStream, statusCode: Int, statusText: String, message: String) {
        val json = buildJsonObject {
            put("success", false)
            put("error", message)
        }
        sendJsonResponse(out, statusCode, statusText, json.toString().toByteArray(Charsets.UTF_8))
    }
}
