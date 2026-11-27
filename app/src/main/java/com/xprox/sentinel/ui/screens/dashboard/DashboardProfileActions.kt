package com.xprox.sentinel.ui.screens.dashboard

import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.config.XrayProfilePersistence
import com.xprox.sentinel.config.parser.ProxyLinkParser
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.service.VpnManagerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.Locale
import java.util.UUID

internal fun startVpnService(context: Context) {
    val intent = Intent(context, VpnManagerService::class.java)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
    } else {
        context.startService(intent)
    }
}

internal fun stopVpnService(context: Context) {
    val intent = Intent(context, VpnManagerService::class.java).apply {
        action = VpnManagerService.ACTION_DISCONNECT
    }
    context.startService(intent)
}

internal fun reloadVpnConfigIfRunning(context: Context, isRunning: Boolean, profileId: String? = null) {
    if (!isRunning) return
    val reloadIntent = Intent(context, VpnManagerService::class.java).apply {
        action = VpnManagerService.ACTION_RELOAD_CONFIG
        if (profileId != null) putExtra("EXTRA_PROFILE_ID", profileId)
    }
    context.startService(reloadIntent)
}

internal fun emptyDefaultProfile(): XrayConfigManager.ServerProfile =
    XrayConfigManager.ServerProfile(
        name = "My Connection",
        address = "",
        port = 443,
        uuid = "",
        type = "VLESS",
        security = "none",
        path = ""
    )

internal fun resolveActiveOrFallbackProfile(
    context: Context,
    profiles: List<XrayConfigManager.ServerProfile>
): XrayConfigManager.ServerProfile {
    val activeId = XrayProfilePersistence.getSelectedProfileId(context)
    val match = profiles.firstOrNull { it.id == activeId }
    if (match != null) return match
    if (profiles.isNotEmpty()) {
        val fallback = profiles.first()
        XrayProfilePersistence.setSelectedProfileId(context, fallback.id)
        return fallback
    }
    XrayProfilePersistence.setSelectedProfileId(context, null)
    return emptyDefaultProfile()
}

internal fun saveEditedProfileAndSync(
    context: Context,
    profiles: List<XrayConfigManager.ServerProfile>,
    activeProfile: XrayConfigManager.ServerProfile,
    editingProfile: XrayConfigManager.ServerProfile?,
    savedProfile: XrayConfigManager.ServerProfile
): Pair<List<XrayConfigManager.ServerProfile>, XrayConfigManager.ServerProfile> {
    val updatedList = profiles.toMutableList()
    val existingIndex = updatedList.indexOfFirst { it.id == savedProfile.id }
    if (existingIndex != -1) {
        updatedList[existingIndex] = savedProfile
    } else {
        updatedList.add(savedProfile)
    }
    XrayProfilePersistence.saveProfiles(context, updatedList)

    if (!XrayProfilePersistence.isInitialProxySyncDone(context)) {
        val hasRealProxy = updatedList.any { it.type.uppercase() != "DIRECT" && it.address.isNotEmpty() }
        if (hasRealProxy) {
            XrayProfilePersistence.saveInitialProxySyncDone(context, true)
            XrayProfilePersistence.saveLanSharingSocks(context, true)
            XrayProfilePersistence.saveLanSharingHttp(context, true)
        }
    }

    val nextActive = if (editingProfile?.id == activeProfile.id || (editingProfile == null && updatedList.size == 1)) {
        XrayProfilePersistence.setSelectedProfileId(context, savedProfile.id)
        savedProfile
    } else {
        activeProfile
    }
    return updatedList to nextActive
}

internal fun applyImportedProfiles(
    context: Context,
    currentProfiles: List<XrayConfigManager.ServerProfile>,
    rawLines: List<String>
): Pair<List<XrayConfigManager.ServerProfile>, XrayConfigManager.ServerProfile>? {
    val imported = rawLines.mapNotNull { ProxyLinkParser.parse(it) }
    if (imported.isEmpty()) {
        Toast.makeText(context, LanguageManager.getString("invalid_link"), Toast.LENGTH_LONG).show()
        return null
    }
    val updatedList = currentProfiles + imported
    XrayProfilePersistence.saveProfiles(context, updatedList)

    if (!XrayProfilePersistence.isInitialProxySyncDone(context)) {
        val hasRealProxy = updatedList.any { it.type.uppercase() != "DIRECT" && it.address.isNotEmpty() }
        if (hasRealProxy) {
            XrayProfilePersistence.saveInitialProxySyncDone(context, true)
            XrayProfilePersistence.saveLanSharingSocks(context, true)
            XrayProfilePersistence.saveLanSharingHttp(context, true)
        }
    }

    val lastImported = imported.last()
    XrayProfilePersistence.setSelectedProfileId(context, lastImported.id)
    val addedMsg = if (LanguageManager.currentLanguage.value.code == "ru") {
        "Добавлено соединений: ${imported.size}"
    } else {
        "Added ${imported.size} profile(s)"
    }
    Toast.makeText(context, addedMsg, Toast.LENGTH_SHORT).show()
    return updatedList to lastImported
}

internal fun createAndSelectDirectProfile(
    context: Context,
    currentProfiles: List<XrayConfigManager.ServerProfile>,
    defaultName: String
): Pair<List<XrayConfigManager.ServerProfile>, XrayConfigManager.ServerProfile> {
    val directProfile = XrayConfigManager.ServerProfile(
        id = UUID.randomUUID().toString(),
        name = defaultName,
        address = "",
        port = 0,
        type = "DIRECT",
        uuid = "",
        security = "none"
    )
    val updatedList = currentProfiles + directProfile
    XrayProfilePersistence.saveProfiles(context, updatedList)
    XrayProfilePersistence.setSelectedProfileId(context, directProfile.id)
    val isRu = LanguageManager.currentLanguage.value.code == "ru"
    Toast.makeText(
        context,
        if (isRu) "Создан профиль анализа трафика" else "Created direct traffic analysis profile",
        Toast.LENGTH_SHORT
    ).show()
    return updatedList to directProfile
}

internal fun measureProfileTcpPingAsync(
    profile: XrayConfigManager.ServerProfile,
    coroutineScope: CoroutineScope,
    onStart: () -> Unit,
    onComplete: (Int?) -> Unit
) {
    if (profile.address.isEmpty()) return
    onStart()
    coroutineScope.launch {
        val measuredPing = withContext(Dispatchers.IO) {
            val ipToPing = try {
                InetAddress.getByName(profile.address).hostAddress
            } catch (_: Exception) {
                profile.address
            }
            try {
                val startTime = System.currentTimeMillis()
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(ipToPing, profile.port), 2000)
                }
                (System.currentTimeMillis() - startTime).toInt()
            } catch (_: Exception) {
                -1
            }
        }
        onComplete(if (measuredPing >= 0) measuredPing else null)
    }
}

internal fun formatDashboardBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (Math.log10(bytes.toDouble()) / Math.log10(1024.0)).toInt()
    val value = bytes / Math.pow(1024.0, digitGroups.toDouble())
    return String.format(Locale.US, "%.1f %s", value, units[digitGroups])
}
