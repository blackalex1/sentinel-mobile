package com.xprox.sentinel.config.model

data class RoutingTableRule(
    val id: String,
    val name: String,
    val conditions: String,
    var action: String, // BLOCKED, DIRECT, VPN
    var enabled: Boolean
)
