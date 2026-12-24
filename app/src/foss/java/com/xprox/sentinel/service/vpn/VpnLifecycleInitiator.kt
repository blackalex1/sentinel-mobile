package com.xprox.sentinel.service.vpn
import android.content.Context

object VpnLifecycleInitiator {
    fun init(context: Context) {
        VpnLifecycleProvider.listener = FossVpnListener()
    }
}
