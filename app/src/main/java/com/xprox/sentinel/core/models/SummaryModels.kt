package com.xprox.sentinel.core.models

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class CoreSummarySelectOption(
    @SerialName("value") val value: String = "",
    @SerialName("label") val label: String = ""
)

@Serializable
data class CoreSummaryLogControl(
    @SerialName("id") val id: String = "",
    @SerialName("label") val label: String = "",
    @SerialName("field") val field: String = "",
    @SerialName("value") val value: String = "",
    @SerialName("blank_as_console") val blankAsConsole: Boolean? = null,
    @SerialName("options") val options: List<CoreSummarySelectOption> = emptyList()
)

@Serializable
data class CoreSummaryMetaRow(
    @SerialName("label") val label: String = "",
    @SerialName("value") val value: String = ""
)

@Serializable
data class CoreSummaryLoggingSection(
    @SerialName("controls") val controls: List<CoreSummaryLogControl> = emptyList(),
    @SerialName("meta") val meta: List<CoreSummaryMetaRow> = emptyList(),
    @SerialName("json_target") val jsonTarget: String = ""
)

@Serializable
data class CoreSummaryDetailRow(
    @SerialName("label") val label: String = "",
    @SerialName("value") val value: String = "",
    @SerialName("code") val code: Boolean? = null,
    @SerialName("highlight") val highlight: Boolean = false,
    @SerialName("strong") val strong: Boolean = false,
    @SerialName("i18n") val i18n: String = "",
    @SerialName("tone") val tone: String = ""
)

@Serializable
data class CoreSummarySystemCard(
    @SerialName("title") val title: String = "",
    @SerialName("icon") val icon: String = "",
    @SerialName("accent") val accent: String = "",
    @SerialName("rows") val rows: List<CoreSummaryDetailRow> = emptyList(),
    @SerialName("json_target") val jsonTarget: String? = null
)

@Serializable
data class CoreSummaryUserRow(
    @SerialName("name") val name: String = "",
    @SerialName("secret") val secret: String = "",
    @SerialName("extra") val extra: String = ""
)

@Serializable
data class CoreSummaryInbound(
    @SerialName("index") val index: Int = 0,
    @SerialName("protocol") val protocol: String = "",
    @SerialName("listen") val listen: String = "",
    @SerialName("port") val port: JsonElement? = null,
    @SerialName("tag") val tag: String = "",
    @SerialName("security") val security: String = "",
    @SerialName("security_badge") val securityBadge: String = "",
    @SerialName("details") val details: List<CoreSummaryDetailRow> = emptyList(),
    @SerialName("users") val users: List<CoreSummaryUserRow> = emptyList(),
    @SerialName("users_note") val usersNote: String = "",
    @SerialName("users_note_i18n") val usersNoteI18n: String = "",
    @SerialName("json_target") val jsonTarget: String = ""
)

@Serializable
data class CoreSummaryInboundsSection(
    @SerialName("visible") val visible: Boolean = false,
    @SerialName("can_add") val canAdd: Boolean = false,
    @SerialName("can_edit_all") val canEditAll: Boolean = false,
    @SerialName("items") val items: List<CoreSummaryInbound> = emptyList()
)

@Serializable
data class CoreSummaryAuthUsersSection(
    @SerialName("visible") val visible: Boolean = false,
    @SerialName("items") val items: List<CoreSummaryUserRow> = emptyList(),
    @SerialName("json_target") val jsonTarget: String? = null
)

@Serializable
data class CoreSummaryOutbound(
    @SerialName("index") val index: Int = 0,
    @SerialName("protocol") val protocol: String = "",
    @SerialName("tag") val tag: String = "",
    @SerialName("badge") val badge: String = "",
    @SerialName("details") val details: List<CoreSummaryDetailRow> = emptyList(),
    @SerialName("json_target") val jsonTarget: String = ""
)

@Serializable
data class CoreSummaryOutboundsSection(
    @SerialName("visible") val visible: Boolean = false,
    @SerialName("can_add") val canAdd: Boolean = false,
    @SerialName("can_edit_all") val canEditAll: Boolean = false,
    @SerialName("items") val items: List<CoreSummaryOutbound> = emptyList()
)

@Serializable
data class CoreSummaryRuleCondition(
    @SerialName("label") val label: String = "",
    @SerialName("value") val value: String = ""
)

@Serializable
data class CoreSummaryRoutingRule(
    @SerialName("conditions") val conditions: List<CoreSummaryRuleCondition> = emptyList(),
    @SerialName("target") val target: String = "",
    @SerialName("target_badge") val targetBadge: String = ""
)

@Serializable
data class CoreSummaryRoutingSection(
    @SerialName("visible") val visible: Boolean = false,
    @SerialName("json_target") val jsonTarget: String? = null,
    @SerialName("meta") val meta: List<CoreSummaryMetaRow> = emptyList(),
    @SerialName("rules") val rules: List<CoreSummaryRoutingRule> = emptyList()
)

@Serializable
data class CoreConfigSummary(
    @SerialName("core") val core: String = "",
    @SerialName("logging") val logging: CoreSummaryLoggingSection = CoreSummaryLoggingSection(),
    @SerialName("system_cards") val systemCards: List<CoreSummarySystemCard> = emptyList(),
    @SerialName("inbounds") val inbounds: CoreSummaryInboundsSection = CoreSummaryInboundsSection(),
    @SerialName("auth_users") val authUsers: CoreSummaryAuthUsersSection = CoreSummaryAuthUsersSection(),
    @SerialName("outbounds") val outbounds: CoreSummaryOutboundsSection = CoreSummaryOutboundsSection(),
    @SerialName("routing") val routing: CoreSummaryRoutingSection = CoreSummaryRoutingSection(),
    @SerialName("success") val success: Boolean? = null,
    @SerialName("error") val error: String? = null
)
