package com.xprox.sentinel.ui.screens.dashboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.xprox.sentinel.config.ProfileActionsHelper
import com.xprox.sentinel.config.model.ServerProfile
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.service.vpn.VpnManagerService
import com.xprox.sentinel.service.vpn.VpnServiceController
import com.xprox.sentinel.ui.components.profile.ProfileCardActions

/**
 * Creates a referentially stable [ProfileCardActions] instance bound to latest dashboard state,
 * preventing list callbacks from forcing LazyColumn item recompositions on unrelated updates.
 */
@Composable
fun rememberDashboardProfileActions(
    context: Context,
    sysClipboard: ClipboardManager?,
    profiles: List<ServerProfile>,
    activeProfile: ServerProfile,
    isRunning: Boolean,
    onProfilesChanged: (List<ServerProfile>) -> Unit,
    onActiveProfileChanged: (ServerProfile) -> Unit,
    onEditProfile: (ServerProfile) -> Unit,
    onPingProfile: (ServerProfile) -> Unit
): ProfileCardActions {
    val latestProfiles by rememberUpdatedState(profiles)
    val latestActive by rememberUpdatedState(activeProfile)
    val latestRunning by rememberUpdatedState(isRunning)
    val latestOnProfilesChanged by rememberUpdatedState(onProfilesChanged)
    val latestOnActiveChanged by rememberUpdatedState(onActiveProfileChanged)
    val latestOnEdit by rememberUpdatedState(onEditProfile)
    val latestOnPing by rememberUpdatedState(onPingProfile)

    return remember(context, sysClipboard) {
        ProfileCardActions(
            onSelect = { profile ->
                val previousId = latestActive.id
                latestOnActiveChanged(profile)
                VpnManagerService.selectedProfile = profile
                XrayProfilePersistence.setSelectedProfileId(context, profile.id)
                VpnManagerService.measureProfilePing(profile)
                if (previousId != profile.id) {
                    VpnServiceController.reloadConfigIfRunning(context, latestRunning, profile.id)
                }
            },
            onEdit = { profile -> latestOnEdit(profile) },
            onDelete = { profile ->
                val (updated, nextActive) = ProfileUiActions.deleteProfileAndResolve(
                    context = context,
                    profiles = latestProfiles,
                    profileToDelete = profile,
                    currentActive = latestActive
                )
                latestOnProfilesChanged(updated)
                latestOnActiveChanged(nextActive)
            },
            onClone = { profile ->
                latestOnProfilesChanged(
                    ProfileUiActions.cloneProfileInList(context, latestProfiles, profile)
                )
            },
            onExport = { profile ->
                ProfileUiActions.copyProfileExportLink(context, sysClipboard, profile)
            },
            onPing = { profile -> latestOnPing(profile) }
        )
    }
}

/**
 * UI-layer wrappers around [ProfileActionsHelper] that surface Toast feedback and Clipboard actions.
 */
object ProfileUiActions {
    fun applyImportedProfiles(
        context: Context,
        currentProfiles: List<ServerProfile>,
        rawLines: List<String>
    ): Pair<List<ServerProfile>, ServerProfile>? {
        val imported = ProfileActionsHelper.importProfiles(context, currentProfiles, rawLines)
        if (imported == null) {
            Toast.makeText(context, LanguageManager.getString("invalid_link"), Toast.LENGTH_LONG).show()
            return null
        }
        val (updatedList, lastImported, count) = imported
        val addedMsg = if (LanguageManager.currentLanguage.value.code == "ru") {
            "Добавлено соединений: $count"
        } else {
            "Added $count profile(s)"
        }
        Toast.makeText(context, addedMsg, Toast.LENGTH_SHORT).show()
        return updatedList to lastImported
    }

    fun createAndSelectDirectProfile(
        context: Context,
        currentProfiles: List<ServerProfile>,
        defaultName: String
    ): Pair<List<ServerProfile>, ServerProfile> {
        val result = ProfileActionsHelper.createDirectProfile(context, currentProfiles, defaultName)
        val isRu = LanguageManager.currentLanguage.value.code == "ru"
        Toast.makeText(
            context,
            if (isRu) "Создан профиль анализа трафика" else "Created direct traffic analysis profile",
            Toast.LENGTH_SHORT
        ).show()
        return result
    }

    fun deleteProfileAndResolve(
        context: Context,
        profiles: List<ServerProfile>,
        profileToDelete: ServerProfile,
        currentActive: ServerProfile
    ): Pair<List<ServerProfile>, ServerProfile> {
        val result = ProfileActionsHelper.deleteProfileAndResolve(context, profiles, profileToDelete, currentActive)
        Toast.makeText(context, "Profile deleted.", Toast.LENGTH_SHORT).show()
        return result
    }

    fun cloneProfileInList(
        context: Context,
        profiles: List<ServerProfile>,
        profileToClone: ServerProfile
    ): List<ServerProfile> {
        val (updatedList, cloned) = ProfileActionsHelper.cloneProfile(context, profiles, profileToClone)
        Toast.makeText(context, "Соединение клонировано: ${cloned.name}", Toast.LENGTH_SHORT).show()
        return updatedList
    }

    fun copyProfileExportLink(
        context: Context,
        sysClipboard: ClipboardManager?,
        profile: ServerProfile
    ) {
        val link = ProfileActionsHelper.exportProfileLink(profile)
        if (link == null) {
            Toast.makeText(context, LanguageManager.getString("direct_export_error"), Toast.LENGTH_SHORT).show()
            return
        }
        sysClipboard?.setPrimaryClip(ClipData.newPlainText("Proxy Link", link))
        val protocol = profile.type.uppercase()
        Toast.makeText(
            context,
            if (LanguageManager.currentLanguage.value.code == "ru") "Ссылка $protocol скопирована!" else "$protocol link copied!",
            Toast.LENGTH_SHORT
        ).show()
    }
}
