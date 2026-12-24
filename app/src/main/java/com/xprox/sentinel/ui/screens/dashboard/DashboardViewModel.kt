package com.xprox.sentinel.ui.screens.dashboard

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.xprox.sentinel.config.ProfileActionsHelper
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.config.model.ServerProfile
import com.xprox.sentinel.service.vpn.VpnManagerService
import com.xprox.sentinel.service.vpn.VpnNetworkHelper
import com.xprox.sentinel.service.vpn.VpnServiceController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class DashboardViewModel(application: Application) : AndroidViewModel(application) {

    private val _profilePings = MutableStateFlow<Map<String, Int?>>(emptyMap())
    val profilePings: StateFlow<Map<String, Int?>> = _profilePings.asStateFlow()

    private val _pingingProfiles = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val pingingProfiles: StateFlow<Map<String, Boolean>> = _pingingProfiles.asStateFlow()

    private val _isChainEnabled = MutableStateFlow(false)
    val isChainEnabled: StateFlow<Boolean> = _isChainEnabled.asStateFlow()

    private val _chainProfiles = MutableStateFlow<List<ServerProfile>>(emptyList())
    val chainProfiles: StateFlow<List<ServerProfile>> = _chainProfiles.asStateFlow()

    fun setChainEnabled(enabled: Boolean) {
        _isChainEnabled.value = enabled
    }

    fun setChainProfiles(profiles: List<ServerProfile>) {
        _chainProfiles.value = profiles
    }

    fun syncSelectedAndChain(
        context: Context,
        activeProfile: ServerProfile,
        isRunning: Boolean,
        activePort: Int,
        triggerNetworkChecks: Boolean,
        onProfilesLoaded: (List<ServerProfile>) -> Unit,
        onActiveProfileResolved: (ServerProfile) -> Unit
    ) {
        onProfilesLoaded(XrayProfilePersistence.loadProfiles(context))
        _isChainEnabled.value = XrayProfilePersistence.loadChainEnabled(context)
        _chainProfiles.value = XrayProfilePersistence.resolveChainProfiles(context)

        val selected = XrayProfilePersistence.resolveActiveProfile(context)
        if (selected != null) {
            if (triggerNetworkChecks) {
                onActiveProfileResolved(selected)
                VpnManagerService.selectedProfile = selected
                VpnManagerService.measureProfilePing(selected)
                VpnManagerService.fetchPublicIp(socksPort = if (isRunning) activePort else 0)
            } else if (
                activeProfile.id != selected.id ||
                activeProfile.name != selected.name ||
                activeProfile.address != selected.address
            ) {
                onActiveProfileResolved(selected)
                VpnManagerService.selectedProfile = selected
            }
        } else {
            if (triggerNetworkChecks) {
                VpnManagerService.fetchPublicIp(socksPort = 0)
            } else if (activeProfile.address.isNotEmpty()) {
                val empty = ProfileActionsHelper.emptyDefaultProfile()
                onActiveProfileResolved(empty)
                VpnManagerService.selectedProfile = empty
            }
        }
    }

    fun pingProfile(profile: ServerProfile) {
        VpnNetworkHelper.measureProfileTcpPingAsync(
            profile = profile,
            coroutineScope = viewModelScope,
            onStart = { _pingingProfiles.update { it + (profile.id to true) } },
            onComplete = { measured ->
                _profilePings.update { it + (profile.id to measured) }
                _pingingProfiles.update { it + (profile.id to false) }
            }
        )
    }

    fun pingBatch(batch: List<ServerProfile>) {
        VpnNetworkHelper.batchPingProfilesAsync(
            profiles = batch,
            coroutineScope = viewModelScope,
            onStart = { ids -> _pingingProfiles.update { it + ids.associateWith { true } } },
            onComplete = { results ->
                _profilePings.update { it + results }
                _pingingProfiles.update { it + results.keys.associateWith { false } }
            }
        )
    }

    fun refreshActiveTelemetry(activeProfile: ServerProfile, isRunning: Boolean, activePort: Int) {
        if (activeProfile.type.uppercase() != "DIRECT" && activeProfile.address.isNotEmpty()) {
            VpnManagerService.measureProfilePing(activeProfile)
            VpnManagerService.fetchPublicIp(socksPort = if (isRunning) activePort else 0)
        } else if (activeProfile.type.uppercase() == "DIRECT") {
            VpnManagerService.fetchPublicIp(socksPort = if (isRunning) activePort else 0)
        }
    }

    fun reloadVpnIfActive(context: Context, isRunning: Boolean, profileId: String) {
        VpnServiceController.reloadConfigIfRunning(context, isRunning, profileId)
    }
}
