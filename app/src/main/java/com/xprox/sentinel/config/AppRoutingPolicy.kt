package com.xprox.sentinel.config

import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import android.content.Context
import com.xprox.sentinel.service.threats.ThreatDetectionManager
import com.xprox.sentinel.service.vpn.VpnManagerService

/**
 * Coordinates per-app split-tunneling preferences between the UI (`sentinel_app_routing_actions`),
 * encrypted persistence (`XrayProfilePersistence`), and active VPN runtime state.
 *
 * Mode semantics (Android VpnService.Builder allows only one list direction):
 * - Bypass mode (`isBypassMode = true`): default action is PROXY; `allowedAppsList` holds DIRECT
 *   exceptions passed to `addDisallowedApplication`.
 * - Selection mode (`isBypassMode = false`): default action is DIRECT; `allowedAppsList` holds
 *   PROXY (and BLOCK) apps passed to `addAllowedApplication`.
 */
object AppRoutingPolicy {
    const val PREFS_NAME = "sentinel_app_routing_actions"
    const val ACTION_PROXY = "PROXY"
    const val ACTION_DIRECT = "DIRECT"
    const val ACTION_BLOCK = "BLOCK"

    private val VALID_ACTIONS = setOf(ACTION_PROXY, ACTION_DIRECT, ACTION_BLOCK)

    fun defaultAction(isBypassMode: Boolean): String =
        if (isBypassMode) ACTION_PROXY else ACTION_DIRECT

    fun normalizeAction(raw: String?, isBypassMode: Boolean): String {
        val upper = raw?.uppercase()
        return if (upper != null && upper in VALID_ACTIONS) upper else defaultAction(isBypassMode)
    }

    /**
     * Loads the current split-tunneling mode (`isBypassMode`) and resolved actions for every
     * package in [installedPackages].
     */
    fun loadState(
        context: Context,
        installedPackages: Collection<String>
    ): Pair<Boolean, Map<String, String>> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val isBypassMode = XrayProfilePersistence.loadBypassMode(context)
        val blockedBySecurity = XrayProfilePersistence.loadBlockedApps(context)
        val actions = installedPackages.associateWith { pkg ->
            val saved = prefs.getString(pkg, null)
            when {
                saved != null -> normalizeAction(saved, isBypassMode)
                pkg in blockedBySecurity -> ACTION_BLOCK
                else -> defaultAction(isBypassMode)
            }
        }
        return isBypassMode to actions
    }

    /**
     * Updates a single app's routing action while keeping the current default mode intact,
     * and synchronizes `XrayProfilePersistence` + `VpnManagerService` state.
     */
    fun setAppAction(
        context: Context,
        packageName: String,
        action: String,
        installedPackages: Collection<String>
    ): Pair<Boolean, Map<String, String>> {
        val isBypassMode = XrayProfilePersistence.loadBypassMode(context)
        val normalized = normalizeAction(action, isBypassMode)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val previousAction = prefs.getString(packageName, null)
        prefs.edit().putString(packageName, normalized).apply()

        if (normalized == ACTION_BLOCK) {
            ThreatDetectionManager.blockApp(context, packageName)
        } else if (previousAction == ACTION_BLOCK || ThreatDetectionManager.isAppBlocked(packageName)) {
            ThreatDetectionManager.unblockApp(context, packageName)
        }

        syncFromPrefs(context, isBypassMode)
        return loadState(context, installedPackages)
    }

    /**
     * Applies a bulk policy ("All to Proxy" or "All to Direct") across all installed applications
     * and updates the default split-tunneling mode for all other/newly installed apps.
     */
    fun setAllAppsAction(
        context: Context,
        targetAction: String,
        installedPackages: Collection<String>
    ): Pair<Boolean, Map<String, String>> {
        val isBypassMode = targetAction.uppercase() != ACTION_DIRECT
        val normalized = defaultAction(isBypassMode)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        val existingEntries = prefs.all.entries
            .filter { (_, v) -> v is String && v in VALID_ACTIONS }
            .map { it.key }
        val previouslyBlocked = (existingEntries + installedPackages).distinct().filter { pkg ->
            prefs.getString(pkg, null) == ACTION_BLOCK
        }
        for (pkg in previouslyBlocked) {
            if (ThreatDetectionManager.isAppBlocked(pkg)) {
                ThreatDetectionManager.unblockApp(context, pkg)
            }
        }

        val editor = prefs.edit()
        for (key in existingEntries) {
            editor.remove(key)
        }
        for (pkg in installedPackages) {
            editor.putString(pkg, normalized)
        }
        editor.apply()

        XrayProfilePersistence.saveBypassMode(context, isBypassMode)
        syncFromPrefs(context, isBypassMode)
        return isBypassMode to installedPackages.associateWith { normalized }
    }

    /**
     * Computes `allowedAppsList` from all stored per-app actions for [isBypassMode].
     */
    fun computeVpnAppsList(savedActions: Map<String, String>, isBypassMode: Boolean): List<String> {
        return savedActions.entries
            .asSequence()
            .filter { (_, value) ->
                if (isBypassMode) {
                    value == ACTION_DIRECT
                } else {
                    value == ACTION_PROXY || value == ACTION_BLOCK
                }
            }
            .map { it.key }
            .sorted()
            .toList()
    }

    private fun syncFromPrefs(context: Context, isBypassMode: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedMap = buildMap {
            for ((key, value) in prefs.all) {
                val upper = (value as? String)?.uppercase()
                if (upper != null && upper in VALID_ACTIONS) {
                    put(key, upper)
                }
            }
        }
        val vpnApps = computeVpnAppsList(savedMap, isBypassMode)
        XrayProfilePersistence.saveBypassMode(context, isBypassMode)
        XrayProfilePersistence.saveAllowedApps(context, vpnApps)

        VpnManagerService.isBypassMode = isBypassMode
        VpnManagerService.allowedAppsList = vpnApps
        VpnManagerService.blockedAppsList = XrayProfilePersistence.loadBlockedApps(context).toList()
    }
}
