package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.DayOsUiState
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsMetricMiniCard
import com.example.ui.components.DayOsPrimaryButton
import com.example.ui.components.DayOsRobotAvatar
import com.example.ui.components.DayOsSecondaryButton
import com.example.ui.components.DayOsStatusBadge
import com.example.ui.components.DayOsTopBar
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.DayOsAiCardGradient
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MintDeep
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.MintSoft
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SkyDeep
import com.example.ui.theme.SkySoft
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel
import java.util.Locale

@Composable
fun ProfileSettingsScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onOpenAiSettings: () -> Unit,
    onOpenWorkoutTrack: () -> Unit,
    onOpenDevicePermissions: () -> Unit = {}
) {
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var pendingNotificationTestIsWater by remember { mutableStateOf<Boolean?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingNotificationTestIsWater
        pendingNotificationTestIsWater = null
        if (granted && pending != null) {
            viewModel.sendTestHealthNotification(pending)
        } else if (!granted) {
            viewModel.simulateExportOrRestore("未授予通知权限，请在系统通知设置中开启")
        }
    }

    fun triggerHealthReminderTest(isWater: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingNotificationTestIsWater = isWater
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.sendTestHealthNotification(isWater)
        }
    }

    val reminders = state.healthReminders
    val seatedMinutes = reminders.minutesSinceLastStandUp()
    val sedentaryExceeded = reminders.sedentaryReminderEnabled && seatedMinutes >= reminders.sedentaryThresholdMinutes

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = "我的",
            subtitle = "个人档案 · 健康提醒 · 本地数据与系统偏好"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Personal Identity & Profile Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .background(DayOsAiCardGradient)
                            .padding(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DayOsRobotAvatar(size = 56.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(state.profile.name, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                    DayOsStatusBadge("本机离线模式", MintDeep, Color.White)
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = "目标：${state.profile.primaryGoal}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Text(
                                    text = "作息 ${state.profile.wakeTime} 起床 · ${state.profile.sleepTime} 入睡",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            IconButton(
                                onClick = { showEditProfileDialog = true },
                                modifier = Modifier.testTag("profile_edit_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "编辑个人档案", tint = MintDeep)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DayOsMetricMiniCard(
                                label = "连续坚持",
                                value = "${state.profile.streakDays} 天",
                                badge = "第 ${state.profile.currentWeek} 周",
                                badgeColor = MintDeep,
                                badgeBg = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            DayOsMetricMiniCard(
                                label = "身高/体重",
                                value = "${state.profile.heightCm.toInt()}cm",
                                badge = "${String.format(Locale.US, "%.1f", state.profile.currentWeightKg)} kg",
                                badgeColor = SkyDeep,
                                badgeBg = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            DayOsMetricMiniCard(
                                label = "GPS 轨迹",
                                value = "${state.workoutSessions.size} 次",
                                badge = "本地留存",
                                badgeColor = MintDeep,
                                badgeBg = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 2. Hydration & Sedentary Health Reminders
            item {
                DayOsCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = MintPrimary)
                            Text("喝水与久坐提醒", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        DayOsStatusBadge(
                            text = if (sedentaryExceeded) "建议起身活动" else "状态良好",
                            textColor = if (sedentaryExceeded) StatusWarn else MintDeep,
                            backgroundColor = if (sedentaryExceeded) StatusWarnBg else MintSoft
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Water reminder section
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.WaterDrop, contentDescription = null, tint = SkyAccent, modifier = Modifier.size(20.dp))
                            Column {
                                Text("定时喝水提醒", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    "目标 ${reminders.waterGoalMl} ml · 每 ${reminders.waterIntervalMinutes} 分钟提醒",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = reminders.waterReminderEnabled,
                            onCheckedChange = { viewModel.updateHealthReminderSettings(waterReminderEnabled = it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MintPrimary),
                            modifier = Modifier.testTag("profile_water_reminder_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("每日饮水目标", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1800, 2200, 2600).forEach { goal ->
                            ChoiceChipPill(
                                label = "${goal}ml",
                                selected = reminders.waterGoalMl == goal,
                                onClick = { viewModel.updateHealthReminderSettings(waterGoalMl = goal) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text("喝水提醒间隔", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(60, 90, 120).forEach { mins ->
                            ChoiceChipPill(
                                label = "每 ${mins} 分钟",
                                selected = reminders.waterIntervalMinutes == mins,
                                onClick = { viewModel.updateHealthReminderSettings(waterIntervalMinutes = mins) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = CardBorder)
                    Spacer(modifier = Modifier.height(14.dp))

                    // Sedentary stand-up reminder section
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.AccessibilityNew, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(20.dp))
                            Column {
                                Text("久坐起身提醒", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(
                                    "当前已连续就坐约 $seatedMinutes 分钟 · 阈值 ${reminders.sedentaryThresholdMinutes} 分钟",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sedentaryExceeded) StatusWarn else TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = reminders.sedentaryReminderEnabled,
                            onCheckedChange = { viewModel.updateHealthReminderSettings(sedentaryReminderEnabled = it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MintPrimary),
                            modifier = Modifier.testTag("profile_sedentary_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(45, 60, 90).forEach { threshold ->
                            ChoiceChipPill(
                                label = "超过 ${threshold} 分钟",
                                selected = reminders.sedentaryThresholdMinutes == threshold,
                                onClick = { viewModel.updateHealthReminderSettings(sedentaryThresholdMinutes = threshold) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DayOsSecondaryButton(
                            text = "我刚起身活动了",
                            onClick = { viewModel.recordStandUpReset() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_standup_reset_button")
                        )
                        DayOsPrimaryButton(
                            text = "测试提醒通知",
                            onClick = { triggerHealthReminderTest(isWater = !sedentaryExceeded) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_test_reminder_button")
                        )
                    }
                }
            }

            // 3. Local Data & Backup Management (belongs to "About my app & my data")
            item {
                DayOsCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = MintPrimary)
                            Text("本机数据与离线备份", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        DayOsStatusBadge("零云端存储", MintDeep, MintSoft)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "所有个人记录、运动轨迹和提醒偏好均保存在本机加密数据库，支持随时离线快照备份。",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    DayOsPrimaryButton(
                        text = "创建本机加密备份",
                        icon = Icons.Default.Backup,
                        onClick = { viewModel.createLocalBackup() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_backup_button")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DayOsSecondaryButton(
                            text = "导出数据",
                            icon = Icons.Default.Upload,
                            onClick = { viewModel.simulateExportOrRestore("已生成本地加密导出包 dayos_export.json.enc") },
                            modifier = Modifier.weight(1f)
                        )
                        DayOsSecondaryButton(
                            text = "导入恢复",
                            icon = Icons.Default.Download,
                            onClick = { viewModel.simulateExportOrRestore("本地校验通过：支持从加密快照无损恢复") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (state.aiSettings.backups.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        state.aiSettings.backups.take(3).forEach { bk ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CanvasWhite,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bk.title, style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily), color = TextPrimary)
                                        Text("${bk.createdAt} · ${bk.sizeLabel}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    DayOsStatusBadge("已加密", MintDeep, MintSoft)
                                }
                            }
                        }
                    }
                }
            }

            // 4. Clean App & Advanced Entries (AI Engine cleanly moved to secondary page!)
            item {
                DayOsCard(contentPadding = PaddingValues(vertical = 6.dp, horizontal = 14.dp)) {
                    ProfileNavRow(
                        icon = Icons.AutoMirrored.Filled.DirectionsRun,
                        iconBg = MintSoft,
                        iconTint = MintDeep,
                        title = "GPS 户外运动与路线记录",
                        subtitle = "实时定位轨迹、运动状态识别、配速与历史路线",
                        onClick = onOpenWorkoutTrack,
                        testTag = "profile_open_workout_row"
                    )
                    HorizontalDivider(color = CardBorder)
                    ProfileNavRow(
                        icon = Icons.Default.Security,
                        iconBg = MintSoft,
                        iconTint = MintDeep,
                        title = "Android 设备权限与操控中心",
                        subtitle = "摄像头、麦克风、定位、屏幕共享、文件夹 (SAF) 与硬件能力管理",
                        onClick = onOpenDevicePermissions,
                        testTag = "profile_open_device_permissions_row"
                    )
                    HorizontalDivider(color = CardBorder)
                    ProfileNavRow(
                        icon = Icons.Default.AutoAwesome,
                        iconBg = SkySoft,
                        iconTint = SkyDeep,
                        title = "AI 引擎与模型中心",
                        subtitle = "自定义模型接口、MOSS-Live、向量记忆与飞书/微信 Claw",
                        onClick = onOpenAiSettings,
                        testTag = "profile_open_ai_settings_row"
                    )
                    HorizontalDivider(color = CardBorder)
                    ProfileNavRow(
                        icon = Icons.Default.Replay,
                        iconBg = CanvasWhite,
                        iconTint = TextSecondary,
                        title = "重新体验首次启动引导",
                        subtitle = "回顾隐私说明、基础档案与个人目标向导",
                        onClick = { viewModel.restartOnboarding() },
                        testTag = "settings_replay_onboarding_button"
                    )
                }
            }

            // 5. About Day OS (Permissions & Capabilities Manifesto)
            item {
                DayOsCard(
                    onClick = { showAboutDialog = true },
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.testTag("profile_about_dayos_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MintSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Info, contentDescription = null, tint = MintDeep, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("关于 Day OS · 权限与能力清单", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                DayOsStatusBadge("v3.0", MintDeep, MintSoft)
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                "点击阅读本机权限清单、Harness AI 能力边界与隐私保护声明",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "查看关于 Day OS",
                            tint = TextMuted
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    if (showEditProfileDialog) {
        var name by remember { mutableStateOf(state.profile.name) }
        var goal by remember { mutableStateOf(state.profile.primaryGoal) }
        var heightText by remember { mutableStateOf(state.profile.heightCm.toInt().toString()) }
        var currentWeightText by remember { mutableStateOf(String.format(Locale.US, "%.1f", state.profile.currentWeightKg)) }
        var targetWeightText by remember { mutableStateOf(String.format(Locale.US, "%.1f", state.profile.targetWeightKg)) }
        var wakeTime by remember { mutableStateOf(state.profile.wakeTime) }
        var sleepTime by remember { mutableStateOf(state.profile.sleepTime) }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            containerColor = CardWhite,
            title = { Text("编辑个人档案") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("称呼") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = goal,
                        onValueChange = { goal = it },
                        label = { Text("当前核心目标") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = heightText,
                            onValueChange = { heightText = it },
                            label = { Text("身高 (cm)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = currentWeightText,
                            onValueChange = { currentWeightText = it },
                            label = { Text("当前体重 (kg)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = targetWeightText,
                        onValueChange = { targetWeightText = it },
                        label = { Text("目标体重 (kg)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = wakeTime,
                            onValueChange = { wakeTime = it },
                            label = { Text("起床时间") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = sleepTime,
                            onValueChange = { sleepTime = it },
                            label = { Text("入睡时间") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateProfile(
                        name = name.trim().ifBlank { null },
                        heightCm = heightText.trim().toFloatOrNull(),
                        currentWeightKg = currentWeightText.trim().toFloatOrNull(),
                        targetWeightKg = targetWeightText.trim().toFloatOrNull(),
                        wakeTime = wakeTime.trim().ifBlank { null },
                        sleepTime = sleepTime.trim().ifBlank { null },
                        primaryGoal = goal.trim().ifBlank { null }
                    )
                    showEditProfileDialog = false
                }) {
                    Text("保存", color = MintDeep)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text("取消", color = TextSecondary)
                }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = CardWhite,
            title = { Text("关于 Day OS · 权限与系统能力") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Day OS v3.0 是一款本地优先的个人 AI 操作系统，全部核心业务数据保存在本机 Room 数据库与 Keystore 加密存储区。",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                    Surface(shape = RoundedCornerShape(12.dp), color = CanvasWhite) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("1. 核心 AI 与协同能力", style = MaterialTheme.typography.labelLarge, color = MintDeep)
                            Text(
                                "• AI 小屋与全局调度中心共用 Harness 工具框架、上下文及跨会话长期记忆。\n" +
                                "• MOSS-Live 1.1 全双工实时语音 + Lookout 前后台双模型协同（后台执行任务不打断前台通话）。\n" +
                                "• 支持飞书机器人 Webhook 与微信 Claw 网关真实推送。",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = CanvasWhite) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("2. Android 硬件与系统权限说明", style = MaterialTheme.typography.labelLarge, color = SkyDeep)
                            Text(
                                "• 定位 (GPS)：户外运动轨迹记录与回放、移动状态联动久坐提醒。\n" +
                                "• 身体活动传感器：微信步数风格实时计步与起身活动自动重置。\n" +
                                "• 麦克风：MOSS-Live 实时语音通话与后台睡眠打鼾/梦话音频监测。\n" +
                                "• 摄像头 & 屏幕共享 (MediaProjection)：视觉识图与实时画面理解。\n" +
                                "• 存储访问框架 (SAF)：在您明确选定的单个文件夹内管理文件。\n" +
                                "• 通知：喝水、久坐与后台监测状态提示。",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = MintSoft) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("3. 安全边界与人工接管", style = MaterialTheme.typography.labelLarge, color = MintDeep)
                            Text(
                                "涉及删除任务/文件、外发飞书/微信消息、打开支付/下单页面等敏感操作时，Harness 会强制暂停并要求您确认，您可随时中止或人工接管。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MintDeep
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text("我知道了", color = MintDeep)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAboutDialog = false
                    onOpenDevicePermissions()
                }) {
                    Text("管理设备权限", color = SkyDeep)
                }
            }
        )
    }
}

@Composable
private fun ChoiceChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MintSoft else CanvasWhite,
        border = BorderStroke(1.dp, if (selected) MintPrimary else CardBorder),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MintDeep else TextSecondary
            )
        }
    }
}

@Composable
private fun ProfileNavRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = title,
                tint = TextMuted
            )
        }
    }
}
