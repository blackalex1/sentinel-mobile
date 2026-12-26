package com.xprox.sentinel.ui.screens.settings.cards.configviewer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.core.content.FileProvider
import com.xprox.sentinel.config.XrayConfigManager
import com.xprox.sentinel.config.persistence.XrayProfilePersistence
import com.xprox.sentinel.service.xray.XrayProcessManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ConfigViewerDiskState(
    val isLiveConfig: Boolean = false,
    val isChainMode: Boolean = false,
    val hop1Json: String = "",
    val hop2Json: String = "",
    val hop1FileSize: Long = 0L,
    val hop2FileSize: Long = 0L,
    val hop1LastModified: Long? = null,
    val hop2LastModified: Long? = null,
    val errorMessage: String? = null
)

class ConfigViewerActions(
    val exportCurrentToFile: () -> Unit,
    val exportAllToZip: () -> Unit,
    val exportCombinedBundle: () -> Unit,
    val shareCurrentFile: () -> Unit,
    val shareBothFiles: () -> Unit,
    val copyToClipboard: () -> Unit
)

suspend fun readConfigViewerDiskState(
    context: Context,
    isVpnActive: Boolean
): ConfigViewerDiskState = withContext(Dispatchers.IO) {
    try {
        val isRunningNow = XrayProcessManager.isProcessRunning() || isVpnActive
        if (!isRunningNow) {
            val isChainPreview = XrayProfilePersistence.loadChainEnabled(context) &&
                XrayProfilePersistence.resolveChainProfiles(context).size >= 2
            val (mainPreview, mainErr) = XrayConfigManager.buildPreviewConfigJson(context)
            val (entryPreview, entryErr) = if (isChainPreview) {
                XrayConfigManager.buildPreviewEntryGatewayJson(context)
            } else {
                "" to null
            }
            if (mainPreview.isNotBlank()) {
                return@withContext ConfigViewerDiskState(
                    isLiveConfig = false,
                    isChainMode = isChainPreview && entryPreview.isNotBlank(),
                    hop1Json = entryPreview,
                    hop2Json = mainPreview,
                    hop1FileSize = entryPreview.toByteArray(Charsets.UTF_8).size.toLong(),
                    hop2FileSize = mainPreview.toByteArray(Charsets.UTF_8).size.toLong(),
                    hop1LastModified = System.currentTimeMillis(),
                    hop2LastModified = System.currentTimeMillis(),
                    errorMessage = entryErr ?: mainErr
                )
            }
        }

        val entryFile = XrayConfigManager.getEntryConfigFile(context)
        val activeFile = XrayConfigManager.getActiveConfigFile(context)

        val hasEntryFile = entryFile.exists() && entryFile.length() > 0
        val hasActiveFile = activeFile.exists() && activeFile.length() > 0

        var hop1Json = ""
        var hop1Size = 0L
        var hop1Modified: Long? = null
        if (hasEntryFile) {
            try {
                hop1Json = entryFile.readText(Charsets.UTF_8)
                hop1Size = entryFile.length()
                hop1Modified = entryFile.lastModified()
            } catch (e: Exception) {
                Log.e("ConfigJsonViewer", "Error reading entry config: ${e.message}")
            }
        }

        var hop2Json = ""
        var hop2Size = 0L
        var hop2Modified: Long? = null
        if (hasActiveFile) {
            try {
                hop2Json = activeFile.readText(Charsets.UTF_8)
                hop2Size = activeFile.length()
                hop2Modified = activeFile.lastModified()
            } catch (e: Exception) {
                Log.e("ConfigJsonViewer", "Error reading active config: ${e.message}")
            }
        }

        ConfigViewerDiskState(
            isLiveConfig = isRunningNow,
            isChainMode = hasEntryFile,
            hop1Json = hop1Json,
            hop2Json = hop2Json,
            hop1FileSize = hop1Size,
            hop2FileSize = hop2Size,
            hop1LastModified = hop1Modified,
            hop2LastModified = hop2Modified,
            errorMessage = null
        )
    } catch (e: Exception) {
        ConfigViewerDiskState(
            errorMessage = e.message ?: "Failed to read configuration files from disk"
        )
    }
}

private suspend fun showToastOnMain(context: Context, message: String, longDuration: Boolean = false) {
    withContext(Dispatchers.Main) {
        Toast.makeText(
            context,
            message,
            if (longDuration) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
        ).show()
    }
}

private fun buildCombinedBundleJson(hop1Json: String, hop2Json: String): String {
    val bundleObj = JSONObject().apply {
        put("bundle_type", "sentinel_cascade_configuration")
        put("version", 1)
        put("exported_at", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
        put("hop_count", 2)

        if (hop1Json.isNotEmpty()) {
            try {
                put("hop_1_entry_gateway", JSONObject(hop1Json))
            } catch (_: Exception) {
                put("hop_1_entry_gateway_raw", hop1Json)
            }
        }

        if (hop2Json.isNotEmpty()) {
            try {
                put("hop_2_main_vpn", JSONObject(hop2Json))
            } catch (_: Exception) {
                put("hop_2_main_vpn_raw", hop2Json)
            }
        }
    }
    return bundleObj.toString(2)
}

@Composable
fun rememberConfigViewerActions(
    context: Context,
    coroutineScope: CoroutineScope,
    isRu: Boolean,
    currentJson: String,
    currentFileName: String,
    hop1JsonContent: String,
    hop2JsonContent: String,
    hop1FileSize: Long,
    hop2FileSize: Long
): ConfigViewerActions {
    val createSingleDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch(Dispatchers.IO) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(currentJson.toByteArray(Charsets.UTF_8))
                    os.flush()
                }
                showToastOnMain(
                    context,
                    if (isRu) "Файл $currentFileName успешно сохранен!" else "File $currentFileName saved successfully!"
                )
            } catch (e: Exception) {
                showToastOnMain(
                    context,
                    (if (isRu) "Ошибка сохранения: " else "Save error: ") + e.message,
                    longDuration = true
                )
            }
        }
    }

    val createZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch(Dispatchers.IO) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    ZipOutputStream(BufferedOutputStream(os)).use { zip ->
                        if (hop1JsonContent.isNotEmpty()) {
                            zip.putNextEntry(ZipEntry("01_entry_gateway_config.json"))
                            zip.write(hop1JsonContent.toByteArray(Charsets.UTF_8))
                            zip.closeEntry()
                        }
                        if (hop2JsonContent.isNotEmpty()) {
                            zip.putNextEntry(ZipEntry("02_main_vpn_config.json"))
                            zip.write(hop2JsonContent.toByteArray(Charsets.UTF_8))
                            zip.closeEntry()
                        }
                        val manifest = JSONObject().apply {
                            put("cascade_tunnel", true)
                            put("hop_count", 2)
                            put("exported_at", SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date()))
                            put("hop_1", JSONObject().apply {
                                put("filename", "01_entry_gateway_config.json")
                                put("role", "Entry Gateway / Subscription Balancer & Local SOCKS5")
                                put("bytes", hop1FileSize)
                            })
                            put("hop_2", JSONObject().apply {
                                put("filename", "02_main_vpn_config.json")
                                put("role", "Main VPN / TUN Interface, DNS, Split Rules & Exit Route")
                                put("bytes", hop2FileSize)
                            })
                        }
                        zip.putNextEntry(ZipEntry("cascade_manifest.json"))
                        zip.write(manifest.toString(2).toByteArray(Charsets.UTF_8))
                        zip.closeEntry()
                    }
                }
                showToastOnMain(
                    context,
                    if (isRu) "Все конфигурации каскада успешно сохранены в ZIP!" else "All cascade configs saved to ZIP!"
                )
            } catch (e: Exception) {
                showToastOnMain(
                    context,
                    (if (isRu) "Ошибка сохранения архива: " else "ZIP export error: ") + e.message,
                    longDuration = true
                )
            }
        }
    }

    val createBundleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val bundleText = buildCombinedBundleJson(hop1JsonContent, hop2JsonContent)
                context.contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(bundleText.toByteArray(Charsets.UTF_8))
                    os.flush()
                }
                showToastOnMain(
                    context,
                    if (isRu) "Объединенный JSON каскада успешно сохранен!" else "Combined cascade JSON saved successfully!"
                )
            } catch (e: Exception) {
                showToastOnMain(
                    context,
                    (if (isRu) "Ошибка сохранения JSON: " else "JSON export error: ") + e.message,
                    longDuration = true
                )
            }
        }
    }

    return remember(
        context,
        isRu,
        currentJson,
        currentFileName,
        hop1JsonContent,
        hop2JsonContent
    ) {
        ConfigViewerActions(
            exportCurrentToFile = {
                if (currentJson.isNotEmpty()) {
                    try {
                        createSingleDocLauncher.launch(currentFileName)
                    } catch (e: Exception) {
                        Toast.makeText(context, "File picker error: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, if (isRu) "Конфигурация пуста" else "Config is empty", Toast.LENGTH_SHORT).show()
                }
            },
            exportAllToZip = {
                if (hop1JsonContent.isNotEmpty() || hop2JsonContent.isNotEmpty()) {
                    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    try {
                        createZipLauncher.launch("sentinel_cascade_configs_$timestamp.zip")
                    } catch (e: Exception) {
                        Toast.makeText(context, "ZIP picker error: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, if (isRu) "Конфигурации еще не загружены" else "Configs not loaded", Toast.LENGTH_SHORT).show()
                }
            },
            exportCombinedBundle = {
                if (hop1JsonContent.isNotEmpty() || hop2JsonContent.isNotEmpty()) {
                    val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                    try {
                        createBundleLauncher.launch("sentinel_cascade_bundle_$timestamp.json")
                    } catch (e: Exception) {
                        Toast.makeText(context, "Bundle picker error: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, if (isRu) "Конфигурации еще не загружены" else "Configs not loaded", Toast.LENGTH_SHORT).show()
                }
            },
            shareCurrentFile = {
                if (currentJson.isNotEmpty()) {
                    coroutineScope.launch(Dispatchers.IO) {
                        try {
                            val exportDir = File(context.cacheDir, "config_exports").apply { mkdirs() }
                            val exportFile = File(exportDir, currentFileName)
                            exportFile.writeText(currentJson, Charsets.UTF_8)
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", exportFile)
                            withContext(Dispatchers.Main) {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "application/json"
                                    putExtra(Intent.EXTRA_STREAM, uri)
                                    putExtra(Intent.EXTRA_SUBJECT, currentFileName)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(
                                    Intent.createChooser(
                                        intent,
                                        if (isRu) "Поделиться файлом $currentFileName" else "Share $currentFileName"
                                    )
                                )
                            }
                        } catch (e: Exception) {
                            showToastOnMain(context, "Share error: ${e.message}")
                        }
                    }
                }
            },
            shareBothFiles = {
                if (hop1JsonContent.isNotEmpty() && hop2JsonContent.isNotEmpty()) {
                    coroutineScope.launch(Dispatchers.IO) {
                        try {
                            val exportDir = File(context.cacheDir, "config_exports").apply { mkdirs() }
                            val file1 = File(exportDir, "01_entry_xray_config.json").apply { writeText(hop1JsonContent, Charsets.UTF_8) }
                            val file2 = File(exportDir, "02_secure_xray_config.json").apply { writeText(hop2JsonContent, Charsets.UTF_8) }
                            val uri1 = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file1)
                            val uri2 = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file2)
                            withContext(Dispatchers.Main) {
                                val intent = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                                    type = "application/json"
                                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(uri1, uri2))
                                    putExtra(Intent.EXTRA_SUBJECT, "sentinel_cascade_configs.json")
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                context.startActivity(
                                    Intent.createChooser(
                                        intent,
                                        if (isRu) "Поделиться всеми конфигурациями каскада" else "Share all cascade configurations"
                                    )
                                )
                            }
                        } catch (e: Exception) {
                            showToastOnMain(context, "Share error: ${e.message}")
                        }
                    }
                } else {
                    Toast.makeText(context, if (isRu) "Файлы конфигураций еще не загружены" else "Configs not loaded", Toast.LENGTH_SHORT).show()
                }
            },
            copyToClipboard = {
                if (currentJson.isNotEmpty()) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Xray Config JSON", currentJson))
                    Toast.makeText(
                        context,
                        if (isRu) "JSON скопирован в буфер обмена" else "JSON copied to clipboard",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        )
    }
}
