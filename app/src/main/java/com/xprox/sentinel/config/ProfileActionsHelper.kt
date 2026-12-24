package com.xprox.sentinel.config

import android.content.Context
import com.xprox.sentinel.config.model.ServerProfile
import com.xprox.sentinel.config.parser.ProxyLinkParser
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import java.util.UUID

/**
 * Pure domain and persistence helpers for creating, importing, editing, cloning, exporting,
 * and resolving active server profiles. Contains no Android UI or clipboard side effects.
 */
object ProfileActionsHelper {
    fun emptyDefaultProfile(): ServerProfile =
        ServerProfile(
            name = "My Connection",
            address = "",
            port = 443,
            uuid = "",
            type = "VLESS",
            security = "none",
            path = ""
        )

    fun resolveActiveOrFallbackProfile(
        context: Context,
        profiles: List<ServerProfile>
    ): ServerProfile {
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

    fun saveEditedProfileAndSync(
        context: Context,
        profiles: List<ServerProfile>,
        activeProfile: ServerProfile,
        editingProfile: ServerProfile?,
        savedProfile: ServerProfile
    ): Pair<List<ServerProfile>, ServerProfile> {
        val updatedList = profiles.toMutableList()
        val existingIndex = updatedList.indexOfFirst { it.id == savedProfile.id }
        if (existingIndex != -1) {
            updatedList[existingIndex] = savedProfile
        } else {
            updatedList.add(savedProfile)
        }
        XrayProfilePersistence.saveProfiles(context, updatedList)
        markInitialProxySyncIfNeeded(context, updatedList)

        val nextActive = if (editingProfile?.id == activeProfile.id || (editingProfile == null && updatedList.size == 1)) {
            XrayProfilePersistence.setSelectedProfileId(context, savedProfile.id)
            savedProfile
        } else {
            activeProfile
        }
        return updatedList to nextActive
    }

    /**
     * Parses, persists, and selects imported proxy links; returns (updatedProfiles, lastImported, addedCount)
     * or null when no valid profiles were parsed.
     */
    fun importProfiles(
        context: Context,
        currentProfiles: List<ServerProfile>,
        rawLines: List<String>
    ): Triple<List<ServerProfile>, ServerProfile, Int>? {
        val imported = rawLines.mapNotNull { ProxyLinkParser.parse(it) }
        if (imported.isEmpty()) return null

        val updatedList = currentProfiles + imported
        XrayProfilePersistence.saveProfiles(context, updatedList)
        markInitialProxySyncIfNeeded(context, updatedList)

        val lastImported = imported.last()
        XrayProfilePersistence.setSelectedProfileId(context, lastImported.id)
        return Triple(updatedList, lastImported, imported.size)
    }

    fun createDirectProfile(
        context: Context,
        currentProfiles: List<ServerProfile>,
        defaultName: String
    ): Pair<List<ServerProfile>, ServerProfile> {
        val directProfile = ServerProfile(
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
        return updatedList to directProfile
    }

    fun deleteProfileAndResolve(
        context: Context,
        profiles: List<ServerProfile>,
        profileToDelete: ServerProfile,
        currentActive: ServerProfile
    ): Pair<List<ServerProfile>, ServerProfile> {
        val updatedList = profiles.filter { it.id != profileToDelete.id }
        XrayProfilePersistence.saveProfiles(context, updatedList)
        val nextActive = if (profileToDelete.id == currentActive.id) {
            resolveActiveOrFallbackProfile(context, updatedList)
        } else {
            currentActive
        }
        return updatedList to nextActive
    }

    fun cloneProfile(
        context: Context,
        profiles: List<ServerProfile>,
        profileToClone: ServerProfile
    ): Pair<List<ServerProfile>, ServerProfile> {
        val cloned = profileToClone.copy(
            id = UUID.randomUUID().toString(),
            name = "${profileToClone.name} (Copy)"
        )
        val updatedList = profiles.toMutableList()
        val index = updatedList.indexOfFirst { it.id == profileToClone.id }
        if (index != -1) {
            updatedList.add(index + 1, cloned)
        } else {
            updatedList.add(cloned)
        }
        XrayProfilePersistence.saveProfiles(context, updatedList)
        return updatedList to cloned
    }

    /** Exports a non-DIRECT profile as a shareable URI link, or null when export is disallowed. */
    fun exportProfileLink(profile: ServerProfile): String? {
        if (profile.type.uppercase() == "DIRECT") return null
        return ProxyLinkParser.export(profile)
    }

    private fun markInitialProxySyncIfNeeded(context: Context, profiles: List<ServerProfile>) {
        if (XrayProfilePersistence.isInitialProxySyncDone(context)) return
        val hasRealProxy = profiles.any { it.type.uppercase() != "DIRECT" && it.address.isNotEmpty() }
        if (hasRealProxy) {
            XrayProfilePersistence.saveInitialProxySyncDone(context, true)
        }
    }
}
