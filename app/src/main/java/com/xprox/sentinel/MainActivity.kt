package com.xprox.sentinel

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.xprox.sentinel.data.LanguageManager
import com.xprox.sentinel.ui.designsystem.theme.ThemeManager
import com.xprox.sentinel.ui.designsystem.theme.XProxTheme
import com.xprox.sentinel.ui.navigation.MainNavigation
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
  companion object {
    val showDisconnectConfirmFlow = MutableStateFlow(false)
    private const val PREFS_UI = "sentinel_ui_prefs"
    private const val KEY_NOTIF_PROMPTED = "notif_permission_prompted"
  }

  private val notificationPermissionLauncher =
    registerForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    window.decorView.filterTouchesWhenObscured = true
    LanguageManager.init(applicationContext)
    ThemeManager.init(applicationContext)
    com.xprox.sentinel.core.SentinelCore.init(applicationContext)
    com.xprox.sentinel.service.vpn.VpnLifecycleInitiator.init(applicationContext)
    handleIntent(intent)
    requestNotificationPermissionIfNeeded()

    enableEdgeToEdge()
    setContent {
      XProxTheme { Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { MainNavigation() } }
    }
  }

  private fun requestNotificationPermissionIfNeeded() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
      return
    }
    val prefs = getSharedPreferences(PREFS_UI, Context.MODE_PRIVATE)
    if (!prefs.getBoolean(KEY_NOTIF_PROMPTED, false)) {
      prefs.edit().putBoolean(KEY_NOTIF_PROMPTED, true).apply()
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  override fun onStart() {
    super.onStart()
    com.xprox.sentinel.service.pairing.SentinelPairingCoordinator.acquireFromActivity(applicationContext)
  }

  override fun onStop() {
    com.xprox.sentinel.service.pairing.SentinelPairingCoordinator.releaseFromActivity()
    super.onStop()
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handleIntent(intent)
  }

  private fun handleIntent(intent: Intent?) {
    if (intent?.getBooleanExtra("EXTRA_SHOW_DISCONNECT_CONFIRM", false) == true) {
      showDisconnectConfirmFlow.value = true
    }
  }
}
