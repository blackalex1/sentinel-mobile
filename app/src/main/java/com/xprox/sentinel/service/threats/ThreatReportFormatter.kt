package com.xprox.sentinel.service.threats

import android.content.Context
import com.xprox.sentinel.log.LogManager
import com.xprox.sentinel.service.threats.ConnectionRecord
import com.xprox.sentinel.service.threats.ThreatDetectionManager
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date

/**
 * Formats forensic JSON and human-readable text reports from collected package and session telemetry.
 */
internal object ThreatReportFormatter {

    fun collectAppSessionHistory(context: Context, packageName: String): List<String> {
        val allSessionLogs = mutableListOf<String>()
        for (i in 5 downTo 0) {
            try {
                allSessionLogs.addAll(LogManager.readLogs(context, i))
            } catch (_: Exception) {
            }
        }
        return allSessionLogs.filter { it.contains("($packageName)") }
    }

    fun buildJsonReport(
        context: Context,
        snapshot: PackageForensicSnapshot,
        timestampStr: String,
        packageName: String,
        appName: String,
        destinationIp: String,
        port: Int,
        attempts: List<ConnectionRecord>,
        appSessionHistory: List<String>,
        isSystemBypassed: Boolean,
        dateFormat: SimpleDateFormat
    ): JSONObject {
        val threshold = ThreatDetectionManager.THRESHOLD
        return JSONObject().apply {
            put("forensicTimestamp", timestampStr)
            put("appName", appName)
            put("packageName", packageName)
            put("systemUid", snapshot.systemUid)
            put("apkPath", snapshot.apkPath)
            put("version", snapshot.version)
            put("installTime", snapshot.installTime)
            put("lastUpdateTime", snapshot.lastUpdateTime)
            put("installSource", snapshot.installer)
            put("targetSdk", snapshot.targetSdk)
            put("minSdk", snapshot.minSdk)
            put("isSystemApp", snapshot.isSystemApp == "Yes")
            put("isDebuggable", snapshot.isDebuggableApp == "Yes")
            put("isAppEnabled", snapshot.isAppEnabled == "Yes")
            put("sharedUserId", snapshot.sharedUserId)
            put("appCategory", snapshot.appCategoryName)
            put("appFlags", JSONArray(snapshot.appFlagsSummary))
            put("dataDirectory", snapshot.dataDir)
            put("nativeLibraryDirectory", snapshot.nativeLibDir)
            put("applicationClassName", snapshot.appClassName)
            put("certificatesDetails", snapshot.certDetailsJson)
            put("permissionsDetails", JSONArray(snapshot.permissionsList))
            put("componentsDetails", snapshot.componentsJson)
            put("deviceMetadata", ThreatLogBuffer.getDeviceMetadata(context))
            put("triggerProcessMetadata", ThreatPackageInspector.getTriggeringProcessMetadata(context, packageName))
            if (isSystemBypassed) {
                put("triggerReason", "Exceeded $threshold connections per minute limit on audited ports. SYSTEM BYPASS ACTIVE.")
                put("status", "SYSTEM_BYPASS")
            } else {
                put("triggerReason", "Exceeded $threshold connections per minute limit on audited ports")
                put("status", "ISOLATED")
            }
            put("triggerPort", port)
            put("triggerIP", destinationIp)
            put("sessionConnectionHistory", JSONArray(appSessionHistory))
            put("triggerConnectionHistory", attempts.map { "${dateFormat.format(Date(it.timestamp))} -> ${it.destinationIp}:${it.port}" })
        }
    }

    fun buildTextReport(
        snapshot: PackageForensicSnapshot,
        timestampStr: String,
        packageName: String,
        appName: String,
        destinationIp: String,
        port: Int,
        attempts: List<ConnectionRecord>,
        appSessionHistory: List<String>,
        isSystemBypassed: Boolean,
        dateFormat: SimpleDateFormat
    ): String {
        val threshold = ThreatDetectionManager.THRESHOLD
        val appHistoryBuilder = StringBuilder().apply {
            if (appSessionHistory.isNotEmpty()) {
                appSessionHistory.forEach { append(it).append("\n") }
            } else {
                append("Записи сетевой активности в истории сессий отсутствуют.\n")
            }
        }

        val historyBuilder = StringBuilder()
        attempts.forEachIndexed { index, record ->
            val timeStr = dateFormat.format(Date(record.timestamp))
            val isTriggerAttempt = (index == attempts.size - 1)
            val packetDetails =
                "[${record.protocol} (Flags: ${record.tcpFlags}, Seq: ${record.tcpSeq}, Ack: ${record.tcpAck}, Win: ${record.tcpWindow}) Size: ${record.ipLength} bytes, TTL: ${record.ttl}, IPFlags: ${record.ipFlags}]"

            if (isTriggerAttempt) {
                if (isSystemBypassed) {
                    historyBuilder.append("[$timeStr] [WARNING: SUSPICIOUS SYSTEM ACTIVITY (Port ${record.port})] App: $appName ($packageName) -> Dest: ${record.destinationIp}:${record.port} $packetDetails (LIMIT EXCEEDED. SYSTEM BYPASS ACTIVE - NO ISOLATION APPLIED)\n")
                } else {
                    historyBuilder.append("[$timeStr] [ALERT: THREAT TRIGGERED (Port ${record.port})] App: $appName ($packageName) -> Dest: ${record.destinationIp}:${record.port} $packetDetails (LIMIT EXCEEDED. TOTAL NETWORK BLACKHOLE APPLIED)\n")
                }
            } else {
                historyBuilder.append("[$timeStr] [AUDITED CONNECTION (Port ${record.port})] App: $appName ($packageName) -> Dest: ${record.destinationIp}:${record.port} $packetDetails\n")
            }
        }

        val statusStr = if (isSystemBypassed) {
            "ПРОПУЩЕНО (СИСТЕМНЫЙ ПРОЦЕСС ОБХОДА)"
        } else {
            "ТОТАЛЬНЫЙ БЛЕКХОЛИНГ СЕТИ (АКТИВЕН)"
        }

        val warningStr = if (isSystemBypassed) {
            "\n------------------------------------------------------------------\n⚠️ ВНИМАНИЕ: Данное приложение является системно-важным компонентом ОС.\nВ целях предотвращения сбоя работы Android сетевая изоляция была пропущена.\nРекомендуется проверить приложение на предмет компрометации (вируса/трояна).\n------------------------------------------------------------------"
        } else {
            ""
        }

        return """
            ==================================================================
            Sentinel Secure Shield - Сетевая Форензика и Анализ Угроз
            ==================================================================
            Дата Обнаружения: $timestampStr
            Имя Приложения  : $appName
            Имя Пакета      : $packageName
            Системный UID   : ${snapshot.systemUid}
            Версия          : ${snapshot.version}
            Дата Установки  : ${snapshot.installTime}
            Обновлено       : ${snapshot.lastUpdateTime}
            Источник        : ${snapshot.installer}
            Путь к APK      : ${snapshot.apkPath}
            Target / Min SDK: Target SDK ${snapshot.targetSdk} / Min SDK ${snapshot.minSdk}
            Класс Application: ${snapshot.appClassName}
            Общий UID (Shared): ${snapshot.sharedUserId}
            Активно (Enabled): ${snapshot.isAppEnabled}
            Категория Пакета : ${snapshot.appCategoryName}
            Флаги Пакета    : ${if (snapshot.appFlagsSummary.isNotEmpty()) snapshot.appFlagsSummary.joinToString(", ") else "НЕТ"}
            Путь к Данным   : ${snapshot.dataDir}
            Нативные Библио : ${snapshot.nativeLibDir}
            
            ==================================================================
            СЕРТИФИКАТ ПОДПИСИ (X.509 Certificate):
            ${snapshot.certDetailsText}
            
            ==================================================================
            СТАТУС КРИТИЧЕСКИХ РАЗРЕШЕНИЙ (PERMISSION AUDIT):
            ${if (snapshot.permissionsTextList.isNotEmpty()) snapshot.permissionsTextList.joinToString("\n") else "  НЕТ ЗАДЕКЛАРИРОВАННЫХ РАЗРЕШЕНИЙ"}
            * Всего разрешений: ${snapshot.permissionsList.size} (Предоставлено: ${snapshot.grantedCount}, Отклонено: ${snapshot.deniedCount})
            
            ==================================================================
            ДЕКЛАРИРОВАННЫЕ КОМПОНЕНТЫ ПАКЕТА (MANIFEST COMPONENTS):
              - Экранные Формы (Activities): ${snapshot.activitiesCount}
              - Фоновые Службы (Services)   : ${snapshot.servicesCount}
              - Приемники Событий (Receivers): ${snapshot.receiversCount}
              - Провайдеры Данных (Providers): ${snapshot.providersCount}
            ------------------------------------------------------------------
            ПРИЧИНА ИЗОЛЯЦИИ: Превышен лимит запросов в минуту ($threshold за 60с)
            Первичный триггер: Соединение на Порт $port ($destinationIp:$port)
            Статус Изоляции  : $statusStr$warningStr
            ==================================================================
            ИСТОРИЯ СЕТЕВОЙ АКТИВНОСТИ В ТЕКУЩЕЙ И ПРЕДЫДУЩИХ СЕССИЯХ:
            
            $appHistoryBuilder
            ==================================================================
            ХРОНОЛОГИЯ СРАБАТЫВАНИЯ ТРИГГЕРА (ПОСЛЕДНИЕ 60С):
            
            $historyBuilder
        """.trimIndent()
    }
}
