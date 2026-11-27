package com.xprox.sentinel.ui.screens.profiles

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xprox.sentinel.config.AppRoutingPolicy
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.data.string
import com.xprox.sentinel.service.VpnManagerService
import com.xprox.sentinel.theme.*
import com.xprox.sentinel.ui.components.DoppelrandCard
import com.xprox.sentinel.ui.screens.AppInfo

private fun reloadVpnIfRunning(context: Context) {
    if (VpnManagerService.isRunningFlow.value) {
        val intent = Intent(context, VpnManagerService::class.java).apply {
            action = VpnManagerService.ACTION_RELOAD_CONFIG
        }
        context.startService(intent)
    }
}

private fun String.toAppRouteAction(fallback: AppRouteAction): AppRouteAction {
    return AppRouteAction.values().firstOrNull { it.name.equals(this, ignoreCase = true) } ?: fallback
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoutingPanel(
    context: Context,
    installedApps: List<AppInfo>,
    filteredApps: List<AppInfo>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit
) {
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
        reloadVpnIfRunning(context)
    }

    fun setAllAppsAction(targetAction: AppRouteAction) {
        applyState(AppRoutingPolicy.setAllAppsAction(context, targetAction.name, allPackages))
        reloadVpnIfRunning(context)
    }

    val defaultAction = if (isBypassMode) AppRouteAction.PROXY else AppRouteAction.DIRECT
    val proxyCount = appActions.values.count { it == AppRouteAction.PROXY }
    val directCount = appActions.values.count { it == AppRouteAction.DIRECT }
    val blockCount = appActions.values.count { it == AppRouteAction.BLOCK }

    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = if (isRu) "РАЗДЕЛЬНОЕ ТУННЕЛИРОВАНИЕ ПО ПРИЛОЖЕНИЯМ" else "SPLIT TUNNELING BY APPLICATIONS",
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = ElectricViolet,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 1.sp
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Bulk mode & one-tap buttons: All to Proxy / All to Direct
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = if (isBypassMode) ElectricViolet.copy(alpha = 0.22f) else DarkCardElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (isBypassMode) ElectricViolet else ElectricViolet.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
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
                        color = if (isBypassMode) TextWhite else ElectricViolet,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                color = if (!isBypassMode) SecureGreen.copy(alpha = 0.22f) else DarkCardElevated,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(
                    1.dp,
                    if (!isBypassMode) SecureGreen else SecureGreen.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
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
                        color = if (!isBypassMode) TextWhite else SecureGreen,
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
            color = TextGray,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // Cyber search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text(text = string("search_apps"), color = TextGray, fontSize = 12.sp) },
            singleLine = true,
            textStyle = LocalTextStyle.current.copy(fontSize = 12.sp, color = TextWhite, fontFamily = FontFamily.Monospace),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextWhite,
                unfocusedTextColor = TextWhite,
                focusedBorderColor = CyberCyan,
                unfocusedBorderColor = CardBorder,
                focusedContainerColor = DarkCardElevated,
                unfocusedContainerColor = DarkCardElevated,
                cursorColor = CyberCyan
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            shape = RoundedCornerShape(10.dp)
        )

        // Double-Bezel List Container
        DoppelrandCard(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            borderColor = ElectricViolet.copy(alpha = 0.35f),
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
                            CircularProgressIndicator(color = CyberCyan)
                        }
                    }
                } else if (filteredApps.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                            Text(text = string("nothing_found"), color = TextGray, fontSize = 13.sp)
                        }
                    }
                } else {
                    items(filteredApps, key = { it.packageName }) { app ->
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
