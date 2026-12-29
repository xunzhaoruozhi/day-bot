package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.device.DevicePermissionItem
import com.example.core.device.ScreenCaptureCoordinator
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsStatusBadge
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.CardWhite
import com.example.ui.theme.MintDeep
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.MintSoft
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SkyDeep
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel

@Composable
fun DevicePermissionsScreen(
    viewModel: DayOsViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val screenShareState by ScreenCaptureCoordinator.state.collectAsState()
    var refreshTick by remember { mutableIntStateOf(0) }

    val deviceInfo = remember(refreshTick) { viewModel.getDeviceInfoSnapshot() }
    val permissions = remember(refreshTick, screenShareState.isActive) { viewModel.auditDevicePermissions() }

    val runtimePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshStepMonitorPermissions()
        refreshTick++
    }

    val safTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.setAuthorizedSafFolder(uri)
            refreshTick++
        }
    }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            viewModel.startScreenShare(res.resultCode, res.data!!)
            refreshTick++
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        Surface(color = CardWhite, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("device_perm_back")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = TextPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Android 设备权限与能力中心", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
                    Text("真实硬件检测 · 按需授权 · 随时撤销与人工接管", fontSize = 11.sp, color = TextMuted)
                }
                IconButton(onClick = { refreshTick++ }) {
                    Icon(Icons.Default.Refresh, contentDescription = "刷新状态", tint = MintPrimary)
                }
                IconButton(onClick = { viewModel.openSystemAppSettings() }) {
                    Icon(Icons.Default.Settings, contentDescription = "系统应用设置", tint = TextSecondary)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DayOsCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.PhoneAndroid, contentDescription = null, tint = MintPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("本机真实硬件状态", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = deviceInfo.toReadableReport(),
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        color = TextSecondary
                    )
                }
            }

            item {
                DayOsCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = SkyAccent)
                        Spacer(Modifier.width(8.dp))
                        Text("安全边界与隐私保护声明", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "• 所有设备工具均在你的真实 Android 手机上通过官方系统 API 执行，不引入云端虚拟手机或第三方沙箱。\n" +
                            "• 删除已授权文件、发送飞书/微信外部消息、涉及支付与下单等敏感操作均强制二次确认，并支持随时暂停和人工接管。\n" +
                            "• 遵循 Google Play 隐私合规规范：不启用跨应用后台无障碍强制点击 (AccessibilityService) 及第三方通知监听 (NotificationListenerService)。",
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = TextSecondary
                    )
                }
            }

            items(permissions, key = { it.id }) { item ->
                PermissionStatusCard(
                    item = item,
                    onPrimaryAction = {
                        when (item.grantActionType) {
                            "RUNTIME" -> if (item.permissionName.isNotBlank()) runtimePermLauncher.launch(item.permissionName)
                            "MEDIA_PROJECTION" -> {
                                if (item.granted) {
                                    viewModel.stopScreenShare()
                                    refreshTick++
                                } else {
                                    val pm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                    mediaProjectionLauncher.launch(pm.createScreenCaptureIntent())
                                }
                            }
                            "SAF_TREE" -> safTreeLauncher.launch(null)
                            else -> viewModel.openSystemAppSettings()
                        }
                    },
                    onRevokeAction = {
                        when (item.grantActionType) {
                            "SAF_TREE" -> {
                                viewModel.revokeAuthorizedSafFolder()
                                refreshTick++
                            }
                            "MEDIA_PROJECTION" -> {
                                viewModel.stopScreenShare()
                                refreshTick++
                            }
                            else -> viewModel.openSystemAppSettings()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun PermissionStatusCard(
    item: DevicePermissionItem,
    onPrimaryAction: () -> Unit,
    onRevokeAction: () -> Unit
) {
    DayOsCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (item.granted) Icons.Default.CheckCircle else Icons.Default.Security,
                    contentDescription = null,
                    tint = if (item.granted) MintPrimary else StatusWarn,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(item.title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
            }
            DayOsStatusBadge(
                text = item.statusLabel,
                textColor = if (item.granted) MintDeep else Color(0xFFB45309),
                backgroundColor = if (item.granted) MintSoft else StatusWarnBg
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(item.capabilityDesc, fontSize = 12.sp, lineHeight = 18.sp, color = TextSecondary)
        if (item.complianceNote.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(item.complianceNote, fontSize = 11.sp, color = SkyDeep)
        }
        if (item.grantActionType != "BUILTIN") {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onPrimaryAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (item.granted && item.grantActionType == "MEDIA_PROJECTION") StatusDanger else MintPrimary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = when {
                            item.grantActionType == "MEDIA_PROJECTION" && item.granted -> "停止屏幕共享"
                            item.grantActionType == "MEDIA_PROJECTION" -> "授权开启屏幕共享"
                            item.grantActionType == "SAF_TREE" -> if (item.granted) "更换授权目录" else "选择授权文件夹"
                            item.granted -> "重新检查"
                            else -> "立即授权"
                        },
                        fontSize = 12.sp
                    )
                }
                if (item.granted) {
                    OutlinedButton(onClick = onRevokeAction, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = if (item.grantActionType == "SAF_TREE") "撤销目录" else "管理/撤销",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}
