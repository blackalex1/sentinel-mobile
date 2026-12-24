package com.xprox.sentinel.ui.screens.profiles

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.config.model.RoutingTableRule
import com.xprox.sentinel.config.persistence.QuickActionsPrefs
import com.xprox.sentinel.config.persistence.RoutingTablePrefs
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.core.models.RoutingPreset
import com.xprox.sentinel.data.InstalledAppEntry
import com.xprox.sentinel.data.InstalledAppsRepository
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.service.vpn.VpnManagerService
import com.xprox.sentinel.service.vpn.VpnServiceController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RoutingViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext

    private val _activeSubTab = MutableStateFlow(0)
    val activeSubTab: StateFlow<Int> = _activeSubTab.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppEntry>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppEntry>> = _installedApps.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val filteredApps: StateFlow<List<InstalledAppEntry>> = combine(_installedApps, _searchQuery) { apps, q ->
        if (q.isEmpty()) apps
        else apps.filter {
            it.appName.contains(q, ignoreCase = true) || it.packageName.contains(q, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _customDirectRules = MutableStateFlow<List<String>>(emptyList())
    val customDirectRules: StateFlow<List<String>> = _customDirectRules.asStateFlow()

    private val _customProxyRules = MutableStateFlow<List<String>>(emptyList())
    val customProxyRules: StateFlow<List<String>> = _customProxyRules.asStateFlow()

    private val _customBlockRules = MutableStateFlow<List<String>>(emptyList())
    val customBlockRules: StateFlow<List<String>> = _customBlockRules.asStateFlow()

    private val _geoIpRules = MutableStateFlow<Set<String>>(emptySet())
    val geoIpRules: StateFlow<Set<String>> = _geoIpRules.asStateFlow()

    private val _geoSiteRules = MutableStateFlow<Set<String>>(emptySet())
    val geoSiteRules: StateFlow<Set<String>> = _geoSiteRules.asStateFlow()

    private val _corePresets = MutableStateFlow<List<RoutingPreset>>(emptyList())
    val corePresets: StateFlow<List<RoutingPreset>> = _corePresets.asStateFlow()

    private val _presetStates = MutableStateFlow<Map<String, Pair<Boolean, QuickAction>>>(emptyMap())
    val presetStates: StateFlow<Map<String, Pair<Boolean, QuickAction>>> = _presetStates.asStateFlow()

    private val _tableRules = MutableStateFlow<List<RoutingTableRule>>(emptyList())
    val tableRules: StateFlow<List<RoutingTableRule>> = _tableRules.asStateFlow()

    init {
        loadInitialState()
    }

    fun loadInitialState() {
        val bypassRu = XrayProfilePersistence.loadBypassRuSites(appContext)
        val bypassTorrents = XrayProfilePersistence.loadBypassTorrents(appContext)
        val blockQuic = XrayProfilePersistence.loadBlockQuic(appContext)
        val bypassLan = XrayProfilePersistence.loadBypassLan(appContext)

        _customDirectRules.value = XrayProfilePersistence.loadCustomDirectRules(appContext)
        _customProxyRules.value = XrayProfilePersistence.loadCustomProxyRules(appContext)
        _customBlockRules.value = XrayProfilePersistence.loadCustomBlockRules(appContext)

        VpnManagerService.allowedAppsList = XrayProfilePersistence.loadAllowedApps(appContext)
        VpnManagerService.isBypassMode = XrayProfilePersistence.loadBypassMode(appContext)
        VpnManagerService.geoipRulesList = XrayProfilePersistence.loadGeoIpRules(appContext)
        VpnManagerService.geositeRulesList = XrayProfilePersistence.loadGeoSiteRules(appContext)

        _geoIpRules.value = VpnManagerService.geoipRulesList.toSet()
        _geoSiteRules.value = VpnManagerService.geositeRulesList.toSet()

        val isRu = LanguageManager.currentLanguage.value.code == "ru"
        _tableRules.value = RoutingTablePrefs.load(appContext, isRu)

        val presets = SentinelCore.listPresets()
        _corePresets.value = presets

        val prefs = QuickActionsPrefs.prefs(appContext)
        _presetStates.value = presets.associate { preset ->
            val defaultEnabled = when (preset.id) {
                "ru" -> bypassRu
                "bittorrent" -> bypassTorrents
                "lan" -> bypassLan
                "quic" -> blockQuic
                "ip_checkers" -> true
                else -> false
            }
            val checked = prefs.getBoolean("enabled_${preset.id}", defaultEnabled)
            val actionKey = if (preset.id == "bittorrent") "action_bt" else "action_${preset.id}"
            val savedAction = prefs.getString(actionKey, null)
            val action = parseQuickAction(savedAction, parseQuickAction(preset.defaultTarget, QuickAction.DIRECT))
            preset.id to (checked to action)
        }

        viewModelScope.launch {
            _installedApps.value = InstalledAppsRepository.getLauncherApps(appContext)
        }
    }

    fun setActiveSubTab(index: Int) {
        _activeSubTab.value = index
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setPresetChecked(presetId: String, checked: Boolean) {
        QuickActionsPrefs.prefs(appContext).edit().putBoolean("enabled_$presetId", checked).apply()
        when (presetId) {
            "ru" -> XrayProfilePersistence.saveBypassRuSites(appContext, checked)
            "bittorrent" -> XrayProfilePersistence.saveBypassTorrents(appContext, checked)
            "lan" -> XrayProfilePersistence.saveBypassLan(appContext, checked)
            "quic" -> XrayProfilePersistence.saveBlockQuic(appContext, checked)
        }
        _presetStates.update { map ->
            val curAction = map[presetId]?.second ?: QuickAction.DIRECT
            map + (presetId to (checked to curAction))
        }
        reloadVpnConfig()
    }

    fun setPresetAction(presetId: String, action: QuickAction) {
        val actionKey = if (presetId == "bittorrent") "action_bt" else "action_$presetId"
        QuickActionsPrefs.prefs(appContext).edit().putString(actionKey, action.name).apply()
        _presetStates.update { map ->
            val curChecked = map[presetId]?.first ?: false
            map + (presetId to (curChecked to action))
        }
        reloadVpnConfig()
    }

    fun updateTableRules(updated: List<RoutingTableRule>) {
        _tableRules.value = updated
        RoutingTablePrefs.save(appContext, updated)
        reloadVpnConfig()
    }

    fun addCustomRule(target: String, rule: String) {
        when (target) {
            "Direct" -> {
                val nextList = (_customDirectRules.value + rule).distinct()
                _customDirectRules.value = nextList
                XrayProfilePersistence.saveCustomDirectRules(appContext, nextList)
            }
            "Proxy" -> {
                val nextList = (_customProxyRules.value + rule).distinct()
                _customProxyRules.value = nextList
                XrayProfilePersistence.saveCustomProxyRules(appContext, nextList)
            }
            "Block" -> {
                val nextList = (_customBlockRules.value + rule).distinct()
                _customBlockRules.value = nextList
                XrayProfilePersistence.saveCustomBlockRules(appContext, nextList)
            }
        }
        reloadVpnConfig()
    }

    fun removeCustomRule(target: String, rule: String) {
        when (target) {
            "Direct" -> {
                val nextList = _customDirectRules.value - rule
                _customDirectRules.value = nextList
                XrayProfilePersistence.saveCustomDirectRules(appContext, nextList)
            }
            "Proxy" -> {
                val nextList = _customProxyRules.value - rule
                _customProxyRules.value = nextList
                XrayProfilePersistence.saveCustomProxyRules(appContext, nextList)
            }
            "Block" -> {
                val nextList = _customBlockRules.value - rule
                _customBlockRules.value = nextList
                XrayProfilePersistence.saveCustomBlockRules(appContext, nextList)
            }
        }
        reloadVpnConfig()
    }

    fun toggleGeoIpRule(preset: String, checked: Boolean) {
        val nextSet = _geoIpRules.value.toMutableSet()
        if (checked) nextSet.add(preset) else nextSet.remove(preset)
        _geoIpRules.value = nextSet
        VpnManagerService.geoipRulesList = nextSet.toList()
        XrayProfilePersistence.saveGeoIpRules(appContext, nextSet.toList())
        reloadVpnConfig()
    }

    fun toggleGeoSiteRule(preset: String, checked: Boolean) {
        val nextSet = _geoSiteRules.value.toMutableSet()
        if (checked) nextSet.add(preset) else nextSet.remove(preset)
        _geoSiteRules.value = nextSet
        VpnManagerService.geositeRulesList = nextSet.toList()
        XrayProfilePersistence.saveGeoSiteRules(appContext, nextSet.toList())
        reloadVpnConfig()
    }

    fun reloadVpnConfig() {
        VpnServiceController.reloadConfigIfRunning(appContext)
    }

    private fun parseQuickAction(name: String?, default: QuickAction): QuickAction {
        if (name == null) return default
        return when (name.uppercase()) {
            "VPN", "PROXY" -> QuickAction.VPN
            "DIRECT" -> QuickAction.DIRECT
            "BLOCKED", "BLOCK" -> QuickAction.BLOCKED
            else -> default
        }
    }
}
