package com.xprox.sentinel.config

import com.xprox.sentinel.config.persistence.QuickActionsPrefs
import com.xprox.sentinel.config.persistence.RoutingTablePrefs
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import android.content.Context
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.core.models.CoreRoutingRuleRow
import com.xprox.sentinel.core.models.RoutingPreset
import com.xprox.sentinel.core.models.RoutingRule
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.service.threats.ThreatDetectionManager

internal object XrayRoutingCompiler {

    fun buildRoutingRules(
        context: Context,
        allowedApps: List<String>,
        blockedApps: List<String>,
        targetCore: String = "xray"
    ): List<RoutingRule> {
        val routingRules = mutableListOf<RoutingRule>()

        val blockedDests = ThreatDetectionManager.getBlockedDestinations().toList()
        if (blockedDests.isNotEmpty()) {
            val (ips, domains) = blockedDests.partition { XrayNetworkUtils.isNumericIpAddress(it) }
            if (ips.isNotEmpty()) routingRules.add(RoutingRule(action = "block", ips = ips))
            if (domains.isNotEmpty()) routingRules.add(RoutingRule(action = "block", domains = domains))
        }

        val blockedPorts = ThreatDetectionManager.getBlockedPorts().toList()
        if (blockedPorts.isNotEmpty()) {
            routingRules.add(RoutingRule(action = "block", ports = blockedPorts.map { it.toString() }))
        }

        if (targetCore.equals("sing-box", ignoreCase = true)) {
            val pm = context.packageManager
            val allBlockedApps = (blockedApps + ThreatDetectionManager.getBlockedAppsList()).distinct()
            val blockedUids = allBlockedApps.mapNotNull { pkg ->
                try {
                    if (pkg.isNotEmpty() && !pkg.startsWith("android.system.") && !pkg.startsWith("android.uid.")) {
                        pm.getPackageUid(pkg, 0).toString()
                    } else null
                } catch (_: Exception) {
                    null
                }
            }
            if (blockedUids.isNotEmpty()) {
                routingRules.add(RoutingRule(action = "block", packageUids = blockedUids))
            }
        }

        val presets = SentinelCore.listPresets()
        val presetsById = presets.associateBy { it.id }
        val handledPresetIds = mutableSetOf<String>()
        var customRulesHandled = false

        val isRu = LanguageManager.currentLanguage.value.code == "ru"
        val tableRules = RoutingTablePrefs.load(context, isRu)

        for (tableRule in tableRules) {
            if (tableRule.id == RoutingTablePrefs.CUSTOM_RULES_ID) {
                customRulesHandled = true
                if (tableRule.enabled) {
                    emitAllCustomRules(context, routingRules)
                }
                continue
            }
            val presetId = RoutingTablePrefs.resolvePresetId(tableRule) ?: continue
            handledPresetIds.add(presetId)
            if (!tableRule.enabled) continue

            val summary = presetsById[presetId] ?: continue
            val fullPreset = SentinelCore.getPreset(presetId) ?: summary
            val target = QuickActionsPrefs.tableActionToCoreAction(tableRule.action)
            addPresetRoutingRules(routingRules, target, fullPreset)
        }

        if (!customRulesHandled) {
            emitAllCustomRules(context, routingRules)
        }

        val isBypassRu = XrayProfilePersistence.loadBypassRuSites(context)
        val isBypassTorrents = XrayProfilePersistence.loadBypassTorrents(context)
        val isBypassLan = XrayProfilePersistence.loadBypassLan(context)
        val isBlockQuic = XrayProfilePersistence.loadBlockQuic(context)

        for (p in presets) {
            val presetId = p.id
            if (presetId in handledPresetIds) continue
            val isEnabled = when (presetId) {
                "ru" -> isBypassRu
                "bittorrent" -> isBypassTorrents
                "lan" -> isBypassLan
                "quic" -> isBlockQuic
                else -> QuickActionsPrefs.isPresetEnabled(context, presetId)
            }
            if (!isEnabled) continue

            val savedAction = QuickActionsPrefs.getPresetAction(context, presetId, p.defaultTarget)
            val target = QuickActionsPrefs.tableActionToCoreAction(savedAction)
            val fullPreset = SentinelCore.getPreset(presetId) ?: p
            addPresetRoutingRules(routingRules, target, fullPreset)
        }

        if (!XrayProfilePersistence.loadBypassMode(context) && allowedApps.isEmpty()) {
            routingRules.add(RoutingRule(action = "direct", inboundTags = listOf("tun-in")))
        }

        val optimized = SentinelCore.optimizeRules(
            routingRules.mapIndexed { idx, rule ->
                CoreRoutingRuleRow(
                    order = idx + 1,
                    enabled = true,
                    target = rule.outboundTag?.takeIf { it.isNotBlank() } ?: rule.action,
                    inbounds = rule.inboundTags,
                    domains = rule.domains,
                    ips = rule.ips,
                    protocols = rule.protocols,
                    ports = rule.ports,
                    processNames = rule.processNames,
                    packageUids = rule.packageUids
                )
            }
        )
        return optimized.map { row ->
            val stdAction = row.target.lowercase()
            RoutingRule(
                action = if (stdAction in setOf("block", "direct", "proxy")) stdAction else "proxy",
                outboundTag = if (stdAction !in setOf("block", "direct", "proxy")) row.target else null,
                domains = row.domains,
                ips = row.ips,
                ports = row.ports,
                protocols = row.protocols,
                packageUids = row.packageUids,
                processNames = row.processNames,
                inboundTags = row.inbounds
            )
        }
    }

    private fun emitAllCustomRules(context: Context, routingRules: MutableList<RoutingRule>) {
        addCustomRoutingRules(routingRules, "block", XrayProfilePersistence.loadCustomBlockRules(context))
        addCustomRoutingRules(routingRules, "direct", XrayProfilePersistence.loadCustomDirectRules(context))
        addCustomRoutingRules(routingRules, "proxy", XrayProfilePersistence.loadCustomProxyRules(context))
    }

    private fun addPresetRoutingRules(
        routingRules: MutableList<RoutingRule>,
        target: String,
        fullPreset: RoutingPreset
    ) {
        if (!fullPreset.domains.isNullOrEmpty()) {
            routingRules.add(
                RoutingRule(action = target, domains = fullPreset.domains, protocols = fullPreset.protocols, ports = fullPreset.ports)
            )
        }
        if (!fullPreset.ips.isNullOrEmpty()) {
            routingRules.add(
                RoutingRule(action = target, ips = fullPreset.ips, protocols = fullPreset.protocols, ports = fullPreset.ports)
            )
        }
        if (fullPreset.domains.isNullOrEmpty() && fullPreset.ips.isNullOrEmpty() &&
            (!fullPreset.protocols.isNullOrEmpty() || !fullPreset.ports.isNullOrEmpty())
        ) {
            routingRules.add(RoutingRule(action = target, protocols = fullPreset.protocols, ports = fullPreset.ports))
        }
    }

    private fun addCustomRoutingRules(
        routingRules: MutableList<RoutingRule>,
        action: String,
        rules: List<String>
    ) {
        if (rules.isEmpty()) return
        val domains = mutableListOf<String>()
        val ips = mutableListOf<String>()
        for (raw in rules) {
            val tr = raw.trim()
            if (tr.isEmpty()) continue
            if (XrayNetworkUtils.isIpOrGeoIpMatcher(tr)) {
                ips.add(tr)
            } else {
                domains.add(tr)
            }
        }
        if (domains.isNotEmpty()) routingRules.add(RoutingRule(action = action, domains = domains))
        if (ips.isNotEmpty()) routingRules.add(RoutingRule(action = action, ips = ips))
    }
}
