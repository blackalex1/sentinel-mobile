package com.xprox.sentinel.ui.screens.profiles

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.config.AppRoutingPolicy
import com.xprox.sentinel.data.InstalledAppEntry
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.service.vpn.VpnServiceController
import com.xprox.sentinel.ui.designsystem.components.SentinelCard
import com.xprox.sentinel.ui.designsystem.components.SentinelTextField
import com.xprox.sentinel.ui.designsystem.theme.SentinelTheme

private fun String.toAppRouteAction(fallback: AppRouteAction): AppRouteAction {
    return AppRouteAction.entries.firstOrNull { it.name.equals(this, ignoreCase = true) } ?: fallback
}

@Composable
fun AppRoutingPanel(
    context: Context,
    installedApps: List<InstalledAppEntry>,
    filteredApps: List<InstalledAppEntry>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit
) {
    val c = SentinelTheme.colors
    val shapes = SentinelTheme.shapes
    val isRu = LanguageManager.currentLanguage.collectAsState().value.code == "ru"
    val allPackages = remember(installedApps) { installedApps.map { it.packageName } }

    var isBypassMode by remember { mutableStateOf(true) }
    var appActions by remember { mutableStateOf<Map<String, AppRouteAction>>(emptyMap()) }

    fun applyState(state: Pair<Boolean, Map<String, String>>) {
        val (bypass, rawMap) = state
        val defaultAct = if (bypass) AppRouteAction.PROXY else AppRouteAction.DIRECT
        isBypassMode = bypass
        appActions = rawMap.mapValues { (_, v) -> v.toAppRouteAction(defaultAct) }
    }

    LaunchedEffect(allPackages) {
        applyState(AppRoutingPolicy.loadState(context, allPackages))
    }

    fun setAppAction(pkgName: String, action: AppRouteAction) {
        applyState(AppRoutingPolicy.setAppAction(context, pkgName, action.name, allPackages))
        VpnServiceController.reloadConfigIfRunning(context)
    }

    fun setAllAppsAction(targetAction: AppRouteAction) {
        applyState(AppRoutingPolicy.setAllAppsAction(context, targetAction.name, allPackages))
        VpnServiceController.reloadConfigIfRunning(context)
    }

    val defaultAction = if (isBypassMode) AppRouteAction.PROXY else AppRouteAction.DIRECT
    val proxyCount = appActions.values.count { it == AppRouteAction.PROXY }
    val directCount = appActions.values.count { it == AppRouteAction.DIRECT }
    val blockCount = appActions.values.count { it == AppRouteAction.BLOCK }
    val pillShape = RoundedCornerShape(shapes.buttonRadius)

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = if (isRu) "РАЗДЕЛЬНОЕ ТУННЕЛИРОВАНИЕ ПО ПРИЛОЖЕНИЯМ" else "SPLIT TUNNELING BY APPLICATIONS",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = c.primary,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profiles.bypass_switch"),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = if (isBypassMode) c.primary.copy(alpha = 0.22f) else c.bgSurfaceElevated,
                shape = pillShape,
                border = BorderStroke(
                    1.dp,
                    if (isBypassMode) c.primary else c.primary.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .clip(pillShape)
                    .clickable { setAllAppsAction(AppRouteAction.PROXY) }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                ) {
                    Text(
                        text = string("all_apps_proxy"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isBypassMode) c.textPrimary else c.primary,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                color = if (!isBypassMode) c.success.copy(alpha = 0.22f) else c.bgSurfaceElevated,
                shape = pillShape,
                border = BorderStroke(
                    1.dp,
                    if (!isBypassMode) c.success else c.success.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .clip(pillShape)
                    .clickable { setAllAppsAction(AppRouteAction.DIRECT) }
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp)
                ) {
                    Text(
                        text = string("all_apps_direct"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (!isBypassMode) c.textPrimary else c.success,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        val modeLabel = if (isBypassMode) string("bypass_mode") else string("selection_mode")
        val blockSuffix = if (blockCount > 0) " • Block: $blockCount" else ""
        Text(
            text = "$modeLabel • Proxy: $proxyCount • Direct: $directCount$blockSuffix",
            fontSize = 10.sp,
            color = c.textMuted,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        SentinelTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            label = string("search_apps"),
            accentColor = c.secondary,
            useMonospace = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        )

        SentinelCard(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            borderColor = c.primary.copy(alpha = 0.35f),
            contentPadding = PaddingValues(4.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            ) {
                if (installedApps.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = c.secondary)
                        }
                    }
                } else if (filteredApps.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                            Text(text = string("nothing_found"), color = c.textMuted, fontSize = 13.sp)
                        }
                    }
                } else {
                    items(
                        items = filteredApps,
                        key = { it.packageName },
                        contentType = { "app_routing_row" }
                    ) { app ->
                        val action = appActions[app.packageName] ?: defaultAction
                        AppRoutingRow(
                            app = app,
                            action = action,
                            onActionSelect = { selectedAction ->
                                setAppAction(app.packageName, selectedAction)
                            }
                        )
                    }
                }
            }
        }
    }
}
