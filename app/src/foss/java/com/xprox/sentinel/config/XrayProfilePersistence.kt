package com.xprox.sentinel.config

import android.content.Context
import android.util.Log
import com.xprox.sentinel.config.persistence.SentinelLanAndProxyPrefs
import com.xprox.sentinel.config.persistence.SentinelPrefsStore
import com.xprox.sentinel.config.persistence.SentinelRoutingAndSecurityPrefs
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object XrayProfilePersistence {
    private const val TAG = "XrayProfilePersistence"
    private const val KEY_PROFILES = "xray_profiles_list"
    private const val KEY_SELECTED_PROFILE_ID = "xray_selected_profile_id"

    val updatesFlow: SharedFlow<Unit> = SentinelPrefsStore.updatesFlow
    val activeHotspotSessionClient: StateFlow<String?> = SentinelPrefsStore.activeHotspotSessionClient

    fun setHotspotActiveSession(clientName: String?) = SentinelPrefsStore.setHotspotActiveSession(clientName)
    fun resetCacheForTesting() = SentinelPrefsStore.resetCacheForTesting()

    fun saveProfiles(context: Context, profiles: List<XrayConfigManager.ServerProfile>) {
        val prefs = SentinelPrefsStore.getEncryptedPrefs(context)
        val jsonArray = JSONArray()
        for (profile in profiles) {
            val json = JSONObject().apply {
                put("id", profile.id)
                put("name", profile.name)
                put("address", profile.address)
                put("port", profile.port)
                put("type", profile.type)
                put("uuid", profile.uuid)
                put("username", profile.username)
                put("password", profile.password)
                put("path", profile.path)
                put("security", profile.security)
                put("sni", profile.sni)
                put("pbk", profile.pbk)
                put("sid", profile.sid)
                put("fp", profile.fp)
                put("network", profile.network)
                put("flow", profile.flow)
                put("encryption", profile.encryption)
                put("spx", profile.spx)
                put("host", profile.host)
                put("allowInsecure", profile.allowInsecure)
                put("alpn", profile.alpn)
                put("headerType", profile.headerType)
                put("xhttpMode", profile.xhttpMode)
                put("multiMode", profile.multiMode)
                put("pinnedPeerCertSha256", profile.pinnedPeerCertSha256)
                put("serviceName", profile.serviceName)
                put("obfsType", profile.obfsType)
                put("obfsPassword", profile.obfsPassword)
                put("portHopping", profile.portHopping)
                put("bandwidthUp", profile.bandwidthUp)
                put("bandwidthDown", profile.bandwidthDown)
                put("udpRelayMode", profile.udpRelayMode)
                put("fullJsonConfig", profile.fullJsonConfig)
            }
            jsonArray.put(json)
        }
        prefs.edit().putString(KEY_PROFILES, jsonArray.toString()).apply()
        SentinelPrefsStore.notifyUpdate()
    }

    fun loadProfiles(context: Context): List<XrayConfigManager.ServerProfile> {
        val prefs = SentinelPrefsStore.getEncryptedPrefs(context)
        val jsonStr = prefs.getString(KEY_PROFILES, null)
        if (jsonStr.isNullOrEmpty()) {
            val defaultDirect = XrayConfigManager.ServerProfile(
                id = UUID.randomUUID().toString(),
                name = "Анализ трафика",
                address = "",
                port = 0,
                type = "DIRECT",
                uuid = "",
                security = "none",
                path = ""
            )
            val defaultList = listOf(defaultDirect)
            saveProfiles(context, defaultList)
            return defaultList
        }
        val profiles = mutableListOf<XrayConfigManager.ServerProfile>()
        try {
            val jsonArray = JSONArray(jsonStr)
            for (i in 0 until jsonArray.length()) {
                val json = jsonArray.getJSONObject(i)
                val readId = json.optString("id", "")
                profiles.add(
                    XrayConfigManager.ServerProfile(
                        id = readId.ifEmpty { UUID.randomUUID().toString() },
                        name = json.optString("name", "Imported Server"),
                        address = json.optString("address", ""),
                        port = json.optInt("port", 443),
                        type = json.optString("type", "VLESS"),
                        uuid = json.optString("uuid", ""),
                        username = json.optString("username", ""),
                        password = json.optString("password", ""),
                        path = json.optString("path", ""),
                        security = json.optString("security", "none"),
                        sni = json.optString("sni", ""),
                        pbk = json.optString("pbk", ""),
                        sid = json.optString("sid", ""),
                        fp = json.optString("fp", "chrome"),
                        network = json.optString("network", "tcp"),
                        flow = json.optString("flow", ""),
                        encryption = json.optString("encryption", "none"),
                        spx = json.optString("spx", ""),
                        host = json.optString("host", ""),
                        allowInsecure = json.optBoolean("allowInsecure", false),
                        alpn = json.optString("alpn", ""),
                        headerType = json.optString("headerType", ""),
                        xhttpMode = json.optString("xhttpMode", ""),
                        multiMode = json.optBoolean("multiMode", false),
                        pinnedPeerCertSha256 = json.optString("pinnedPeerCertSha256", ""),
                        serviceName = json.optString("serviceName", ""),
                        obfsType = json.optString("obfsType", ""),
                        obfsPassword = json.optString("obfsPassword", ""),
                        portHopping = json.optString("portHopping", ""),
                        bandwidthUp = json.optString("bandwidthUp", ""),
                        bandwidthDown = json.optString("bandwidthDown", ""),
                        udpRelayMode = json.optString("udpRelayMode", ""),
                        groupId = null,
                        fullJsonConfig = json.optString("fullJsonConfig", "")
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load profiles", e)
        }
        return profiles
    }

    fun getSelectedProfileId(context: Context): String? =
        SentinelPrefsStore.getEncryptedPrefs(context).getString(KEY_SELECTED_PROFILE_ID, null)

    fun setSelectedProfileId(context: Context, id: String?) {
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putString(KEY_SELECTED_PROFILE_ID, id).commit()
        SentinelPrefsStore.notifyUpdate()
    }

    fun resolveActiveProfile(context: Context, forceProfileId: String? = null): XrayConfigManager.ServerProfile? {
        val activeId = forceProfileId ?: getSelectedProfileId(context)
        return resolveActiveProfileFromList(loadProfiles(context), activeId)
    }

    fun resolveActiveProfileFromList(
        profiles: List<XrayConfigManager.ServerProfile>,
        activeId: String?
    ): XrayConfigManager.ServerProfile? = SentinelPrefsStore.resolveActiveProfileFromList(profiles, activeId)

    fun saveAllowedApps(context: Context, apps: List<String>) = SentinelRoutingAndSecurityPrefs.saveAllowedApps(context, apps)
    fun loadAllowedApps(context: Context): List<String> = SentinelRoutingAndSecurityPrefs.loadAllowedApps(context)
    fun saveBypassMode(context: Context, bypass: Boolean) = SentinelRoutingAndSecurityPrefs.saveBypassMode(context, bypass)
    fun loadBypassMode(context: Context): Boolean = SentinelRoutingAndSecurityPrefs.loadBypassMode(context)
    fun saveGeoIpRules(context: Context, rules: List<String>) = SentinelRoutingAndSecurityPrefs.saveGeoIpRules(context, rules)
    fun loadGeoIpRules(context: Context): List<String> = SentinelRoutingAndSecurityPrefs.loadGeoIpRules(context)
    fun saveGeoSiteRules(context: Context, rules: List<String>) = SentinelRoutingAndSecurityPrefs.saveGeoSiteRules(context, rules)
    fun loadGeoSiteRules(context: Context): List<String> = SentinelRoutingAndSecurityPrefs.loadGeoSiteRules(context)

    fun saveLanSharing(context: Context, enabled: Boolean) = SentinelLanAndProxyPrefs.saveLanSharing(context, enabled)
    fun loadLanSharing(context: Context): Boolean = SentinelLanAndProxyPrefs.loadLanSharing(context)
    fun saveLanSharingAuth(context: Context, enabled: Boolean) = SentinelLanAndProxyPrefs.saveLanSharingAuth(context, enabled)
    fun loadLanSharingAuth(context: Context): Boolean = SentinelLanAndProxyPrefs.loadLanSharingAuth(context)
    fun saveLanSharingHttp(context: Context, enabled: Boolean) = SentinelLanAndProxyPrefs.saveLanSharingHttp(context, enabled)
    fun loadLanSharingHttp(context: Context): Boolean = SentinelLanAndProxyPrefs.loadLanSharingHttp(context)
    fun saveLanSharingSocks(context: Context, enabled: Boolean) = SentinelLanAndProxyPrefs.saveLanSharingSocks(context, enabled)
    fun loadLanSharingSocks(context: Context): Boolean = SentinelLanAndProxyPrefs.loadLanSharingSocks(context)
    fun saveLanSharingRandomize(context: Context, enabled: Boolean) = SentinelLanAndProxyPrefs.saveLanSharingRandomize(context, enabled)
    fun loadLanSharingRandomize(context: Context): Boolean = SentinelLanAndProxyPrefs.loadLanSharingRandomize(context)
    fun saveLanSharingUsername(context: Context, value: String) = SentinelLanAndProxyPrefs.saveLanSharingUsername(context, value)
    fun loadLanSharingUsername(context: Context): String = SentinelLanAndProxyPrefs.loadLanSharingUsername(context)
    fun saveLanSharingPassword(context: Context, value: String) = SentinelLanAndProxyPrefs.saveLanSharingPassword(context, value)
    fun loadLanSharingPassword(context: Context): String = SentinelLanAndProxyPrefs.loadLanSharingPassword(context)
    fun saveLanSharingHttpPort(context: Context, value: Int) = SentinelLanAndProxyPrefs.saveLanSharingHttpPort(context, value)
    fun loadLanSharingHttpPort(context: Context): Int = SentinelLanAndProxyPrefs.loadLanSharingHttpPort(context)
    fun saveLanSharingSocksPort(context: Context, value: Int) = SentinelLanAndProxyPrefs.saveLanSharingSocksPort(context, value)
    fun loadLanSharingSocksPort(context: Context): Int = SentinelLanAndProxyPrefs.loadLanSharingSocksPort(context)

    fun saveLocalProxyRandomize(context: Context, enabled: Boolean) = SentinelLanAndProxyPrefs.saveLocalProxyRandomize(context, enabled)
    fun loadLocalProxyRandomize(context: Context): Boolean = SentinelLanAndProxyPrefs.loadLocalProxyRandomize(context)
    fun saveLocalProxyUsername(context: Context, value: String) = SentinelLanAndProxyPrefs.saveLocalProxyUsername(context, value)
    fun loadLocalProxyUsername(context: Context): String = SentinelLanAndProxyPrefs.loadLocalProxyUsername(context)
    fun saveLocalProxyPassword(context: Context, value: String) = SentinelLanAndProxyPrefs.saveLocalProxyPassword(context, value)
    fun loadLocalProxyPassword(context: Context): String = SentinelLanAndProxyPrefs.loadLocalProxyPassword(context)
    fun saveLocalProxyPort(context: Context, value: Int) = SentinelLanAndProxyPrefs.saveLocalProxyPort(context, value)
    fun loadLocalProxyPort(context: Context): Int = SentinelLanAndProxyPrefs.loadLocalProxyPort(context)

    fun saveDnsServers(context: Context, servers: List<String>) = SentinelRoutingAndSecurityPrefs.saveDnsServers(context, servers)
    fun loadDnsServers(context: Context): List<String> = SentinelRoutingAndSecurityPrefs.loadDnsServers(context)
    fun saveBlockedApps(context: Context, apps: Set<String>) = SentinelRoutingAndSecurityPrefs.saveBlockedApps(context, apps)
    fun loadBlockedApps(context: Context): Set<String> = SentinelRoutingAndSecurityPrefs.loadBlockedApps(context)
    fun saveFlaggedSystemApps(context: Context, apps: Set<String>) = SentinelRoutingAndSecurityPrefs.saveFlaggedSystemApps(context, apps)
    fun loadFlaggedSystemApps(context: Context): Set<String> = SentinelRoutingAndSecurityPrefs.loadFlaggedSystemApps(context)
    fun saveShowSpeedInNotification(context: Context, enabled: Boolean) = SentinelRoutingAndSecurityPrefs.saveShowSpeedInNotification(context, enabled)
    fun loadShowSpeedInNotification(context: Context): Boolean = SentinelRoutingAndSecurityPrefs.loadShowSpeedInNotification(context)
    fun saveAnalyticsConfirmed(context: Context, confirmed: Boolean) = SentinelRoutingAndSecurityPrefs.saveAnalyticsConfirmed(context, confirmed)
    fun loadAnalyticsConfirmed(context: Context): Boolean = SentinelRoutingAndSecurityPrefs.loadAnalyticsConfirmed(context)
    fun saveKillSwitch(context: Context, enabled: Boolean) = SentinelRoutingAndSecurityPrefs.saveKillSwitch(context, enabled)
    fun loadKillSwitch(context: Context): Boolean = SentinelRoutingAndSecurityPrefs.loadKillSwitch(context)

    fun saveBypassRuSites(context: Context, enabled: Boolean) = SentinelRoutingAndSecurityPrefs.saveBypassRuSites(context, enabled)
    fun loadBypassRuSites(context: Context): Boolean = SentinelRoutingAndSecurityPrefs.loadBypassRuSites(context)
    fun saveBypassTorrents(context: Context, enabled: Boolean) = SentinelRoutingAndSecurityPrefs.saveBypassTorrents(context, enabled)
    fun loadBypassTorrents(context: Context): Boolean = SentinelRoutingAndSecurityPrefs.loadBypassTorrents(context)
    fun saveBlockQuic(context: Context, enabled: Boolean) = SentinelRoutingAndSecurityPrefs.saveBlockQuic(context, enabled)
    fun loadBlockQuic(context: Context): Boolean = SentinelRoutingAndSecurityPrefs.loadBlockQuic(context)
    fun saveBypassLan(context: Context, enabled: Boolean) = SentinelRoutingAndSecurityPrefs.saveBypassLan(context, enabled)
    fun loadBypassLan(context: Context): Boolean = SentinelRoutingAndSecurityPrefs.loadBypassLan(context)
    fun saveCustomDirectRules(context: Context, rules: List<String>) = SentinelRoutingAndSecurityPrefs.saveCustomDirectRules(context, rules)
    fun loadCustomDirectRules(context: Context): List<String> = SentinelRoutingAndSecurityPrefs.loadCustomDirectRules(context)
    fun saveCustomProxyRules(context: Context, rules: List<String>) = SentinelRoutingAndSecurityPrefs.saveCustomProxyRules(context, rules)
    fun loadCustomProxyRules(context: Context): List<String> = SentinelRoutingAndSecurityPrefs.loadCustomProxyRules(context)
    fun saveCustomBlockRules(context: Context, rules: List<String>) = SentinelRoutingAndSecurityPrefs.saveCustomBlockRules(context, rules)
    fun loadCustomBlockRules(context: Context): List<String> = SentinelRoutingAndSecurityPrefs.loadCustomBlockRules(context)

    fun saveSniffingEnabled(context: Context, enabled: Boolean) = SentinelRoutingAndSecurityPrefs.saveSniffingEnabled(context, enabled)
    fun loadSniffingEnabled(context: Context): Boolean = SentinelRoutingAndSecurityPrefs.loadSniffingEnabled(context)
    fun saveSniffHttp(context: Context, enabled: Boolean) = SentinelRoutingAndSecurityPrefs.saveSniffHttp(context, enabled)
    fun loadSniffHttp(context: Context): Boolean = SentinelRoutingAndSecurityPrefs.loadSniffHttp(context)
    fun saveSniffTls(context: Context, enabled: Boolean) = SentinelRoutingAndSecurityPrefs.saveSniffTls(context, enabled)
    fun loadSniffTls(context: Context): Boolean = SentinelRoutingAndSecurityPrefs.loadSniffTls(context)
    fun saveSniffQuic(context: Context, enabled: Boolean) = SentinelRoutingAndSecurityPrefs.saveSniffQuic(context, enabled)
    fun loadSniffQuic(context: Context): Boolean = SentinelRoutingAndSecurityPrefs.loadSniffQuic(context)
    fun saveSniffRouteOnly(context: Context, enabled: Boolean) = SentinelRoutingAndSecurityPrefs.saveSniffRouteOnly(context, enabled)
    fun loadSniffRouteOnly(context: Context): Boolean = SentinelRoutingAndSecurityPrefs.loadSniffRouteOnly(context)

    fun saveInitialProxySyncDone(context: Context, done: Boolean) = SentinelLanAndProxyPrefs.saveInitialProxySyncDone(context, done)
    fun isInitialProxySyncDone(context: Context): Boolean = SentinelLanAndProxyPrefs.isInitialProxySyncDone(context)
    fun savePairedDevice(context: Context, token: String, masterKeyBase64: String, clientName: String) =
        SentinelLanAndProxyPrefs.savePairedDevice(context, token, masterKeyBase64, clientName)
    fun getPairedDeviceKey(context: Context, token: String): ByteArray? = SentinelLanAndProxyPrefs.getPairedDeviceKey(context, token)
    fun removePairedDevice(context: Context, token: String) = SentinelLanAndProxyPrefs.removePairedDevice(context, token)

    fun loadChainEnabled(context: Context): Boolean = SentinelLanAndProxyPrefs.loadChainEnabled(context)
    fun saveChainEnabled(context: Context, enabled: Boolean) = SentinelLanAndProxyPrefs.saveChainEnabled(context, enabled)
    fun loadChainProfileIds(context: Context): List<String> = SentinelLanAndProxyPrefs.loadChainProfileIds(context)
    fun saveChainProfileIds(context: Context, ids: List<String>) = SentinelLanAndProxyPrefs.saveChainProfileIds(context, ids)
    fun resolveChainProfiles(context: Context): List<XrayConfigManager.ServerProfile> =
        SentinelLanAndProxyPrefs.resolveChainProfiles(context, ::loadProfiles)
}
