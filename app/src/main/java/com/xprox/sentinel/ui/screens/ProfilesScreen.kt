package com.xprox.sentinel.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xprox.sentinel.data.string
import com.xprox.sentinel.ui.designsystem.components.SentinelBackground
import com.xprox.sentinel.ui.designsystem.components.SentinelSegmentedTabs
import com.xprox.sentinel.ui.designsystem.components.SentinelTabItem
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme
import com.xprox.sentinel.ui.designsystem.tokens.SentinelSurfaceStyle
import com.xprox.sentinel.ui.screens.profiles.AppRoutingPanel
import com.xprox.sentinel.ui.screens.profiles.NetworkRoutingPanel
import com.xprox.sentinel.ui.screens.profiles.RoutingViewModel
import com.xprox.sentinel.ui.screens.profiles.SmartRoutingPanel

@Composable
fun ProfilesScreen(
    routingViewModel: RoutingViewModel = viewModel()
) {
    val c = SentinelTheme.colors
    val context = LocalContext.current

    val activeSubTab by routingViewModel.activeSubTab.collectAsState()
    val installedApps by routingViewModel.installedApps.collectAsState()
    val filteredApps by routingViewModel.filteredApps.collectAsState()
    val searchQuery by routingViewModel.searchQuery.collectAsState()
    val customDirectRules by routingViewModel.customDirectRules.collectAsState()
    val customProxyRules by routingViewModel.customProxyRules.collectAsState()
    val customBlockRules by routingViewModel.customBlockRules.collectAsState()
    val geoIpRules by routingViewModel.geoIpRules.collectAsState()
    val geoSiteRules by routingViewModel.geoSiteRules.collectAsState()
    val corePresets by routingViewModel.corePresets.collectAsState()
    val presetStates by routingViewModel.presetStates.collectAsState()
    val tableRules by routingViewModel.tableRules.collectAsState()

    val tabs = listOf(
        SentinelTabItem("smart", string("routing_tab_smart"), "profiles.tab.smart"),
        SentinelTabItem("apps", string("routing_tab_apps"), "profiles.tab.apps"),
        SentinelTabItem("custom", string("routing_tab_custom"), "profiles.tab.custom")
    )

    SentinelBackground(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            val isObsidian = SentinelTheme.surface.style == SentinelSurfaceStyle.ObsidianGlass
            Text(
                text = string("profiles_title"),
                style = SentinelTheme.typography.display,
                color = c.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = string("profiles_subtitle"),
                fontSize = 12.sp,
                color = if (isObsidian) c.textMuted else c.textMuted
            )

            Spacer(modifier = Modifier.height(16.dp))

            SentinelSegmentedTabs(
                tabs = tabs,
                selectedIndex = activeSubTab,
                onSelect = routingViewModel::setActiveSubTab,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
            )

            when (activeSubTab) {
                0 -> SmartRoutingPanel(
                    context = context,
                    corePresets = corePresets,
                    presetStates = presetStates,
                    onPresetCheckedChange = routingViewModel::setPresetChecked,
                    onPresetActionSelect = routingViewModel::setPresetAction,
                    onConfigChanged = routingViewModel::reloadVpnConfig
                )
                1 -> AppRoutingPanel(
                    context = context,
                    installedApps = installedApps,
                    filteredApps = filteredApps,
                    searchQuery = searchQuery,
                    onSearchQueryChange = routingViewModel::setSearchQuery
                )
                2 -> NetworkRoutingPanel(
                    context = context,
                    tableRules = tableRules,
                    onTableRulesChanged = routingViewModel::updateTableRules,
                    customDirectRules = customDirectRules,
                    customProxyRules = customProxyRules,
                    customBlockRules = customBlockRules,
                    geoIpRules = geoIpRules,
                    geoSiteRules = geoSiteRules,
                    onAddCustomRule = routingViewModel::addCustomRule,
                    onRemoveCustomRule = routingViewModel::removeCustomRule,
                    onGeoIpRuleToggle = routingViewModel::toggleGeoIpRule,
                    onGeoSiteRuleToggle = routingViewModel::toggleGeoSiteRule,
                    onGeoIpRuleRemove = { routingViewModel.toggleGeoIpRule(it, false) },
                    onGeoSiteRuleRemove = { routingViewModel.toggleGeoSiteRule(it, false) }
                )
            }
        }
    }
}
