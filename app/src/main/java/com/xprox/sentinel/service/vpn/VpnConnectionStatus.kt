package com.xprox.sentinel.service.vpn
/**
 * Fine-grained lifecycle phases for VPN / Multi-Hop session setup.
 * Exposed via [VpnManagerService.connectionStatusFlow] so the UI can display
 * live stage progress (instead of appearing "Disconnected" during Multi-Hop Stage 1 probing).
 */
enum class VpnPhase {
    DISCONNECTED,
    PREPARING,
    VERIFYING_ENTRY,
    STARTING_EXIT,
    CONNECTED,
    ERROR;

    val isConnecting: Boolean
        get() = this == PREPARING || this == VERIFYING_ENTRY || this == STARTING_EXIT
}

data class VpnConnectionStatus(
    val phase: VpnPhase = VpnPhase.DISCONNECTED,
    val isMultiHop: Boolean = false,
    val stageNumber: Int = 0,
    val totalStages: Int = 1,
    val probeAttempt: Int = 0,
    val elapsedMs: Long = 0L,
    val targetHost: String = "",
    val detail: String = "",
    val errorMessage: String = ""
) {
    /**
     * Compact user-facing subtitle describing current progress or failure reason.
     */
    fun formatStageDetail(isRu: Boolean): String {
        return when (phase) {
            VpnPhase.DISCONNECTED -> ""
            VpnPhase.PREPARING -> if (isRu) {
                if (isMultiHop) "Подготовка конфигурации мультихоп-моста..." else "Подготовка конфигурации..."
            } else {
                if (isMultiHop) "Preparing Multi-Hop bridge configuration..." else "Preparing configuration..."
            }
            VpnPhase.VERIFYING_ENTRY -> {
                val sec = String.format(java.util.Locale.US, "%.1f", elapsedMs / 1000.0)
                val attemptPart = if (probeAttempt > 0) {
                    if (isRu) "попытка #$probeAttempt" else "probe #$probeAttempt"
                } else {
                    if (isRu) "запуск ядра" else "starting gateway"
                }
                val hostPart = if (targetHost.isNotEmpty()) " ($targetHost)" else ""
                if (isRu) {
                    "Входной узел (DIRECT): $attemptPart$hostPart • ${sec}с"
                } else {
                    "Entry node (DIRECT): $attemptPart$hostPart • ${sec}s"
                }
            }
            VpnPhase.STARTING_EXIT -> if (isMultiHop) {
                if (isRu) {
                    "Вход готов → запуск TUN и выходного сервера..."
                } else {
                    "Entry verified → starting TUN & exit node..."
                }
            } else {
                if (isRu) "Создание TUN и запуск Xray-ядра..." else "Creating TUN & starting Xray core..."
            }
            VpnPhase.CONNECTED -> if (isMultiHop) {
                if (isRu) "Мост активен: вход в DIRECT, выход через мост" else "Bridge active: entry DIRECT, exit tunneled"
            } else ""
            VpnPhase.ERROR -> errorMessage.ifBlank { detail }
        }
    }
}
