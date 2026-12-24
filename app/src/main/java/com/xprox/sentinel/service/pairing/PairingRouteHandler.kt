package com.xprox.sentinel.service.pairing

import android.content.Context
import android.util.Log
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.crypto.SentinelCrypto
import com.xprox.sentinel.service.vpn.VpnManagerService
import com.xprox.sentinel.service.vpn.VpnServiceController
import com.xprox.sentinel.service.xray.XrayProcessManager
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.io.OutputStream
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private data class EffectiveLanProxyConfig(
    val proxyType: String,
    val primaryPort: Int,
    val socksPort: Int,
    val httpPort: Int,
    val authRequired: Boolean,
    val username: String?,
    val password: String?
)

private data class PendingEcdhPairingSession(
    val sessionId: String,
    val clientName: String,
    val aesKey: ByteArray,
    val sasCode: String,
    val expiresAtMs: Long
)

/**
 * Route dispatcher for Sentinel Desktop pairing and hotspot proxy control endpoints.
 */
internal class PairingRouteHandler(
    private val context: Context,
    private val activePortProvider: () -> Int,
    private val onReloadSync: (() -> Boolean)? = null,
    private val onTryEnsureVpnRunning: (() -> Boolean)? = null
) {
    companion object {
        private const val TAG = "PairingRouteHandler"
        private const val REQUEST_TIME_WINDOW_SEC = 120L
        private const val NONCE_TTL_MS = 180_000L
        private const val PAIRING_SESSION_TTL_MS = 45_000L
        private const val MAX_TRACKED_NONCES = 2048
    }

    private val pendingSessions = ConcurrentHashMap<String, PendingEcdhPairingSession>()
    private val seenNonces = ConcurrentHashMap<String, Long>()

    fun handle(
        request: ParsedPairingHttpRequest,
        out: OutputStream,
        socksPort: Int,
        httpPort: Int,
        username: String?,
        token: String?
    ) {
        if (request.payloadTooLarge) {
            PairingHttpProtocol.sendError(out, 413, "Payload Too Large", "Превышен допустимый размер тела запроса")
            return
        }

        if (!request.originHeader.isNullOrBlank() && !request.originHeader.equals("null", ignoreCase = true)) {
            PairingHttpProtocol.sendError(
                out,
                403,
                "Forbidden",
                "Браузерные кросс-доменные запросы (CORS) заблокированы в целях безопасности"
            )
            return
        }

        val line = request.requestLine
        if (line.startsWith("OPTIONS", ignoreCase = true)) {
            PairingHttpProtocol.sendError(out, 405, "Method Not Allowed", "Method Not Allowed")
            return
        }

        when {
            line.startsWith("GET /pair/ping", ignoreCase = true) ||
                line.startsWith("GET /ping", ignoreCase = true) ||
                line.startsWith("GET /pair/status", ignoreCase = true) -> {
                handlePing(out)
            }
            line.startsWith("POST /pair/init", ignoreCase = true) -> {
                handlePairInit(request.requestBody, out)
            }
            line.startsWith("POST /pair/request", ignoreCase = true) -> {
                handlePairRequest(request.requestBody, out, socksPort, httpPort, username, token)
            }
            line.startsWith("POST /hotspot/session/start", ignoreCase = true) ||
                line.startsWith("POST /pair/connect", ignoreCase = true) -> {
                handleSessionStart(request, out, socksPort, httpPort, username, token)
            }
            line.startsWith("POST /hotspot/session/stop", ignoreCase = true) ||
                line.startsWith("POST /pair/disconnect", ignoreCase = true) -> {
                handleSessionStop(request, out)
            }
            line.startsWith("GET /pair/config", ignoreCase = true) ||
                line.startsWith("GET /config", ignoreCase = true) -> {
                handlePairConfig(request.bearerToken, out, socksPort, httpPort, username, token)
            }
            else -> {
                PairingHttpProtocol.sendError(out, 400, "Bad Request", "Неизвестный запрос")
            }
        }
    }

    internal fun validateFreshness(timestampSec: Long, nonce: String, nowMs: Long = System.currentTimeMillis()): String? {
        val nowSec = nowMs / 1000L
        if (timestampSec <= 0L || kotlin.math.abs(nowSec - timestampSec) > REQUEST_TIME_WINDOW_SEC) {
            return "Недействительный или устаревший timestamp запроса"
        }
        val cleanNonce = nonce.trim()
        if (cleanNonce.length < 8) {
            return "Отсутствует корректный nonce запроса"
        }

        // Prune expired nonces before enforcing uniqueness
        if (seenNonces.size > MAX_TRACKED_NONCES) {
            seenNonces.entries.removeIf { it.value < nowMs }
        }
        val prevExpiry = seenNonces.putIfAbsent(cleanNonce, nowMs + NONCE_TTL_MS)
        if (prevExpiry != null) {
            if (prevExpiry >= nowMs) {
                return "Повторное использование nonce (атака повтора)"
            }
            seenNonces[cleanNonce] = nowMs + NONCE_TTL_MS
        }
        return null
    }

    private fun handlePing(out: OutputStream) {
        val activeClient = XrayProfilePersistence.activeHotspotSessionClient.value
        val isLanSharing = XrayProfilePersistence.loadLanSharing(context)
        val pingJson = buildJsonObject {
            put("status", "ok")
            put("service", "SentinelPairingServer")
            put("protocolVersion", 2)
            put("activePort", activePortProvider())
            put("hotspotActive", isLanSharing)
            put("vpnActive", VpnManagerService.isRunningFlow.value)
            if (!activeClient.isNullOrEmpty()) {
                put("activeClient", activeClient)
            }
        }
        PairingHttpProtocol.sendJsonResponse(out, 200, "OK", pingJson.toString().toByteArray(Charsets.UTF_8))
    }

    private fun handlePairInit(requestBody: String, out: OutputStream) {
        if (SentinelPairingManager.hasPendingRequest()) {
            PairingHttpProtocol.sendError(
                out,
                429,
                "Too Many Requests",
                "Запрос сопряжения уже ожидает подтверждения на устройстве"
            )
            return
        }

        val jsonReq = try {
            if (requestBody.isNotBlank()) {
                (Json.parseToJsonElement(requestBody) as? JsonObject) ?: run {
                    PairingHttpProtocol.sendError(out, 400, "Bad Request", "Некорректный JSON")
                    return
                }
            } else {
                JsonObject(emptyMap())
            }
        } catch (_: Exception) {
            PairingHttpProtocol.sendError(out, 400, "Bad Request", "Некорректный JSON")
            return
        }

        val clientPub = jsonReq.optStr("clientPublicKey").trim()
        if (clientPub.isEmpty()) {
            PairingHttpProtocol.sendError(out, 400, "Bad Request", "Требуется ECDH clientPublicKey")
            return
        }
        val freshnessError = validateFreshness(
            timestampSec = jsonReq.optLong("timestamp"),
            nonce = jsonReq.optStr("nonce")
        )
        if (freshnessError != null) {
            PairingHttpProtocol.sendError(out, 400, "Bad Request", freshnessError)
            return
        }

        val clientName = jsonReq.optStr("clientName", "Sentinel Desktop Windows").ifBlank { "Sentinel Desktop Windows" }
        val nowMs = System.currentTimeMillis()
        pendingSessions.entries.removeIf { it.value.expiresAtMs < nowMs }

        val derivedPair = try {
            val serverPair = SentinelCrypto.generateEcdhP256KeyPair()
            val derived = SentinelCrypto.deriveEcdhSessionKeys(
                privateKey = serverPair.privateKey,
                peerPublicKeySpkiBase64 = clientPub,
                clientPublicKeyBase64 = clientPub,
                serverPublicKeyBase64 = serverPair.publicKeySpkiBase64
            )
            serverPair.publicKeySpkiBase64 to derived
        } catch (e: Exception) {
            Log.w(TAG, "Invalid ECDH client public key in /pair/init", e)
            PairingHttpProtocol.sendError(out, 400, "Bad Request", "Некорректный публичный ключ ECDH P-256")
            return
        }

        val sessionId = UUID.randomUUID().toString()
        pendingSessions[sessionId] = PendingEcdhPairingSession(
            sessionId = sessionId,
            clientName = clientName,
            aesKey = derivedPair.second.aesKey,
            sasCode = derivedPair.second.sasCode,
            expiresAtMs = nowMs + PAIRING_SESSION_TTL_MS
        )

        val resp = buildJsonObject {
            put("success", true)
            put("pairSessionId", sessionId)
            put("serverPublicKey", derivedPair.first)
        }
        PairingHttpProtocol.sendJsonResponse(out, 200, "OK", resp.toString().toByteArray(Charsets.UTF_8))
    }

    private fun handlePairRequest(
        requestBody: String,
        out: OutputStream,
        socksPort: Int,
        httpPort: Int,
        username: String?,
        token: String?
    ) {
        if (SentinelPairingManager.hasPendingRequest()) {
            PairingHttpProtocol.sendError(
                out,
                429,
                "Too Many Requests",
                "Запрос сопряжения уже ожидает подтверждения на устройстве"
            )
            return
        }

        val jsonReq = try {
            if (requestBody.isNotBlank()) {
                (Json.parseToJsonElement(requestBody) as? JsonObject) ?: JsonObject(emptyMap())
            } else {
                JsonObject(emptyMap())
            }
        } catch (_: Exception) {
            PairingHttpProtocol.sendError(out, 400, "Bad Request", "Некорректный JSON")
            return
        }

        val sessionId = jsonReq.optStr("pairSessionId").trim()
        val encryptedReq = PairingHttpProtocol.extractEncryptedPayload(requestBody)
        if (sessionId.isEmpty() || encryptedReq.isEmpty()) {
            PairingHttpProtocol.sendError(
                out,
                400,
                "Bad Request",
                "Требуется защищённый ECDH-запрос (pairSessionId + encryptedPayload)"
            )
            return
        }

        val session = pendingSessions.remove(sessionId)
        if (session == null || session.expiresAtMs < System.currentTimeMillis()) {
            PairingHttpProtocol.sendError(out, 401, "Unauthorized", "Сессия сопряжения не найдена или истекла")
            return
        }

        val innerJson = try {
            (Json.parseToJsonElement(SentinelCrypto.decrypt(encryptedReq, session.aesKey)) as? JsonObject)
                ?: throw IllegalArgumentException("Expected JSON object")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to decrypt ECDH /pair/request payload", e)
            PairingHttpProtocol.sendError(out, 401, "Unauthorized", "Ошибка расшифровки запроса сопряжения")
            return
        }

        val freshnessError = validateFreshness(
            timestampSec = innerJson.optLong("timestamp"),
            nonce = innerJson.optStr("nonce")
        )
        if (freshnessError != null) {
            PairingHttpProtocol.sendError(out, 400, "Bad Request", freshnessError)
            return
        }

        val claimedSas = innerJson.optStr("sasCode").trim()
        if (claimedSas != session.sasCode) {
            PairingHttpProtocol.sendError(out, 403, "Forbidden", "Несовпадение кода подтверждения SAS")
            return
        }

        val clientName = innerJson.optStr("clientName", session.clientName).ifBlank { session.clientName }
        val latch = CountDownLatch(1)
        var userApproved = false

        HotspotNotificationHelper.showPairingAttemptNotification(context, clientName, session.sasCode)
        val scheduled = SentinelPairingManager.requestApproval(clientName, session.sasCode) { approved ->
            userApproved = approved
            latch.countDown()
        }

        if (!scheduled) {
            HotspotNotificationHelper.dismissPairingAttemptNotification(context)
            PairingHttpProtocol.sendError(out, 429, "Too Many Requests", "Не удалось запланировать сопряжение")
            return
        }

        val responded = latch.await(30, TimeUnit.SECONDS)
        HotspotNotificationHelper.dismissPairingAttemptNotification(context)

        if (!responded || !userApproved) {
            PairingHttpProtocol.sendError(out, 403, "Forbidden", "Сопряжение отклонено пользователем или истекло время")
            return
        }

        val masterKeyBytes = SentinelCrypto.generate256BitKey()
        val masterKeyBase64 = Base64.getEncoder().encodeToString(masterKeyBytes)
        val deviceToken = SentinelCrypto.generateDeviceToken()

        XrayProfilePersistence.savePairedDevice(context, deviceToken, masterKeyBase64, clientName)
        XrayProfilePersistence.setHotspotActiveSession(clientName)
        val wasLanReadyInCore = VpnManagerService.activeLanSharingCompiledFlow.value &&
            (!XrayProcessManager.isInstalled(context) || XrayProcessManager.isMainProcessRunning())
        val needsReloadForNewChoices = !XrayProfilePersistence.loadLanSharing(context) ||
            (!XrayProfilePersistence.loadLanSharingSocks(context) && !XrayProfilePersistence.loadLanSharingHttp(context))
        ensureLanSharingPrefsEnabled()

        if (VpnManagerService.isRunningFlow.value && (!wasLanReadyInCore || needsReloadForNewChoices)) {
            performSyncReloadOrFallback()
        }
        val lanCfg = resolveEffectiveLanProxyConfig(socksPort, httpPort, username, token)

        val confidentialPayload = buildJsonObject {
            putProxyConfigFields(lanCfg)
            put("token", deviceToken)
            put("masterKey", masterKeyBase64)
            put("sasVerified", session.sasCode)
        }
        val encryptedPayload = SentinelCrypto.encrypt(confidentialPayload.toString(), session.aesKey)

        val jsonResp = buildJsonObject {
            put("success", true)
            put("encryptedPayload", encryptedPayload)
        }
        HotspotNotificationHelper.showHotspotProxyingNotification(
            context,
            clientName,
            lanCfg.primaryPort,
            lanCfg.proxyType
        )
        PairingHttpProtocol.sendJsonResponse(out, 200, "OK", jsonResp.toString().toByteArray(Charsets.UTF_8))
    }

    private fun handleSessionStart(
        request: ParsedPairingHttpRequest,
        out: OutputStream,
        socksPort: Int,
        httpPort: Int,
        username: String?,
        token: String?
    ) {
        val tokenToVerify = request.bearerToken ?: PairingHttpProtocol.extractTokenFromRawBody(request.requestBody)
        if (tokenToVerify == null) {
            PairingHttpProtocol.sendError(out, 401, "Unauthorized", "Отсутствует токен авторизации устройства")
            return
        }
        val masterKey = XrayProfilePersistence.getPairedDeviceKey(context, tokenToVerify)
        if (masterKey == null) {
            PairingHttpProtocol.sendError(out, 401, "Unauthorized", "Неизвестное или неавторизованное устройство")
            return
        }

        val encryptedBody = PairingHttpProtocol.extractEncryptedPayload(request.requestBody)
        if (encryptedBody.isEmpty()) {
            PairingHttpProtocol.sendError(out, 401, "Unauthorized", "Требуется зашифрованный payload сессии")
            return
        }

        val decJson = try {
            (Json.parseToJsonElement(SentinelCrypto.decrypt(encryptedBody, masterKey)) as? JsonObject)
                ?: throw IllegalArgumentException("Expected JSON object")
        } catch (e: Exception) {
            Log.w(TAG, "Rejecting /hotspot/session/start due to decryption failure", e)
            PairingHttpProtocol.sendError(out, 401, "Unauthorized", "Ошибка расшифровки параметров сессии")
            return
        }

        val freshnessError = validateFreshness(
            timestampSec = decJson.optLong("timestamp"),
            nonce = decJson.optStr("nonce")
        )
        if (freshnessError != null) {
            PairingHttpProtocol.sendError(out, 400, "Bad Request", freshnessError)
            return
        }

        val clientName = decJson.optStr("client", "Sentinel Desktop").ifBlank { "Sentinel Desktop" }

        val wasLanActive = XrayProfilePersistence.loadLanSharing(context)
        val wasAnyProto = XrayProfilePersistence.loadLanSharingSocks(context) ||
            XrayProfilePersistence.loadLanSharingHttp(context)
        ensureLanSharingPrefsEnabled()
        XrayProfilePersistence.setHotspotActiveSession(clientName)

        if (!VpnManagerService.isRunningFlow.value) {
            val vpnReady = onTryEnsureVpnRunning?.invoke() == true
            if (!vpnReady) {
                XrayProfilePersistence.setHotspotActiveSession(null)
                PairingHttpProtocol.sendError(
                    out,
                    503,
                    "Service Unavailable",
                    "На телефоне не включён VPN Sentinel. Откройте Sentinel Mobile, включите VPN и повторите подключение."
                )
                return
            }
        }

        val coreServingLan = VpnManagerService.activeLanSharingCompiledFlow.value &&
            (!XrayProcessManager.isInstalled(context) || XrayProcessManager.isMainProcessRunning())
        if (!wasLanActive || !wasAnyProto || !coreServingLan) {
            val reloaded = performSyncReloadOrFallback()
            if (!reloaded || !VpnManagerService.isRunningFlow.value) {
                XrayProfilePersistence.setHotspotActiveSession(null)
                PairingHttpProtocol.sendError(
                    out,
                    503,
                    "Service Unavailable",
                    "Не удалось активировать LAN-прокси на телефоне. Проверьте VPN-соединение в Sentinel Mobile."
                )
                return
            }
        }

        val lanCfg = resolveEffectiveLanProxyConfig(socksPort, httpPort, username, token)
        val responseData = buildJsonObject {
            putProxyConfigFields(lanCfg)
            put("status", "ok")
            put("active", true)
        }
        val encResponse = SentinelCrypto.encrypt(responseData.toString(), masterKey)
        val respJson = buildJsonObject {
            put("success", true)
            put("encryptedPayload", encResponse)
        }
        HotspotNotificationHelper.showHotspotProxyingNotification(
            context,
            clientName,
            lanCfg.primaryPort,
            lanCfg.proxyType
        )
        PairingHttpProtocol.sendJsonResponse(out, 200, "OK", respJson.toString().toByteArray(Charsets.UTF_8))
    }

    private fun handleSessionStop(request: ParsedPairingHttpRequest, out: OutputStream) {
        val tokenToVerify = request.bearerToken ?: PairingHttpProtocol.extractTokenFromRawBody(request.requestBody)
        if (tokenToVerify == null) {
            PairingHttpProtocol.sendError(out, 401, "Unauthorized", "Отсутствует токен авторизации устройства")
            return
        }
        val masterKey = XrayProfilePersistence.getPairedDeviceKey(context, tokenToVerify)
        if (masterKey == null) {
            PairingHttpProtocol.sendError(out, 401, "Unauthorized", "Неизвестное устройство")
            return
        }

        val encryptedBody = PairingHttpProtocol.extractEncryptedPayload(request.requestBody)
        if (encryptedBody.isEmpty()) {
            PairingHttpProtocol.sendError(out, 401, "Unauthorized", "Требуется зашифрованный payload остановки сессии")
            return
        }

        val decJson = try {
            (Json.parseToJsonElement(SentinelCrypto.decrypt(encryptedBody, masterKey)) as? JsonObject)
                ?: throw IllegalArgumentException("Expected JSON object")
        } catch (e: Exception) {
            Log.w(TAG, "Rejecting /hotspot/session/stop due to decryption failure", e)
            PairingHttpProtocol.sendError(out, 401, "Unauthorized", "Ошибка расшифровки параметров остановки")
            return
        }

        val freshnessError = validateFreshness(
            timestampSec = decJson.optLong("timestamp"),
            nonce = decJson.optStr("nonce")
        )
        if (freshnessError != null) {
            PairingHttpProtocol.sendError(out, 400, "Bad Request", freshnessError)
            return
        }

        XrayProfilePersistence.setHotspotActiveSession(null)
        XrayProfilePersistence.saveLanSharing(context, false)
        VpnServiceController.reloadConfigIfRunning(context)
        HotspotNotificationHelper.dismissHotspotProxyingNotification(context)

        val responseData = buildJsonObject {
            put("status", "stopped")
            put("active", false)
        }
        val respJson = buildJsonObject {
            put("success", true)
            put("encryptedPayload", SentinelCrypto.encrypt(responseData.toString(), masterKey))
        }
        PairingHttpProtocol.sendJsonResponse(out, 200, "OK", respJson.toString().toByteArray(Charsets.UTF_8))
    }

    private fun handlePairConfig(
        bearerToken: String?,
        out: OutputStream,
        socksPort: Int,
        httpPort: Int,
        username: String?,
        token: String?
    ) {
        if (bearerToken == null) {
            PairingHttpProtocol.sendError(out, 401, "Unauthorized", "Требуется Bearer токен авторизации")
            return
        }
        val masterKey = XrayProfilePersistence.getPairedDeviceKey(context, bearerToken)
        if (masterKey == null) {
            PairingHttpProtocol.sendError(out, 401, "Unauthorized", "Недействительный токен устройства")
            return
        }

        val lanCfg = resolveEffectiveLanProxyConfig(socksPort, httpPort, username, token)
        val confidentialPayload = buildJsonObject {
            putProxyConfigFields(lanCfg)
            put("status", "ok")
            put("success", true)
        }
        val respJson = buildJsonObject {
            put("success", true)
            put("encryptedPayload", SentinelCrypto.encrypt(confidentialPayload.toString(), masterKey))
        }
        HotspotNotificationHelper.showSyncNotification(context, "Sentinel Desktop")
        PairingHttpProtocol.sendJsonResponse(out, 200, "OK", respJson.toString().toByteArray(Charsets.UTF_8))
    }

    private fun JsonObjectBuilder.putProxyConfigFields(cfg: EffectiveLanProxyConfig) {
        put("proxyType", cfg.proxyType)
        put("port", cfg.primaryPort)
        put("socksPort", cfg.socksPort)
        put("httpPort", cfg.httpPort)
        put("authRequired", cfg.authRequired)
        if (cfg.authRequired && !cfg.username.isNullOrEmpty()) put("username", cfg.username)
        if (cfg.authRequired && !cfg.password.isNullOrEmpty()) put("password", cfg.password)
    }

    private fun resolveEffectiveLanProxyConfig(
        fallbackSocksPort: Int,
        fallbackHttpPort: Int,
        fallbackUsername: String?,
        fallbackPassword: String?
    ): EffectiveLanProxyConfig {
        val isSocksEnabled = XrayProfilePersistence.loadLanSharingSocks(context)
        val isHttpEnabled = XrayProfilePersistence.loadLanSharingHttp(context)
        val proxyType = if (isSocksEnabled) "SOCKS5" else if (isHttpEnabled) "HTTP" else "SOCKS5"
        val effectiveSocksPort = VpnManagerService.activeLanSocksPort.value.takeIf { it > 0 }
            ?: fallbackSocksPort.takeIf { it > 0 }
            ?: XrayProfilePersistence.loadLanSharingSocksPort(context)
        val effectiveHttpPort = VpnManagerService.activeLanHttpPort.value.takeIf { it > 0 }
            ?: fallbackHttpPort.takeIf { it > 0 }
            ?: XrayProfilePersistence.loadLanSharingHttpPort(context)
        val primaryPort = if (proxyType == "SOCKS5") effectiveSocksPort else effectiveHttpPort
        val isAuth = XrayProfilePersistence.loadLanSharingAuth(context)
        val liveCreds = VpnManagerService.activeLanCredentials.value
        val effectiveUser = if (isAuth) {
            liveCreds?.username?.takeIf { it.isNotEmpty() }
                ?: fallbackUsername?.takeIf { it.isNotEmpty() }
                ?: if (!XrayProfilePersistence.loadLanSharingRandomize(context)) {
                    XrayProfilePersistence.loadLanSharingUsername(context)
                } else null
        } else null
        val effectivePass = if (isAuth) {
            liveCreds?.token?.takeIf { it.isNotEmpty() }
                ?: fallbackPassword?.takeIf { it.isNotEmpty() }
                ?: if (!XrayProfilePersistence.loadLanSharingRandomize(context)) {
                    XrayProfilePersistence.loadLanSharingPassword(context)
                } else null
        } else null

        return EffectiveLanProxyConfig(
            proxyType = proxyType,
            primaryPort = primaryPort,
            socksPort = effectiveSocksPort,
            httpPort = effectiveHttpPort,
            authRequired = isAuth,
            username = effectiveUser,
            password = effectivePass
        )
    }

    private fun ensureLanSharingPrefsEnabled() {
        XrayProfilePersistence.saveLanSharing(context, true)
        if (!XrayProfilePersistence.loadLanSharingSocks(context) &&
            !XrayProfilePersistence.loadLanSharingHttp(context)
        ) {
            XrayProfilePersistence.saveLanSharingSocks(context, true)
        }
    }

    private fun performSyncReloadOrFallback(): Boolean {
        val syncHandler = onReloadSync
        if (syncHandler != null) {
            return syncHandler.invoke()
        }
        VpnServiceController.reloadConfigIfRunning(context)
        return true
    }

    private fun JsonObject.optStr(key: String, default: String = ""): String =
        (this[key] as? JsonPrimitive)?.content ?: default

    private fun JsonObject.optLong(key: String): Long =
        (this[key] as? JsonPrimitive)?.longOrNull ?: 0L
}
