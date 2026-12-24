package com.xprox.sentinel.config.model

import androidx.compose.runtime.Immutable
import java.util.UUID

@Immutable
data class ServerProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val address: String,
    val port: Int,
    val type: String = "VLESS",
    val uuid: String = "",
    val username: String = "",
    val password: String = "",
    val path: String = "",
    val security: String = "none",
    val sni: String = "",
    val pbk: String = "",
    val sid: String = "",
    val fp: String = "chrome",
    val network: String = "tcp",
    val flow: String = "",
    val encryption: String = "none",
    val spx: String = "",
    val host: String = "",
    val allowInsecure: Boolean = false,
    val alpn: String = "",
    val headerType: String = "",
    val xhttpMode: String = "",
    val multiMode: Boolean = false,
    val pinnedPeerCertSha256: String = "",
    val serviceName: String = "",
    val obfsType: String = "",
    val obfsPassword: String = "",
    val portHopping: String = "",
    val bandwidthUp: String = "",
    val bandwidthDown: String = "",
    val udpRelayMode: String = "",
    val groupId: String? = null,
    val fullJsonConfig: String = ""
)
