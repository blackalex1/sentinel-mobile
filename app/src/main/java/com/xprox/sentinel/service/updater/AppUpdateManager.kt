package com.xprox.sentinel.service.updater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.SigningInfo
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.xprox.sentinel.core.SentinelCore
import com.xprox.sentinel.core.models.DownloadArtifactRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

object AppUpdateManager {
    private const val TASK_KEY = "sentinel-mobile"
    val CURRENT_VERSION: String = com.xprox.sentinel.BuildConfig.VERSION_NAME

    private val _hasUpdate = MutableStateFlow(false)
    val hasUpdate: StateFlow<Boolean> = _hasUpdate.asStateFlow()

    private val _latestVersion = MutableStateFlow(CURRENT_VERSION)
    val latestVersion: StateFlow<String> = _latestVersion.asStateFlow()

    private val _releaseNotes = MutableStateFlow("")
    val releaseNotes: StateFlow<String> = _releaseNotes.asStateFlow()

    private val _downloadUrl = MutableStateFlow("")
    val downloadUrl: StateFlow<String> = _downloadUrl.asStateFlow()

    private val _isChecking = MutableStateFlow(false)
    val isChecking: StateFlow<Boolean> = _isChecking.asStateFlow()

    private val _isDownloading = MutableStateFlow(false)
    val isDownloading: StateFlow<Boolean> = _isDownloading.asStateFlow()

    private val _downloadProgress = MutableStateFlow(0f)
    val downloadProgress: StateFlow<Float> = _downloadProgress.asStateFlow()

    private val _statusMessage = MutableStateFlow("Проверка обновлений...")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val scope = CoroutineScope(Dispatchers.IO)

    init {
        checkForUpdates()
    }

    fun checkForUpdates(force: Boolean = false) {
        if (_isChecking.value) return
        _isChecking.value = true
        _statusMessage.value = "Проверка обновлений на GitHub..."

        scope.launch {
            try {
                val result = SentinelCore.checkReleaseUpdate(
                    target = TASK_KEY,
                    channel = "stable",
                    currentVersion = CURRENT_VERSION,
                    isInstalled = true,
                    force = force
                )
                if (!result.success) {
                    _statusMessage.value = "Не удалось проверить обновления"
                    return@launch
                }

                val latestEntry = result.releases.firstOrNull()
                val apkUrl = latestEntry?.downloadUrl?.takeIf { it.isNotBlank() }
                    ?: latestEntry?.assets?.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }?.downloadUrl
                    ?: ""
                val cleanLatest = result.latestVersion.trimStart('v', 'V').ifBlank { CURRENT_VERSION }
                val isNewer = result.hasUpdate && SentinelCore.compareVersions(cleanLatest, CURRENT_VERSION).isNewer

                _latestVersion.value = cleanLatest
                _releaseNotes.value = result.changelog
                _downloadUrl.value = apkUrl
                _hasUpdate.value = isNewer
                _statusMessage.value = if (isNewer) "Доступно обновление v$cleanLatest!" else "Установлена актуальная версия"
            } catch (_: Exception) {
                _statusMessage.value = "Ошибка проверки обновлений"
            } finally {
                _isChecking.value = false
            }
        }
    }

    suspend fun downloadAndInstallApk(context: Context, onProgress: ((Float, String) -> Unit)? = null): Boolean {
        val urlString = _downloadUrl.value
        if (urlString.isBlank() || _isDownloading.value) return false

        _isDownloading.value = true
        _downloadProgress.value = 0f
        _statusMessage.value = "Загрузка обновления..."

        return withContext(Dispatchers.IO) {
            try {
                SentinelCore.init(context)
                val cacheDir = context.cacheDir
                val existingApk = File(cacheDir, "sentinel_update.apk")
                if (existingApk.exists()) existingApk.delete()

                val targetTag = "v${_latestVersion.value.trimStart('v', 'V')}"
                val result = coroutineScope {
                    val pollJob = launch {
                        while (isActive) {
                            val snap = SentinelCore.getDownloadProgress(TASK_KEY)
                            if (snap.active || snap.percent > 0) {
                                val prog = (snap.percent.coerceIn(0, 100) / 100f)
                                _downloadProgress.value = prog
                                val sizeStr = if (snap.downloadedBytes > 0L) {
                                    " (${SentinelCore.formatByteSize(snap.downloadedBytes)})"
                                } else ""
                                onProgress?.invoke(prog, "Загрузка: ${snap.percent}%$sizeStr")
                            }
                            delay(120)
                        }
                    }
                    try {
                        SentinelCore.downloadCoreArtifact(
                            DownloadArtifactRequest(
                                target = TASK_KEY,
                                binDir = cacheDir.absolutePath,
                                version = targetTag,
                                downloadUrl = urlString,
                                channel = "stable",
                                taskKey = TASK_KEY
                            )
                        )
                    } finally {
                        pollJob.cancel()
                    }
                }

                if (!result.success) {
                    val errText = result.error ?: result.msg.ifBlank { "Ошибка скачивания APK" }
                    _statusMessage.value = "Ошибка при скачивании: $errText"
                    return@withContext false
                }

                val apkFile = File(result.binPath.ifBlank { File(cacheDir, "sentinel_update.apk").absolutePath })
                if (!apkFile.exists()) {
                    _statusMessage.value = "Файл обновления не найден"
                    return@withContext false
                }

                if (!verifyApkSigningCertificate(context, apkFile)) {
                    runCatching { apkFile.delete() }
                    _statusMessage.value = "Ошибка: подпись APK не совпадает с установленным приложением"
                    onProgress?.invoke(0f, "Неверная подпись APK")
                    return@withContext false
                }

                _downloadProgress.value = 1f
                _statusMessage.value = "Запуск установщика..."
                onProgress?.invoke(1f, "Запуск установщика...")

                withContext(Dispatchers.Main) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        if (!context.packageManager.canRequestPackageInstalls()) {
                            val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                                data = android.net.Uri.parse("package:${context.packageName}")
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(permIntent)
                            return@withContext
                        }
                    }

                    val apkUri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        apkFile
                    )

                    val installIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(apkUri, "application/vnd.android.package-archive")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(installIntent)
                }
                true
            } catch (e: Exception) {
                _statusMessage.value = "Ошибка при скачивании: ${e.message}"
                false
            } finally {
                _isDownloading.value = false
            }
        }
    }

    private fun verifyApkSigningCertificate(context: Context, apkFile: File): Boolean {
        return try {
            val pm = context.packageManager
            val flags = PackageManager.GET_SIGNING_CERTIFICATES
            val installedInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, flags)
            }
            val archiveInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(flags.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            } ?: return false

            if (archiveInfo.packageName != context.packageName) {
                return false
            }

            val installedDigests = extractSigningCertDigests(installedInfo.signingInfo)
            val candidateDigests = extractSigningCertDigests(archiveInfo.signingInfo)
            signingCertsMatch(installedDigests, candidateDigests)
        } catch (_: Exception) {
            false
        }
    }

    private fun extractSigningCertDigests(signingInfo: SigningInfo?): Set<String> {
        if (signingInfo == null) return emptySet()
        val signatures = signingInfo.apkContentsSigners
            ?: signingInfo.signingCertificateHistory
            ?: return emptySet()
        return signatures.map { sig ->
            sha256Hex(sig.toByteArray())
        }.toSet()
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    internal fun signingCertsMatch(installed: Set<String>, candidate: Set<String>): Boolean {
        return installed.isNotEmpty() && candidate.isNotEmpty() && installed == candidate
    }
}
