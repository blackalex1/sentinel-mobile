package com.xprox.sentinel.ui.screens

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.log.LogManager
import com.xprox.sentinel.service.XrayProcessManager
import com.xprox.sentinel.theme.CardBorder
import com.xprox.sentinel.theme.DarkCardElevated
import com.xprox.sentinel.theme.ElectricViolet
import com.xprox.sentinel.theme.TextGray
import com.xprox.sentinel.theme.TextWhite
import com.xprox.sentinel.ui.components.CosmicBackground
import com.xprox.sentinel.ui.screens.trafficlogs.AppSelectorDialog
import com.xprox.sentinel.ui.screens.trafficlogs.LogsActionControls
import com.xprox.sentinel.ui.screens.trafficlogs.LogsSelectorTriggers
import com.xprox.sentinel.ui.screens.trafficlogs.SessionSelectorDialog
import com.xprox.sentinel.ui.screens.trafficlogs.TrafficLogsConsoleCard
import com.xprox.sentinel.ui.screens.trafficlogs.exportAllLogs
import com.xprox.sentinel.ui.screens.trafficlogs.exportXrayLogs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Collections

@Composable
fun TrafficLogsScreen() {
    val context = LocalContext.current
    val sharedPrefs = remember { context.getSharedPreferences("sentinel_ui_prefs", Context.MODE_PRIVATE) }
    var filterSensitiveOnly by remember {
        mutableStateOf(sharedPrefs.getBoolean("filter_sensitive_only", false))
    }

    val allAppsText = string("all_apps")
    val activeSessionText = string("active_session_name")

    var selectedAppPackage by remember {
        mutableStateOf(sharedPrefs.getString("selected_app_pkg", "all") ?: "all")
    }
    var selectedAppName by remember { mutableStateOf("") }
    var showAppSelector by remember { mutableStateOf(false) }

    var selectedSessionIndex by remember { mutableStateOf(0) }
    var selectedSessionName by remember { mutableStateOf("") }
    var showSessionSelector by remember { mutableStateOf(false) }
    var sessionHistoryList by remember { mutableStateOf<List<LogManager.SessionInfo>>(emptyList()) }
    var installedApps by remember { mutableStateOf<List<AppSelectorItem>>(emptyList()) }

    LaunchedEffect(selectedAppPackage, allAppsText) {
        selectedAppName = if (selectedAppPackage == "all") {
            allAppsText
        } else {
            (sharedPrefs.getString("selected_app_name", "") ?: "").ifEmpty { allAppsText }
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
    var selectedLogSource by remember { mutableStateOf("traffic") }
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
        }
    }

    val activeSelectorApps = remember(logsList, installedApps) {
        val activePkgsInLogs = logsList.map { it.packageName }.toSet()
        installedApps.filter { activePkgsInLogs.contains(it.packageName) }
    }

    val logCounts = remember(logsList) { logsList.groupingBy { it.packageName }.eachCount() }
    val currentViewLogs = if (selectedSessionIndex == 0) logsList else historicalLogsState

    val filteredLogs = remember(currentViewLogs, selectedAppPackage, filterSensitiveOnly) {
        currentViewLogs.filter { log ->
            val matchesApp = if (selectedAppPackage == "all") true else log.packageName == selectedAppPackage
            val matchesSensitive = if (filterSensitiveOnly) log.isSensitive else true
            matchesApp && matchesSensitive
        }
    }

    val activePorts = remember { mutableStateOf(emptySet<Int>()) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            activePorts.value = LogManager.loadActivePorts(context)
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val activePortsSet = LogManager.loadActivePorts(context)
            val tempBuffer = Collections.synchronizedList(mutableListOf<VisualLogEntry>())

            launch {
                LogManager.logFlow.collect { entry ->
                    tempBuffer.add(formatLiveVisualLogEntry(entry, activePortsSet))
                }
            }

            launch {
                while (isActive) {
                    delay(300)
                    if (tempBuffer.isNotEmpty()) {
                        val batchToFlush = mutableListOf<VisualLogEntry>()
                        synchronized(tempBuffer) {
                            batchToFlush.addAll(tempBuffer)
                            tempBuffer.clear()
                        }
                        logsList.addAll(0, batchToFlush.reversed())
                        if (logsList.size > 1000) {
                            val itemsToRemove = logsList.size - 1000
                            repeat(itemsToRemove) {
                                if (logsList.isNotEmpty()) {
                                    logsList.removeAt(logsList.size - 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    CosmicBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = string("logs_title").uppercase(),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = ElectricViolet,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = string("logs_subtitle"),
                fontSize = 11.sp,
                color = TextGray
            )
            Spacer(modifier = Modifier.height(14.dp))

            LogSourceTabBar(
                selectedLogSource = selectedLogSource,
                onSelectSource = { selectedLogSource = it }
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
                        sharedPrefs.edit().putBoolean("filter_sensitive_only", isChecked).apply()
                    },
                    onExportClick = {
                        exportAllLogs(
                            context = context,
                            selectedAppPackage = selectedAppPackage,
                            filterSensitiveOnly = filterSensitiveOnly,
                            selectedSessionIndex = selectedSessionIndex,
                            currentSessionLogs = logsList.map { it.line }
                        )
                    },
                    onClearClick = {
                        LogManager.clearLogs(context)
                        logsList.clear()
                        selectedAppPackage = "all"
                        selectedAppName = allAppsText
                        selectedSessionIndex = 0
                        selectedSessionName = activeSessionText
                        sharedPrefs.edit()
                            .putString("selected_app_pkg", "all")
                            .putString("selected_app_name", allAppsText)
                            .putBoolean("filter_sensitive_only", false)
                            .apply()
                        filterSensitiveOnly = false
                    }
                )
            } else {
                LogsActionControls(
                    filterSensitiveOnly = false,
                    onFilterSensitiveChanged = {},
                    onExportClick = { exportXrayLogs(context, xrayLogsList.toList()) },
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
            sharedPrefs.edit()
                .putString("selected_app_pkg", pkg)
                .putString("selected_app_name", name)
                .apply()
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

@Composable
private fun LogSourceTabBar(
    selectedLogSource: String,
    onSelectSource: (String) -> Unit
) {
    Surface(
        color = DarkCardElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                "traffic" to string("logs_tab_traffic"),
                "xray" to string("logs_tab_xray")
            ).forEach { (source, label) ->
                val isSelected = selectedLogSource == source
                val tabBg by animateColorAsState(
                    targetValue = if (isSelected) ElectricViolet else Color.Transparent,
                    label = "tabBg"
                )
                val tabTextColor by animateColorAsState(
                    targetValue = if (isSelected) TextWhite else TextGray,
                    label = "tabTextColor"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(2.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(tabBg)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onSelectSource(source) }
                ) {
                    Text(
                        text = label,
                        color = tabTextColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}
