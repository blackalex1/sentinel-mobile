package com.xprox.sentinel.ui.screens

import com.xprox.sentinel.config.persistence.TrafficLogsUiPrefs
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.core.models.AndroidLogStats
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.log.LogExporter
import com.xprox.sentinel.log.LogManager
import com.xprox.sentinel.service.xray.XrayProcessManager
import com.xprox.sentinel.ui.designsystem.components.SentinelBackground
import com.xprox.sentinel.ui.designsystem.components.SentinelSegmentedTabs
import com.xprox.sentinel.ui.designsystem.components.SentinelTabItem
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle
import com.xprox.sentinel.ui.screens.trafficlogs.AppSelectorItem
import com.xprox.sentinel.ui.screens.trafficlogs.AppSelectorDialog
import com.xprox.sentinel.ui.screens.trafficlogs.LogsActionControls
import com.xprox.sentinel.ui.screens.trafficlogs.LogsSelectorTriggers
import com.xprox.sentinel.ui.screens.trafficlogs.SessionSelectorDialog
import com.xprox.sentinel.ui.screens.trafficlogs.TrafficLogsConsoleCard
import com.xprox.sentinel.ui.screens.trafficlogs.VisualLogEntry
import com.xprox.sentinel.ui.screens.trafficlogs.formatCoreVisualLogEntry
import com.xprox.sentinel.ui.screens.trafficlogs.loadInstalledAppSelectorItems
import com.xprox.sentinel.ui.screens.trafficlogs.parseHistoricalVisualLogs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun TrafficLogsScreen() {
    val c = SentinelTheme.colors
    val context = LocalContext.current
    var filterSensitiveOnly by remember {
        mutableStateOf(TrafficLogsUiPrefs.loadFilterSensitiveOnly(context))
    }

    val allAppsText = string("all_apps")
    val activeSessionText = string("active_session_name")

    var selectedAppPackage by remember {
        mutableStateOf(TrafficLogsUiPrefs.loadSelectedAppPackage(context))
    }
    var selectedAppName by remember { mutableStateOf("") }
    var showAppSelector by remember { mutableStateOf(false) }

    var selectedSessionIndex by remember { mutableIntStateOf(0) }
    var selectedSessionName by remember { mutableStateOf("") }
    var showSessionSelector by remember { mutableStateOf(false) }
    var sessionHistoryList by remember { mutableStateOf<List<LogManager.SessionInfo>>(emptyList()) }
    var installedApps by remember { mutableStateOf<List<AppSelectorItem>>(emptyList()) }
    var coreStats by remember { mutableStateOf<AndroidLogStats?>(null) }

    LaunchedEffect(selectedAppPackage, allAppsText) {
        selectedAppName = if (selectedAppPackage == "all") {
            allAppsText
        } else {
            TrafficLogsUiPrefs.loadSelectedAppName(context).ifEmpty { allAppsText }
        }
    }

    LaunchedEffect(selectedSessionIndex, activeSessionText) {
        selectedSessionName = if (selectedSessionIndex == 0) {
            activeSessionText
        } else {
            "${LanguageManager.getString("prev_session_name")} $selectedSessionIndex"
        }
    }

    val logsList = remember { mutableStateListOf<VisualLogEntry>() }
    var selectedSourceIdx by remember { mutableIntStateOf(0) }
    val selectedLogSource = if (selectedSourceIdx == 0) "traffic" else "xray"
    val xrayLogsList = remember { mutableStateListOf<String>() }

    LaunchedEffect(selectedLogSource) {
        if (selectedLogSource == "xray") {
            xrayLogsList.clear()
            val initial = withContext(Dispatchers.IO) { XrayProcessManager.getXrayLogs(context) }
            xrayLogsList.addAll(initial.reversed())

            XrayProcessManager.xrayLogFlow.collect { line ->
                xrayLogsList.add(0, line)
                if (xrayLogsList.size > 1000) {
                    xrayLogsList.removeAt(xrayLogsList.size - 1)
                }
            }
        }
    }

    val historicalLogsState = remember { mutableStateListOf<VisualLogEntry>() }

    LaunchedEffect(selectedSessionIndex) {
        if (selectedSessionIndex > 0) {
            historicalLogsState.clear()
            val parsedList = withContext(Dispatchers.IO) {
                val loadedLines = LogManager.readLogs(context, selectedSessionIndex)
                val activePortsSet = LogManager.loadActivePorts(context)
                parseHistoricalVisualLogs(loadedLines, activePortsSet)
            }
            historicalLogsState.addAll(parsedList)
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            sessionHistoryList = LogManager.getSessionHistory(context)
            installedApps = loadInstalledAppSelectorItems(context)
            coreStats = SentinelCore.getLogStats()
        }
    }

    val activeSelectorApps = remember(logsList, installedApps) {
        val activePkgsInLogs = logsList.map { it.packageName }.toSet()
        installedApps.filter { activePkgsInLogs.contains(it.packageName) }
    }

    val logCounts = remember(logsList) { logsList.groupingBy { it.packageName }.eachCount() }
    val currentViewLogs = if (selectedSessionIndex == 0) logsList else historicalLogsState

    val filteredLogs by remember(selectedSessionIndex, selectedAppPackage, filterSensitiveOnly) {
        derivedStateOf {
            currentViewLogs.filter { log ->
                val matchesApp = if (selectedAppPackage == "all") true else log.packageName == selectedAppPackage
                val matchesSensitive = if (filterSensitiveOnly) log.isSensitive else true
                matchesApp && matchesSensitive
            }
        }
    }

    val activePorts = remember { mutableStateOf(emptySet<Int>()) }

    suspend fun refreshLiveCoreLogs() {
        val (visualEntries, stats, ports) = withContext(Dispatchers.IO) {
            val portsSet = activePorts.value.ifEmpty { LogManager.loadActivePorts(context) }
            val coreEntries = SentinelCore.getLogs(limit = 1000)
            Triple(
                coreEntries.map { formatCoreVisualLogEntry(it, portsSet) },
                SentinelCore.getLogStats(),
                portsSet
            )
        }
        activePorts.value = ports
        logsList.clear()
        logsList.addAll(visualEntries)
        coreStats = stats
    }

    LaunchedEffect(Unit) {
        LogManager.logSequenceFlow.collectLatest {
            if (selectedSessionIndex == 0) {
                refreshLiveCoreLogs()
            }
        }
    }

    val sourceTabs = listOf(
        SentinelTabItem("traffic", string("logs_tab_traffic"), "logs.tab.traffic"),
        SentinelTabItem("xray", string("logs_tab_xray"), "logs.tab.xray")
    )

    SentinelBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
            Text(
                text = if (isObsidian) string("logs_title") else string("logs_title").uppercase(),
                style = if (isObsidian) SentinelTheme.typography.display else SentinelTheme.typography.headline,
                color = if (isObsidian) c.textPrimary else c.primary,
                fontFamily = if (isObsidian) SentinelTheme.typography.display.fontFamily else FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = string("logs_subtitle"),
                fontSize = 11.sp,
                color = c.textMuted
            )
            Spacer(modifier = Modifier.height(14.dp))

            SentinelSegmentedTabs(
                tabs = sourceTabs,
                selectedIndex = selectedSourceIdx,
                onSelect = { selectedSourceIdx = it },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (selectedLogSource == "traffic") {
                LogsSelectorTriggers(
                    showSessionSelector = showSessionSelector,
                    selectedSessionName = selectedSessionName,
                    onSessionClick = { showSessionSelector = true },
                    showAppSelector = showAppSelector,
                    selectedAppName = selectedAppName,
                    onAppClick = { showAppSelector = true }
                )

                LogsActionControls(
                    filterSensitiveOnly = filterSensitiveOnly,
                    onFilterSensitiveChanged = { isChecked ->
                        filterSensitiveOnly = isChecked
                        TrafficLogsUiPrefs.saveFilterSensitiveOnly(context, isChecked)
                    },
                    onExportClick = {
                        LogExporter.exportAllLogs(
                            context = context,
                            selectedAppPackage = selectedAppPackage,
                            filterSensitiveOnly = filterSensitiveOnly,
                            selectedSessionIndex = selectedSessionIndex,
                            currentSessionLogs = logsList.map { it.line }
                        )
                    },
                    onClearClick = {
                        LogManager.clearLogs(context)
                        SentinelCore.clearLogs()
                        coreStats = SentinelCore.getLogStats()
                        logsList.clear()
                        selectedAppPackage = "all"
                        selectedAppName = allAppsText
                        selectedSessionIndex = 0
                        selectedSessionName = activeSessionText
                        TrafficLogsUiPrefs.resetFilters(context, allAppsText)
                        filterSensitiveOnly = false
                    }
                )
            } else {
                LogsActionControls(
                    filterSensitiveOnly = false,
                    onFilterSensitiveChanged = {},
                    onExportClick = { LogExporter.exportXrayLogs(context, xrayLogsList.toList()) },
                    onClearClick = {
                        XrayProcessManager.clearXrayLogs(context)
                        xrayLogsList.clear()
                    }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            TrafficLogsConsoleCard(
                selectedLogSource = selectedLogSource,
                filteredLogs = filteredLogs,
                xrayLogsList = xrayLogsList,
                activePorts = activePorts.value,
                coreStats = coreStats,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            )
        }
    }

    AppSelectorDialog(
        showAppSelector = showAppSelector,
        activeSelectorApps = activeSelectorApps,
        selectedAppPackage = selectedAppPackage,
        allAppsText = allAppsText,
        logsList = logsList,
        logCounts = logCounts,
        onDismissRequest = { showAppSelector = false },
        onAppSelected = { pkg, name ->
            selectedAppPackage = pkg
            selectedAppName = name
            TrafficLogsUiPrefs.saveSelectedApp(context, pkg, name)
            showAppSelector = false
        }
    )

    SessionSelectorDialog(
        showSessionSelector = showSessionSelector,
        sessionHistoryList = sessionHistoryList,
        selectedSessionIndex = selectedSessionIndex,
        onDismissRequest = { showSessionSelector = false },
        onSessionSelected = { index, name ->
            selectedSessionIndex = index
            selectedSessionName = name
            showSessionSelector = false
        }
    )
}
