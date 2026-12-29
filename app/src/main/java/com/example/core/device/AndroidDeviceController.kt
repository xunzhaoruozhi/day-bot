package com.example.core.device

import android.Manifest
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.URLEncoder
import java.util.Locale

data class DeviceInfoSnapshot(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val batteryTempC: Float,
    val networkType: String,
    val storageFreeGb: Double,
    val storageTotalGb: Double,
    val ramFreeGb: Double,
    val ramTotalGb: Double,
    val screenResolution: String
) {
    fun toReadableReport(): String = buildString {
        appendLine("设备型号：$manufacturer $model")
        appendLine("系统版本：Android $androidVersion (API $sdkInt)")
        appendLine("屏幕分辨率：$screenResolution")
        appendLine("电池状态：$batteryPercent%${if (isCharging) "（充电中）" else "（未充电）"}，温度 ${String.format(Locale.US, "%.1f", batteryTempC)}°C")
        appendLine("当前网络：$networkType")
        appendLine("内部存储：可用 ${String.format(Locale.US, "%.1f", storageFreeGb)} GB / 共 ${String.format(Locale.US, "%.1f", storageTotalGb)} GB")
        append("运行内存：可用 ${String.format(Locale.US, "%.2f", ramFreeGb)} GB / 共 ${String.format(Locale.US, "%.2f", ramTotalGb)} GB")
    }
}

data class InstalledAppInfo(
    val label: String,
    val packageName: String,
    val versionName: String
)

data class AuthorizedFileEntry(
    val documentId: String,
    val uriString: String,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val isDirectory: Boolean
)

data class DeviceActionResult(
    val success: Boolean,
    val message: String,
    val data: String = ""
)

data class DevicePermissionItem(
    val id: String,
    val title: String,
    val capabilityDesc: String,
    val granted: Boolean,
    val statusLabel: String,
    val grantActionType: String, // RUNTIME | MEDIA_PROJECTION | SAF_TREE | SYSTEM_SETTINGS | BUILTIN
    val permissionName: String = "",
    val complianceNote: String = ""
)

/**
 * Clean-room Android Native Device Controller built strictly on official Android APIs
 * (PackageManager + targeted <queries>, Intent, ClipboardManager, MediaProjection, SAF DocumentsContract,
 * BatteryManager, ConnectivityManager, StatFs, ActivityManager).
 *
 * Fully compliant with Google Play Creator Program rules (no AccessibilityService or NotificationListenerService).
 */
class AndroidDeviceController(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val knownAppAliases: Map<String, Pair<String, String>> = mapOf(
        "拼多多" to ("com.xunmeng.pinduoduo" to "pinduoduo://com.xunmeng.pinduoduo/search_result.html?search_key=%s"),
        "pdd" to ("com.xunmeng.pinduoduo" to "pinduoduo://com.xunmeng.pinduoduo/search_result.html?search_key=%s"),
        "淘宝" to ("com.taobao.taobao" to "taobao://s.taobao.com/search?q=%s"),
        "taobao" to ("com.taobao.taobao" to "taobao://s.taobao.com/search?q=%s"),
        "京东" to ("com.jingdong.app.mall" to "https://so.m.jd.com/ware/search.action?keyword=%s"),
        "jd" to ("com.jingdong.app.mall" to "https://so.m.jd.com/ware/search.action?keyword=%s"),
        "微信" to ("com.tencent.mm" to ""),
        "wechat" to ("com.tencent.mm" to ""),
        "支付宝" to ("com.eg.android.AlipayGphone" to ""),
        "alipay" to ("com.eg.android.AlipayGphone" to ""),
        "飞书" to ("com.ss.android.lark" to ""),
        "feishu" to ("com.ss.android.lark" to ""),
        "美团" to ("com.sankuai.meituan" to ""),
        "b站" to ("tv.danmaku.bili" to "bilibili://search?keyword=%s"),
        "哔哩哔哩" to ("tv.danmaku.bili" to "bilibili://search?keyword=%s"),
        "高德地图" to ("com.autonavi.minimap" to ""),
        "高德" to ("com.autonavi.minimap" to ""),
        "百度地图" to ("com.baidu.BaiduMap" to ""),
        "chrome" to ("com.android.chrome" to "https://www.bing.com/search?q=%s"),
        "浏览器" to ("com.android.chrome" to "https://www.bing.com/search?q=%s")
    )

    fun getDeviceInfo(): DeviceInfoSnapshot {
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0

        val networkType = detectNetworkType()

        val statFs = StatFs(Environment.getDataDirectory().path)
        val totalStorageBytes = statFs.totalBytes
        val availStorageBytes = statFs.availableBytes
        val gbDiv = 1024.0 * 1024.0 * 1024.0

        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val dm = context.resources.displayMetrics
        val resolution = "${dm.widthPixels}x${dm.heightPixels} (${dm.densityDpi}dpi)"

        return DeviceInfoSnapshot(
            manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            model = Build.MODEL ?: "Unknown",
            androidVersion = Build.VERSION.RELEASE ?: "Unknown",
            sdkInt = Build.VERSION.SDK_INT,
            batteryPercent = batteryPct,
            isCharging = isCharging,
            batteryTempC = tempTenths / 10f,
            networkType = networkType,
            storageFreeGb = availStorageBytes / gbDiv,
            storageTotalGb = totalStorageBytes / gbDiv,
            ramFreeGb = memInfo.availMem / gbDiv,
            ramTotalGb = memInfo.totalMem / gbDiv,
            screenResolution = resolution
        )
    }

    private fun detectNetworkType(): String {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return "未知"
        val activeNetwork = cm.activeNetwork ?: return "无网络连接"
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return "无网络连接"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "移动蜂窝网络"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "有线以太网"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN 网络"
            else -> "已连接"
        }
    }

    fun listInstalledApps(query: String = ""): List<InstalledAppInfo> {
        val pm = context.packageManager
        val found = linkedMapOf<String, InstalledAppInfo>()

        // 1. Query launcher-visible apps via standard ACTION_MAIN/CATEGORY_LAUNCHER
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveList = runCatching { pm.queryIntentActivities(launcherIntent, 0) }.getOrDefault(emptyList())
        resolveList.forEach { info ->
            val pkg = info.activityInfo?.packageName ?: return@forEach
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
            val version = runCatching { pm.getPackageInfo(pkg, 0).versionName ?: "" }.getOrDefault("")
            found[pkg] = InstalledAppInfo(label = label, packageName = pkg, versionName = version)
        }

        // 2. Also probe targeted <queries> packages explicitly
        knownAppAliases.values.map { it.first }.distinct().forEach { pkg ->
            if (!found.containsKey(pkg)) {
                runCatching {
                    val pkgInfo = pm.getPackageInfo(pkg, 0)
                    val appInfo = pkgInfo.applicationInfo
                    val label = if (appInfo != null) pm.getApplicationLabel(appInfo).toString() else pkg
                    found[pkg] = InstalledAppInfo(label, pkg, pkgInfo.versionName ?: "")
                }
            }
        }

        val normalized = query.trim().lowercase(Locale.ROOT)
        return found.values
            .filter {
                normalized.isBlank() ||
                    it.label.lowercase(Locale.ROOT).contains(normalized) ||
                    it.packageName.lowercase(Locale.ROOT).contains(normalized)
            }
            .sortedBy { it.label }
    }

    fun launchApp(appNameOrPackage: String, searchKeyword: String? = null): DeviceActionResult {
        val raw = appNameOrPackage.trim()
        if (raw.isBlank()) {
            return DeviceActionResult(false, "未指定要打开的应用名称或包名")
        }
        val pm = context.packageManager
        val lowered = raw.lowercase(Locale.ROOT)

        val aliasMatch = knownAppAliases.entries.firstOrNull { (alias, pair) ->
            lowered.contains(alias) || lowered == pair.first.lowercase(Locale.ROOT)
        }?.value

        val installed = listInstalledApps()
        val targetPackage = aliasMatch?.first
            ?: installed.firstOrNull {
                it.packageName.equals(raw, ignoreCase = true) ||
                    it.label.equals(raw, ignoreCase = true) ||
                    it.label.lowercase(Locale.ROOT).contains(lowered)
            }?.packageName
            ?: raw

        val keyword = searchKeyword?.trim().orEmpty()

        // Try deep-link search first when a search keyword is provided
        if (keyword.isNotBlank() && aliasMatch != null && aliasMatch.second.isNotBlank()) {
            val encoded = runCatching { URLEncoder.encode(keyword, "UTF-8") }.getOrDefault(keyword)
            val deepLinkUrl = String.format(Locale.US, aliasMatch.second, encoded)
            val deepIntent = Intent(Intent.ACTION_VIEW, Uri.parse(deepLinkUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val deepLaunched = runCatching {
                context.startActivity(deepIntent)
                true
            }.getOrDefault(false)
            if (deepLaunched) {
                return DeviceActionResult(
                    success = true,
                    message = "已打开 $raw 并直达搜索「$keyword」（如已开启屏幕共享，AI 可立即识屏比价）",
                    data = deepLinkUrl
                )
            }
        }

        // Standard PackageManager launch intent
        val launchIntent = pm.getLaunchIntentForPackage(targetPackage)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (keyword.isNotBlank()) {
                writeClipboard("Day OS 搜索词", keyword)
            }
            return runCatching {
                context.startActivity(launchIntent)
                val extraNote = if (keyword.isNotBlank()) "，并已将关键词「$keyword」复制到剪贴板方便粘贴搜索" else ""
                DeviceActionResult(true, "已成功启动 $raw ($targetPackage)$extraNote", targetPackage)
            }.getOrElse { err ->
                DeviceActionResult(false, "启动 $raw 失败：${err.message ?: "系统拒绝拉起"}")
            }
        }

        // If browser or web shopping fallback requested when native app isn't installed
        if (keyword.isNotBlank()) {
            val encoded = runCatching { URLEncoder.encode("$raw $keyword", "UTF-8") }.getOrDefault(keyword)
            val webUrl = when {
                lowered.contains("拼多多") -> "https://mobile.yangkeduo.com/search_result.html?search_key=$encoded"
                lowered.contains("淘宝") -> "https://s.m.taobao.com/h5?q=$encoded"
                lowered.contains("京东") -> "https://so.m.jd.com/ware/search.action?keyword=$encoded"
                else -> "https://www.bing.com/search?q=$encoded"
            }
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val opened = runCatching { context.startActivity(webIntent); true }.getOrDefault(false)
            if (opened) {
                return DeviceActionResult(
                    success = true,
                    message = "本机未安装 $raw 客户端，已为你通过浏览器打开网页检索「$keyword」",
                    data = webUrl
                )
            }
        }

        return DeviceActionResult(false, "未在本机找到应用「$raw」（目标包名：$targetPackage）")
    }

    fun goHome(): DeviceActionResult {
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            DeviceActionResult(true, "已返回系统桌面")
        }.getOrElse { err ->
            DeviceActionResult(false, "返回桌面失败：${err.message}")
        }
    }

    fun readClipboard(): String {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return ""
        val clip = cm.primaryClip ?: return ""
        if (clip.itemCount == 0) return ""
        return clip.getItemAt(0).coerceToText(context)?.toString().orEmpty()
    }

    fun writeClipboard(label: String, text: String): DeviceActionResult {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return DeviceActionResult(false, "剪贴板服务不可用")
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        return DeviceActionResult(true, "已写入剪贴板（${text.length} 字符）", text)
    }

    fun openSystemAction(actionType: String, query: String = ""): DeviceActionResult {
        val intent = when (actionType.lowercase(Locale.ROOT)) {
            "settings" -> Intent(Settings.ACTION_SETTINGS)
            "wifi" -> Intent(Settings.ACTION_WIFI_SETTINGS)
            "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            "app_settings" -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            "web_search" -> {
                val encoded = runCatching { URLEncoder.encode(query.ifBlank { "Day OS" }, "UTF-8") }.getOrDefault(query)
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.bing.com/search?q=$encoded"))
            }
            "open_url" -> {
                val url = if (query.startsWith("http://") || query.startsWith("https://")) query else "https://$query"
                Intent(Intent.ACTION_VIEW, Uri.parse(url))
            }
            "dial" -> Intent(Intent.ACTION_DIAL, Uri.parse("tel:${query.filter { it.isDigit() || it == '+' }}"))
            "share_text" -> Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, query)
            }
            "alarm" -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            else -> return DeviceActionResult(false, "不支持的系统功能类型：$actionType")
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            context.startActivity(intent)
            DeviceActionResult(true, "已调用系统功能：$actionType${if (query.isNotBlank()) " ($query)" else ""}")
        }.getOrElse { err ->
            DeviceActionResult(false, "调用系统功能失败：${err.message}")
        }
    }

    // ==================== Real SAF (Storage Access Framework) File Management ====================

    fun setAuthorizedFolderUri(treeUri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        prefs.edit().putString(KEY_SAF_TREE_URI, treeUri.toString()).apply()
    }

    fun getAuthorizedFolderUri(): Uri? {
        val saved = prefs.getString(KEY_SAF_TREE_URI, null)?.takeIf { it.isNotBlank() } ?: return null
        val uri = Uri.parse(saved)
        val hasPersisted = context.contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isReadPermission
        }
        return if (hasPersisted) uri else null
    }

    fun revokeAuthorizedFolderUri() {
        val uri = getAuthorizedFolderUri()
        if (uri != null) {
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
        }
        prefs.edit().remove(KEY_SAF_TREE_URI).apply()
    }

    fun listAuthorizedFiles(): List<AuthorizedFileEntry> {
        val treeUri = getAuthorizedFolderUri() ?: return emptyList()
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, rootDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        val results = mutableListOf<AuthorizedFileEntry>()
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) ?: "" else ""
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: docId else docId
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "*/*" else "*/*"
                    val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                    val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                    results += AuthorizedFileEntry(
                        documentId = docId,
                        uriString = docUri.toString(),
                        name = name,
                        mimeType = mime,
                        sizeBytes = size,
                        isDirectory = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    )
                }
            }
        }
        return results.sortedWith(compareByDescending<AuthorizedFileEntry> { it.isDirectory }.thenBy { it.name })
    }

    fun searchAuthorizedFiles(keyword: String): List<AuthorizedFileEntry> {
        val norm = keyword.trim().lowercase(Locale.ROOT)
        return listAuthorizedFiles().filter {
            norm.isBlank() || it.name.lowercase(Locale.ROOT).contains(norm)
        }
    }

    fun readAuthorizedFile(fileNameOrUri: String, maxChars: Int = 5000): DeviceActionResult {
        val treeUri = getAuthorizedFolderUri()
            ?: return DeviceActionResult(false, "尚未授权本地目录，请先在「设备权限中心」选择一个授权文件夹")
        val targetUri = if (fileNameOrUri.startsWith("content://")) {
            Uri.parse(fileNameOrUri)
        } else {
            val match = listAuthorizedFiles().firstOrNull {
                it.name.equals(fileNameOrUri, ignoreCase = true) ||
                    it.name.contains(fileNameOrUri, ignoreCase = true)
            } ?: return DeviceActionResult(false, "在已授权目录中未找到文件：$fileNameOrUri")
            Uri.parse(match.uriString)
        }

        return runCatching {
            val content = context.contentResolver.openInputStream(targetUri)?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                    val sb = StringBuilder()
                    var line: String? = reader.readLine()
                    while (line != null && sb.length < maxChars) {
                        sb.appendLine(line)
                        line = reader.readLine()
                    }
                    sb.toString().take(maxChars)
                }
            }.orEmpty()
            DeviceActionResult(true, "已读取文件内容（${content.length} 字符）", content)
        }.getOrElse { err ->
            DeviceActionResult(false, "读取文件失败（tree=$treeUri）：${err.message}")
        }
    }

    fun createAuthorizedFile(
        fileName: String,
        content: String,
        mimeType: String = "text/plain"
    ): DeviceActionResult {
        val treeUri = getAuthorizedFolderUri()
            ?: return DeviceActionResult(false, "尚未授权本地目录，请先在「设备权限中心」授权目录")
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
        val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
        return runCatching {
            val createdUri = DocumentsContract.createDocument(
                context.contentResolver,
                parentDocUri,
                mimeType,
                fileName.trim().ifBlank { "dayos_note_${System.currentTimeMillis()}.txt" }
            ) ?: return DeviceActionResult(false, "系统拒绝创建文件")
            context.contentResolver.openOutputStream(createdUri, "wt")?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
            }
            DeviceActionResult(true, "已在授权目录创建文件：$fileName", createdUri.toString())
        }.getOrElse { err ->
            DeviceActionResult(false, "创建文件失败：${err.message}")
        }
    }

    fun copyAuthorizedFile(sourceName: String, targetName: String): DeviceActionResult {
        val readRes = readAuthorizedFile(sourceName, maxChars = 200_000)
        if (!readRes.success) return readRes
        return createAuthorizedFile(targetName, readRes.data)
    }

    fun moveAuthorizedFile(sourceName: String, targetName: String): DeviceActionResult {
        val copyRes = copyAuthorizedFile(sourceName, targetName)
        if (!copyRes.success) return copyRes
        val delRes = deleteAuthorizedFile(sourceName)
        return if (delRes.success) {
            DeviceActionResult(true, "已将 $sourceName 移动/重命名为 $targetName", copyRes.data)
        } else {
            DeviceActionResult(false, "已复制到 $targetName，但删除原文件失败：${delRes.message}")
        }
    }

    fun deleteAuthorizedFile(fileName: String): DeviceActionResult {
        if (getAuthorizedFolderUri() == null) {
            return DeviceActionResult(false, "尚未授权本地目录")
        }
        val match = listAuthorizedFiles().firstOrNull {
            it.name.equals(fileName, ignoreCase = true) || it.name.contains(fileName, ignoreCase = true)
        } ?: return DeviceActionResult(false, "未找到文件：$fileName")
        return runCatching {
            val deleted = DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(match.uriString))
            if (deleted) {
                DeviceActionResult(true, "已删除授权目录中的文件：${match.name}")
            } else {
                DeviceActionResult(false, "系统未允许删除文件：${match.name}")
            }
        }.getOrElse { err ->
            DeviceActionResult(false, "删除文件失败：${err.message}")
        }
    }

    // ==================== Unified Android Permission Audit ====================

    fun auditPermissions(): List<DevicePermissionItem> {
        val micGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val cameraGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        val locationGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        val activityGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
                PackageManager.PERMISSION_GRANTED
        } else true
        val notifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
        val screenShareActive = ScreenCaptureCoordinator.state.value.isActive
        val safUri = getAuthorizedFolderUri()

        return listOf(
            DevicePermissionItem(
                id = "perm_mic",
                title = "麦克风与全双工语音",
                capabilityDesc = "用于 MOSS-Live 实时语音对话、自然打断、待机唤醒及夜间睡眠打鼾/梦话分析",
                granted = micGranted,
                statusLabel = if (micGranted) "已授权" else "未授权",
                grantActionType = "RUNTIME",
                permissionName = Manifest.permission.RECORD_AUDIO
            ),
            DevicePermissionItem(
                id = "perm_camera",
                title = "摄像头视觉感知",
                capabilityDesc = "用于 MOSS-Live 实时画面理解、AI 小屋多模态问答及饮食拍照估算热量",
                granted = cameraGranted,
                statusLabel = if (cameraGranted) "已授权" else "未授权",
                grantActionType = "RUNTIME",
                permissionName = Manifest.permission.CAMERA
            ),
            DevicePermissionItem(
                id = "perm_screen",
                title = "屏幕共享与实时识屏 (MediaProjection)",
                capabilityDesc = "授权后 AI 可实时截取并理解屏幕商品价格、评价或文档内容，随时一键停止",
                granted = screenShareActive,
                statusLabel = if (screenShareActive) "运行中" else "按需开启",
                grantActionType = "MEDIA_PROJECTION"
            ),
            DevicePermissionItem(
                id = "perm_saf",
                title = "已授权目录文件管理 (SAF)",
                capabilityDesc = "通过 Android 官方 Storage Access Framework 仅访问你主动选择的文件夹，支持读取、搜索、创建、复制、移动与受保护删除",
                granted = safUri != null,
                statusLabel = if (safUri != null) "已授权目录" else "未选择目录",
                grantActionType = "SAF_TREE",
                complianceNote = safUri?.lastPathSegment?.let { "目录：$it" } ?: "无需申请全局存储权限"
            ),
            DevicePermissionItem(
                id = "perm_location",
                title = "精确定位 (GPS)",
                capabilityDesc = "用于真实记录户外运动 GPS 轨迹、实时配速、距离与运动状态联动久坐复位",
                granted = locationGranted,
                statusLabel = if (locationGranted) "已授权" else "未授权",
                grantActionType = "RUNTIME",
                permissionName = Manifest.permission.ACCESS_FINE_LOCATION
            ),
            DevicePermissionItem(
                id = "perm_activity",
                title = "身体活动传感器 (步数监测)",
                capabilityDesc = "实时读取硬件计步器，自动识别起身走动并动态复位久坐计时",
                granted = activityGranted,
                statusLabel = if (activityGranted) "已授权" else "未授权",
                grantActionType = "RUNTIME",
                permissionName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Manifest.permission.ACTIVITY_RECOGNITION else ""
            ),
            DevicePermissionItem(
                id = "perm_notif",
                title = "系统通知提醒",
                capabilityDesc = "用于定时喝水提醒、久坐提醒及后台 Agent 任务完成播报",
                granted = notifGranted,
                statusLabel = if (notifGranted) "已授权" else "未授权",
                grantActionType = "RUNTIME",
                permissionName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.POST_NOTIFICATIONS else ""
            ),
            DevicePermissionItem(
                id = "perm_native_apis",
                title = "设备状态、应用拉起与剪贴板 (官方 Intent)",
                capabilityDesc = "可读取手机型号/电量/网络/存储/内存、打开已安装应用与直达搜索（如拼多多/淘宝/京东/浏览器）、返回桌面与剪贴板读写",
                granted = true,
                statusLabel = "官方合规开放",
                grantActionType = "BUILTIN",
                complianceNote = "遵循 Google Play 合规规范：不启用跨应用后台无障碍强制点击或第三方通知监听"
            )
        )
    }

    companion object {
        private const val PREFS_NAME = "dayos_device_controller_prefs"
        private const val KEY_SAF_TREE_URI = "saf_authorized_tree_uri"
    }
}
