package com.xprox.sentinel.core

import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.core.models.CoreServerProfile
import java.util.UUID

/**
 * Extension mapper from [CoreServerProfile] to app [XrayConfigManager.ServerProfile].
 */
fun CoreServerProfile.toAppProfile(): XrayConfigManager.ServerProfile {
    val profileId = if (this.id.isNotEmpty()) this.id else UUID.randomUUID().toString()
    val rawProto = this.protocol.trim().uppercase()
    val appType = when (rawProto) {
        "HYSTERIA2", "HY2" -> "HYSTERIA2"
        "VLESS" -> "VLESS"
        "VMESS" -> "VMESS"
        "TROJAN" -> "TROJAN"
        "SHADOWSOCKS", "SS" -> "SHADOWSOCKS"
        "SOCKS", "SOCKS5" -> "SOCKS"
        "DIRECT" -> "DIRECT"
        else -> rawProto
    }

    val sec = when {
        this.security.isNotEmpty() -> this.security.lowercase()
        this.publicKey.isNotEmpty() -> "reality"
        this.sni.isNotEmpty() || this.insecure -> "tls"
        else -> "none"
    }

    return XrayConfigManager.ServerProfile(
        id = profileId,
        name = if (this.name.isNotEmpty()) this.name else "Server $address:$port",
        address = this.address,
        port = this.port,
        type = appType,
        uuid = when {
            this.uuid.isNotEmpty() -> this.uuid
            this.username.isNotEmpty() -> this.username
            else -> this.password
        },
        username = this.username,
        password = this.password,
        path = when {
            this.path.isNotEmpty() -> this.path
            this.username.isNotEmpty() && this.password.isNotEmpty() -> this.password
            this.cipher.isNotEmpty() -> this.cipher
            else -> ""
        },
        security = sec,
        sni = this.sni,
        pbk = this.publicKey,
        sid = this.shortId,
        fp = if (this.fingerprint.isNotEmpty()) this.fingerprint else "chrome",
        network = if (this.transport.isNotEmpty()) this.transport else "tcp",
        flow = this.flow,
        encryption = this.encryption,
        spx = this.spiderX,
        host = this.host,
        allowInsecure = this.insecure,
        alpn = this.alpn.joinToString(","),
        headerType = this.headerType,
        xhttpMode = this.xhttpMode,
        multiMode = this.multiMode,
        pinnedPeerCertSha256 = this.pinnedPeerCertSha256,
        serviceName = this.serviceName,
        obfsType = this.obfsType,
        obfsPassword = this.obfsPassword,
        portHopping = this.portHopping,
        bandwidthUp = this.bandwidthUp,
        bandwidthDown = this.bandwidthDown,
        udpRelayMode = this.udpRelayMode,
        fullJsonConfig = this.rawJsonConfig ?: ""
    )
}

/**
 * Extension mapper from app [XrayConfigManager.ServerProfile] to [CoreServerProfile].
 */
fun XrayConfigManager.ServerProfile.toCoreProfile(): CoreServerProfile {
    val proto = when (this.type.uppercase()) {
        "HYSTERIA2", "HY2" -> "hysteria2"
        "VLESS" -> "vless"
        "VMESS" -> "vmess"
        "TROJAN" -> "trojan"
        "SHADOWSOCKS", "SS" -> "shadowsocks"
        "SOCKS", "SOCKS5" -> "socks"
        "DIRECT" -> "direct"
        else -> this.type.lowercase()
    }

    val isReality = this.security.equals("reality", ignoreCase = true) || this.pbk.isNotEmpty()
    val isTls = isReality || this.security.equals("tls", ignoreCase = true) || this.sni.isNotEmpty() || this.allowInsecure

    val sec = when {
        isReality -> "reality"
        isTls -> "tls"
        else -> this.security.lowercase()
    }

    val alpnList = if (this.alpn.isNotEmpty()) {
        this.alpn.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    } else emptyList()

    val hy2LegacySplit = proto == "hysteria2" &&
        this.username.isEmpty() && this.password.isEmpty() &&
        this.uuid.isNotEmpty() && this.path.isNotEmpty()
    val effectiveUsername = if (hy2LegacySplit) this.uuid else this.username
    val effectivePassword = when {
        hy2LegacySplit -> this.path
        this.password.isNotEmpty() -> this.password
        proto != "vless" && proto != "vmess" -> this.uuid
        else -> ""
    }

    return CoreServerProfile(
        id = this.id,
        name = this.name,
        protocol = proto,
        address = this.address,
        port = this.port,
        transport = if (this.network.isNotEmpty()) this.network.lowercase() else "tcp",
        security = sec,
        uuid = if (proto == "vless" || proto == "vmess") this.uuid else "",
        password = effectivePassword,
        username = effectiveUsername,
        sni = this.sni,
        alpn = alpnList,
        fingerprint = if (this.fp.isNotEmpty()) this.fp else "chrome",
        insecure = this.allowInsecure,
        publicKey = this.pbk,
        shortId = this.sid,
        spiderX = this.spx,
        flow = this.flow,
        encryption = if (this.encryption.isNotEmpty()) this.encryption else "none",
        path = this.path,
        host = this.host,
        serviceName = if (this.serviceName.isNotEmpty()) this.serviceName else this.path,
        cipher = if (proto == "shadowsocks") this.path else "",
        headerType = this.headerType,
        xhttpMode = this.xhttpMode,
        multiMode = this.multiMode,
        pinnedPeerCertSha256 = this.pinnedPeerCertSha256,
        bandwidthUp = this.bandwidthUp,
        bandwidthDown = this.bandwidthDown,
        obfsType = this.obfsType,
        obfsPassword = this.obfsPassword,
        portHopping = this.portHopping,
        udpRelayMode = this.udpRelayMode,
        rawJsonConfig = if (this.fullJsonConfig.isNotEmpty()) this.fullJsonConfig else null
    )
}
