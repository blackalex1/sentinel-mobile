package com.xprox.sentinel.config.persistence

import android.content.Context

internal object SentinelRoutingAndSecurityPrefs {
    private const val KEY_ALLOWED_APPS = "xprox_allowed_apps_list"
    private const val KEY_BYPASS_MODE = "xprox_bypass_mode_flag"
    private const val KEY_GEOIP_RULES = "xprox_geoip_rules_list"
    private const val KEY_GEOSITE_RULES = "xprox_geosite_rules_list"
    private const val KEY_DNS_SERVERS = "xprox_dns_servers_list"
    private const val KEY_BLOCKED_THREAT_APPS = "xprox_blocked_threat_apps"
    private const val KEY_FLAGGED_SYSTEM_APPS = "xprox_flagged_system_apps"
    private const val KEY_SHOW_SPEED_IN_NOTIFICATION = "xprox_show_speed_in_notification"
    private const val KEY_ANALYTICS_CONFIRMED = "xprox_analytics_confirmed"
    private const val KEY_KILL_SWITCH = "xprox_kill_switch_enabled"

    private const val KEY_BYPASS_RU_SITES = "xprox_bypass_ru_sites"
    private const val KEY_BYPASS_TORRENTS = "xprox_bypass_torrents"
    private const val KEY_BLOCK_QUIC = "xprox_block_quic"
    private const val KEY_BYPASS_LAN = "xprox_bypass_lan"
    private const val KEY_CUSTOM_DIRECT_RULES = "xprox_custom_direct_rules"
    private const val KEY_CUSTOM_PROXY_RULES = "xprox_custom_proxy_rules"
    private const val KEY_CUSTOM_BLOCK_RULES = "xprox_custom_block_rules"

    private const val KEY_SNIFFING_ENABLED = "sniffing_enabled"
    private const val KEY_SNIFF_HTTP = "sniff_http"
    private const val KEY_SNIFF_TLS = "sniff_tls"
    private const val KEY_SNIFF_QUIC = "sniff_quic"
    private const val KEY_SNIFF_ROUTE_ONLY = "sniff_route_only"

    private fun saveBooleanAndNotify(context: Context, key: String, value: Boolean) {
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putBoolean(key, value).apply()
        SentinelPrefsStore.notifyUpdate()
    }

    private fun saveStringListAndNotify(context: Context, key: String, rules: List<String>) {
        SentinelPrefsStore.saveStringList(context, key, rules)
        SentinelPrefsStore.notifyUpdate()
    }

    fun saveAllowedApps(context: Context, apps: List<String>) =
        SentinelPrefsStore.saveStringList(context, KEY_ALLOWED_APPS, apps)

    fun loadAllowedApps(context: Context): List<String> =
        SentinelPrefsStore.loadStringList(context, KEY_ALLOWED_APPS, emptyList())

    fun saveBypassMode(context: Context, bypass: Boolean) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putBoolean(KEY_BYPASS_MODE, bypass).apply()

    fun loadBypassMode(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_BYPASS_MODE, true)

    fun saveGeoIpRules(context: Context, rules: List<String>) =
        SentinelPrefsStore.saveStringList(context, KEY_GEOIP_RULES, rules)

    fun loadGeoIpRules(context: Context): List<String> =
        SentinelPrefsStore.loadStringList(context, KEY_GEOIP_RULES, listOf("geoip:private", "geoip:ru"))

    fun saveGeoSiteRules(context: Context, rules: List<String>) =
        SentinelPrefsStore.saveStringList(context, KEY_GEOSITE_RULES, rules)

    fun loadGeoSiteRules(context: Context): List<String> =
        SentinelPrefsStore.loadStringList(context, KEY_GEOSITE_RULES, listOf("geosite:google", "geosite:category-ads-all"))

    fun saveDnsServers(context: Context, servers: List<String>) =
        SentinelPrefsStore.saveStringList(context, KEY_DNS_SERVERS, servers)

    fun loadDnsServers(context: Context): List<String> =
        SentinelPrefsStore.loadStringList(context, KEY_DNS_SERVERS, listOf("https://1.1.1.1/dns-query", "8.8.8.8", "1.1.1.1"))

    fun saveBlockedApps(context: Context, apps: Set<String>) =
        SentinelPrefsStore.saveStringList(context, KEY_BLOCKED_THREAT_APPS, apps.toList())

    fun loadBlockedApps(context: Context): Set<String> =
        SentinelPrefsStore.loadStringList(context, KEY_BLOCKED_THREAT_APPS, emptyList()).toSet()

    fun saveFlaggedSystemApps(context: Context, apps: Set<String>) =
        SentinelPrefsStore.saveStringList(context, KEY_FLAGGED_SYSTEM_APPS, apps.toList())

    fun loadFlaggedSystemApps(context: Context): Set<String> =
        SentinelPrefsStore.loadStringList(context, KEY_FLAGGED_SYSTEM_APPS, emptyList()).toSet()

    fun saveShowSpeedInNotification(context: Context, enabled: Boolean) =
        SentinelPrefsStore.getEncryptedPrefs(context).edit().putBoolean(KEY_SHOW_SPEED_IN_NOTIFICATION, enabled).apply()

    fun loadShowSpeedInNotification(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_SHOW_SPEED_IN_NOTIFICATION, true)

    fun saveAnalyticsConfirmed(context: Context, confirmed: Boolean) =
        saveBooleanAndNotify(context, KEY_ANALYTICS_CONFIRMED, confirmed)

    fun loadAnalyticsConfirmed(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_ANALYTICS_CONFIRMED, false)

    fun saveKillSwitch(context: Context, enabled: Boolean) =
        saveBooleanAndNotify(context, KEY_KILL_SWITCH, enabled)

    fun loadKillSwitch(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_KILL_SWITCH, false)

    fun saveBypassRuSites(context: Context, enabled: Boolean) =
        saveBooleanAndNotify(context, KEY_BYPASS_RU_SITES, enabled)

    fun loadBypassRuSites(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_BYPASS_RU_SITES, true)

    fun saveBypassTorrents(context: Context, enabled: Boolean) =
        saveBooleanAndNotify(context, KEY_BYPASS_TORRENTS, enabled)

    fun loadBypassTorrents(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_BYPASS_TORRENTS, true)

    fun saveBlockQuic(context: Context, enabled: Boolean) =
        saveBooleanAndNotify(context, KEY_BLOCK_QUIC, enabled)

    fun loadBlockQuic(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_BLOCK_QUIC, true)

    fun saveBypassLan(context: Context, enabled: Boolean) =
        saveBooleanAndNotify(context, KEY_BYPASS_LAN, enabled)

    fun loadBypassLan(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_BYPASS_LAN, true)

    fun saveCustomDirectRules(context: Context, rules: List<String>) =
        saveStringListAndNotify(context, KEY_CUSTOM_DIRECT_RULES, rules)

    fun loadCustomDirectRules(context: Context): List<String> =
        SentinelPrefsStore.loadStringList(context, KEY_CUSTOM_DIRECT_RULES, emptyList())

    fun saveCustomProxyRules(context: Context, rules: List<String>) =
        saveStringListAndNotify(context, KEY_CUSTOM_PROXY_RULES, rules)

    fun loadCustomProxyRules(context: Context): List<String> =
        SentinelPrefsStore.loadStringList(context, KEY_CUSTOM_PROXY_RULES, emptyList())

    fun saveCustomBlockRules(context: Context, rules: List<String>) =
        saveStringListAndNotify(context, KEY_CUSTOM_BLOCK_RULES, rules)

    fun loadCustomBlockRules(context: Context): List<String> =
        SentinelPrefsStore.loadStringList(context, KEY_CUSTOM_BLOCK_RULES, emptyList())

    fun saveSniffingEnabled(context: Context, enabled: Boolean) =
        saveBooleanAndNotify(context, KEY_SNIFFING_ENABLED, enabled)

    fun loadSniffingEnabled(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_SNIFFING_ENABLED, true)

    fun saveSniffHttp(context: Context, enabled: Boolean) =
        saveBooleanAndNotify(context, KEY_SNIFF_HTTP, enabled)

    fun loadSniffHttp(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_SNIFF_HTTP, true)

    fun saveSniffTls(context: Context, enabled: Boolean) =
        saveBooleanAndNotify(context, KEY_SNIFF_TLS, enabled)

    fun loadSniffTls(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_SNIFF_TLS, true)

    fun saveSniffQuic(context: Context, enabled: Boolean) =
        saveBooleanAndNotify(context, KEY_SNIFF_QUIC, enabled)

    fun loadSniffQuic(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_SNIFF_QUIC, true)

    fun saveSniffRouteOnly(context: Context, enabled: Boolean) =
        saveBooleanAndNotify(context, KEY_SNIFF_ROUTE_ONLY, enabled)

    fun loadSniffRouteOnly(context: Context): Boolean =
        SentinelPrefsStore.getEncryptedPrefs(context).getBoolean(KEY_SNIFF_ROUTE_ONLY, false)
}
