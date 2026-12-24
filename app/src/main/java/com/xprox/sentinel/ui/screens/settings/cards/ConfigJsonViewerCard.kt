package com.xprox.sentinel.ui.screens.settings.cards

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.core.models.CoreConfigSummary
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.ui.screens.settings.cards.configviewer.ConfigHopTab
import com.xprox.sentinel.ui.screens.settings.cards.configviewer.ConfigJsonCodeBox
import com.xprox.sentinel.ui.screens.settings.cards.configviewer.ConfigJsonSectionFilter
import com.xprox.sentinel.ui.screens.settings.cards.configviewer.ConfigQuickJumpTags
import com.xprox.sentinel.ui.screens.settings.cards.configviewer.ConfigViewerDiskState
import com.xprox.sentinel.ui.screens.settings.cards.configviewer.ConfigViewerMetadataCard
import com.xprox.sentinel.ui.screens.settings.cards.configviewer.ConfigViewerToolbar
import com.xprox.sentinel.ui.screens.settings.cards.configviewer.readConfigViewerDiskState
import com.xprox.sentinel.ui.screens.settings.cards.configviewer.rememberConfigViewerActions
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

typealias ConfigHopTab = com.xprox.sentinel.ui.screens.settings.cards.configviewer.ConfigHopTab

@Composable
fun ConfigJsonViewerCard(
    context: Context,
    isVpnActive: Boolean
) {
    val c = SentinelTheme.colors
    val coroutineScope = rememberCoroutineScope()
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"

    var selectedHop by remember { mutableStateOf(ConfigHopTab.HOP_2_MAIN) }
    var diskState by remember { mutableStateOf(ConfigViewerDiskState()) }
    var isLoading by remember { mutableStateOf(true) }
    var isWrapLines by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSection by remember { mutableStateOf<String?>(null) }

    val reloadConfig: () -> Unit = {
        isLoading = true
        coroutineScope.launch {
            diskState = readConfigViewerDiskState(context, isVpnActive)
            isLoading = false
        }
    }

    LaunchedEffect(isVpnActive) {
        reloadConfig()
    }

    val effectiveHop = if (diskState.isChainMode) selectedHop else ConfigHopTab.HOP_2_MAIN
    val isHop1 = effectiveHop == ConfigHopTab.HOP_1_ENTRY
    val currentJson = if (isHop1) diskState.hop1Json else diskState.hop2Json
    val currentFileSize = if (isHop1) diskState.hop1FileSize else diskState.hop2FileSize
    val currentLastModified = if (isHop1) diskState.hop1LastModified else diskState.hop2LastModified
    val currentFileName = if (isHop1) "entry_xray_config.json" else "secure_xray_config.json"
    val currentFilePath = if (isHop1) {
        XrayConfigManager.getEntryConfigFile(context).absolutePath
    } else {
        XrayConfigManager.getActiveConfigFile(context).absolutePath
    }

    var coreSummary by remember { mutableStateOf<CoreConfigSummary?>(null) }
    LaunchedEffect(currentJson) {
        coreSummary = withContext(Dispatchers.Default) {
            if (currentJson.isNotBlank()) {
                SentinelCore.summarizeCoreConfig("xray", currentJson)
            } else {
                null
            }
        }
    }

    val actions = rememberConfigViewerActions(
        context = context,
        coroutineScope = coroutineScope,
        isRu = isRu,
        currentJson = currentJson,
        currentFileName = currentFileName,
        hop1JsonContent = diskState.hop1Json,
        hop2JsonContent = diskState.hop2Json,
        hop1FileSize = diskState.hop1FileSize,
        hop2FileSize = diskState.hop2FileSize
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        ConfigViewerMetadataCard(
            isRu = isRu,
            isLiveConfig = diskState.isLiveConfig,
            isChainMode = diskState.isChainMode,
            effectiveHop = effectiveHop,
            onSelectHop = { selectedHop = it },
            currentJson = currentJson,
            currentFileSize = currentFileSize,
            currentLastModified = currentLastModified,
            coreSummary = coreSummary,
            actions = actions
        )

        Spacer(modifier = Modifier.height(12.dp))

        ConfigViewerToolbar(
            isRu = isRu,
            isChainMode = diskState.isChainMode,
            currentFileName = currentFileName,
            searchQuery = searchQuery,
            onSearchQueryChange = { searchQuery = it },
            isWrapLines = isWrapLines,
            onToggleWrap = { isWrapLines = !isWrapLines },
            actions = actions,
            onReload = reloadConfig
        )

        Spacer(modifier = Modifier.height(8.dp))

        ConfigQuickJumpTags(
            effectiveHop = effectiveHop,
            currentJson = currentJson,
            isRu = isRu,
            selectedSection = selectedSection,
            onSelectSection = { selectedSection = it }
        )

        Spacer(modifier = Modifier.height(10.dp))

        val filteredJson = remember(currentJson, selectedSection) {
            ConfigJsonSectionFilter.extractSection(currentJson, selectedSection)
        }

        ConfigJsonCodeBox(
            isRu = isRu,
            isLoading = isLoading,
            errorMessage = diskState.errorMessage,
            currentJson = currentJson,
            filteredJson = filteredJson,
            selectedSection = selectedSection,
            onClearSection = { selectedSection = null },
            currentFileName = currentFileName,
            isWrapLines = isWrapLines,
            searchQuery = searchQuery
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "PATH: $currentFilePath",
            fontSize = 9.5.sp,
            color = c.textDim,
            fontFamily = FontFamily.Monospace
        )
    }
}
