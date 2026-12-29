package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DayOsUiState
import com.example.data.HomeModuleKeys
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsMetricMiniCard
import com.example.ui.components.DayOsRobotAvatar
import com.example.ui.components.DayOsSectionHeader
import com.example.ui.components.DayOsStatusBadge
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.DayOsAiCardGradient
import com.example.ui.theme.DayOsHeroGradient
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MintDeep
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.MintSoft
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SkyDeep
import com.example.ui.theme.SkySoft
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel
import java.util.Locale

@Composable
fun HomeScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onNavigateBody: () -> Unit,
    onNavigateSleep: () -> Unit,
    onNavigateTasks: () -> Unit,
    onNavigateAssets: () -> Unit,
    onNavigatePlan: () -> Unit,
    onNavigateMaintenance: () -> Unit,
    onNavigateAi: () -> Unit,
    onNavigateWorkout: () -> Unit,
    onNavigateRoute: (String) -> Unit = {},
    onNavigateAiCabin: () -> Unit = {},
    onNavigateRealtimeVoice: () -> Unit = {}
) {
    var showNotificationDialog by remember { mutableStateOf(false) }
    var showCustomizeHomeDialog by remember { mutableStateOf(false) }
    val unreadCount = state.notifications.count { !it.read }
    val hidden = state.homeHiddenModules

    val stepPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshStepMonitorPermissions()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DayOsRobotAvatar(size = 42.dp)
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Day OS",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = TextPrimary
                            )
                            DayOsStatusBadge(
                                text = "LOCAL OS",
                                textColor = Color.White,
                                backgroundColor = MintPrimary
                            )
                        }
                        Text(
                            text = "个人 AI 操作系统 · 身体 · 计划 · 资产",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showCustomizeHomeDialog = true },
                        modifier = Modifier.testTag("home_customize_modules_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "自定义首页模块显示",
                            tint = MintDeep
                        )
                    }
                    IconButton(
                        onClick = {
                            showNotificationDialog = true
                            viewModel.markAllNotificationsRead()
                        },
                        modifier = Modifier.testTag("home_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge(containerColor = Color(0xFFEF4444)) {
                                        Text("$unreadCount", color = Color.White)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "通知中心",
                                tint = TextPrimary
                            )
                        }
                    }
                }
            }
        }

        // Fresh Emerald-Sky Greeting Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(DayOsHeroGradient)
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "你好，${state.profile.name}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "已坚持 ${state.profile.streakDays} 天 · 当前处于第 ${state.profile.currentWeek} 周",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = "目标：${state.profile.primaryGoal}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = Color.White.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "生活指数",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                text = "${state.body.bodyScore}",
                                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = Color.White
                            )
                            Text(
                                text = "状态良好",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFD1FAE5)
                            )
                        }
                    }
                }
            }
        }

        // Quick-Access Bar for AI Cabin & MOSS-Live Realtime Voice
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onNavigateAiCabin,
                    shape = RoundedCornerShape(16.dp),
                    color = MintSoft,
                    border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_open_ai_cabin")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Forum, contentDescription = null, tint = MintDeep, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("AI 小屋", style = MaterialTheme.typography.titleSmall, color = MintDeep)
                            Text("${state.cabinSessions.size} 个会话 · 流式多模态", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }
                Surface(
                    onClick = onNavigateRealtimeVoice,
                    shape = RoundedCornerShape(16.dp),
                    color = SkySoft,
                    border = BorderStroke(1.dp, SkyAccent.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_open_realtime_voice")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = SkyDeep, modifier = Modifier.size(20.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("实时语音助手", style = MaterialTheme.typography.titleSmall, color = SkyDeep)
                            Text(
                                if (state.realtimeVoice.isSessionActive) "MOSS-Live 通话中" else "MOSS-Live 全双工",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // Body Status Summary Card (customizable visibility)
        if (HomeModuleKeys.BODY !in hidden) item {
            DayOsCard(
                onClick = onNavigateBody,
                modifier = Modifier.testTag("home_body_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("当前体重", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = String.format(Locale.US, "%.1f", state.profile.currentWeightKg),
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 28.sp
                                ),
                                color = TextPrimary
                            )
                            Text(
                                text = " kg",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(MintSoft)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.TrendingDown,
                                contentDescription = null,
                                tint = MintDeep,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "-${String.format(Locale.US, "%.1f", state.profile.weightLostKg)} kg",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MintDeep
                            )
                        }
                    }

                    CircularProgressRing(
                        progress = state.profile.goalProgress,
                        centerTitle = "${(state.profile.goalProgress * 100).toInt()}%",
                        centerSubtitle = "目标进度",
                        size = 88.dp,
                        strokeWidth = 8.dp
                    )

                    Column(horizontalAlignment = Alignment.End) {
                        Text("目标体重", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${String.format(Locale.US, "%.1f", state.profile.targetWeightKg)} kg",
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                            color = TextPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "身体档案 >",
                            style = MaterialTheme.typography.labelSmall,
                            color = MintDeep
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DayOsMetricMiniCard(
                        label = "BMI",
                        value = String.format(Locale.US, "%.1f", state.profile.bmi),
                        badge = "标准",
                        badgeColor = MintDeep,
                        badgeBg = MintSoft,
                        modifier = Modifier.weight(1f)
                    )
                    DayOsMetricMiniCard(
                        label = "体脂率",
                        value = "${state.body.bodyFatPercent}%",
                        badge = "良好",
                        badgeColor = SkyDeep,
                        badgeBg = SkySoft,
                        modifier = Modifier.weight(1f)
                    )
                    DayOsMetricMiniCard(
                        label = "基础代谢",
                        value = "${state.body.bmrKcal}",
                        badge = "kcal",
                        badgeColor = TextSecondary,
                        badgeBg = Color(0xFFF1F5F9),
                        modifier = Modifier.weight(1f)
                    )
                    DayOsMetricMiniCard(
                        label = "昨晚睡眠",
                        value = "${state.body.sleep.score}分",
                        badge = state.body.sleep.rating,
                        badgeColor = StatusSuccess,
                        badgeBg = StatusSuccessBg,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onNavigateSleep)
                    )
                }
            }
        }

        // Today's Tasks & Plan Card (customizable visibility)
        if (HomeModuleKeys.TASKS_WATER !in hidden) item {
            val doneTasks = state.tasks.count { it.completed }
            DayOsCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("今日任务与计划", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        DayOsStatusBadge(
                            text = "$doneTasks/${state.tasks.size} 已完成",
                            textColor = MintDeep,
                            backgroundColor = MintSoft
                        )
                    }
                    Text(
                        text = "全部 >",
                        style = MaterialTheme.typography.labelMedium,
                        color = MintDeep,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onNavigateTasks)
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                state.tasks.take(4).forEach { task ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { viewModel.toggleTask(task.id) }
                            .padding(vertical = 10.dp, horizontal = 6.dp)
                            .testTag("home_task_${task.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (task.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            contentDescription = if (task.completed) "已完成" else "未完成",
                            tint = if (task.completed) MintPrimary else TextMuted,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.title,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (task.completed) TextMuted else TextPrimary
                            )
                            Text(
                                text = "${task.category} · ${task.timeLabel} · ${task.repeatRule}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        DayOsStatusBadge(
                            text = task.category,
                            textColor = SkyDeep,
                            backgroundColor = SkySoft
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                // Quick water intake micro-action
                Surface(
                    onClick = { viewModel.addWaterIntake(250) },
                    shape = RoundedCornerShape(14.dp),
                    color = SkySoft,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_add_water_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.WaterDrop, contentDescription = null, tint = SkyAccent, modifier = Modifier.size(18.dp))
                            Text(
                                text = "今日饮水 ${state.body.waterMl} / ${state.body.waterGoalMl} ml",
                                style = MaterialTheme.typography.labelLarge,
                                color = SkyDeep
                            )
                        }
                        Text("+250 ml", style = MaterialTheme.typography.labelMedium, color = MintDeep)
                    }
                }
            }
        }

        // WeChat-Steps-Style Live Motion + GPS Workout & Sedentary Auto-Reset Card
        if (HomeModuleKeys.WORKOUT_SEDENTARY !in hidden) item {
            val reminders = state.healthReminders
            val seatedMins = reminders.minutesSinceLastStandUp()
            val sedentaryExceeded = reminders.sedentaryReminderEnabled && seatedMins >= reminders.sedentaryThresholdMinutes
            val live = state.liveWorkout
            val activity = state.liveActivity

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // WeChat-Steps-style live daily steps & automatic sedentary motion monitor
                DayOsCard(
                    onClick = {
                        if (!activity.hasActivityPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            stepPermissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                        } else {
                            onNavigateWorkout()
                        }
                    },
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.testTag("home_steps_motion_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.AutoMirrored.Filled.DirectionsRun, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(20.dp))
                            Text("今日步数与活动监测", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        DayOsStatusBadge(
                            text = activity.motionLabel,
                            textColor = if (activity.isMovingNow) StatusSuccess else SkyDeep,
                            backgroundColor = if (activity.isMovingNow) StatusSuccessBg else SkySoft
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${activity.todaySteps}",
                                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MintDeep
                            )
                            Text(
                                text = " / ${activity.stepGoal} 步",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                        Text(
                            text = "自动起身重置 ${activity.autoResetCountToday} 次",
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyDeep
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { activity.stepProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MintPrimary,
                        trackColor = Color(0xFFE5EFF5),
                        strokeCap = StrokeCap.Round
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "传感源：${activity.sensorSourceLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = if (!activity.hasActivityPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                "点击授权步数传感器 >"
                            } else {
                                activity.lastAutoResetLabel
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (!activity.hasActivityPermission) StatusWarn else TextMuted
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                DayOsCard(
                    onClick = onNavigateWorkout,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_workout_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("GPS 运动", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Icon(Icons.AutoMirrored.Filled.DirectionsRun, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (live.isTracking) "${String.format(Locale.US, "%.2f", live.distanceKm)} km" else "实时轨迹",
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                        color = MintDeep
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (live.isTracking) "状态：${live.motionState.label}" else "历史 ${state.workoutSessions.size} 次 · 点击开跑 >",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                DayOsCard(
                    onClick = { viewModel.recordStandUpReset() },
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_sedentary_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("久坐提醒", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Icon(
                            Icons.Default.AccessibilityNew,
                            contentDescription = null,
                            tint = if (sedentaryExceeded) StatusWarn else SkyAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${seatedMins} 分钟",
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                        color = if (sedentaryExceeded) StatusWarn else TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (sedentaryExceeded) "已超阈值 · 点此起身重置" else "阈值 ${reminders.sedentaryThresholdMinutes} 分 · 点此重置",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (sedentaryExceeded) StatusWarn else TextSecondary
                    )
                }
            }
            }
        }

        // Plan Progress & Assets Split Row (customizable visibility)
        if (HomeModuleKeys.PLAN_ASSETS !in hidden) item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DayOsCard(
                    onClick = onNavigatePlan,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_plan_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("计划进度", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Icon(Icons.Default.Shield, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${state.plan.completionPercent}%",
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = MintDeep
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { state.plan.completionPercent / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MintPrimary,
                        trackColor = Color(0xFFE5EFF5),
                        strokeCap = StrokeCap.Round
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "稳定性 ${state.plan.stabilityPercent}% · ${if (state.plan.isPlanLocked) "已锁定" else "未锁定"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                DayOsCard(
                    onClick = onNavigateAssets,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_assets_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("资产概览", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = SkyAccent, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "¥${String.format(Locale.US, "%.1f", state.assets.netWorth / 10000.0)}万",
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val budgetRatio = (state.assets.monthlyExpense / state.assets.monthlyBudget).toFloat().coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { budgetRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = SkyAccent,
                        trackColor = Color(0xFFE5EFF5),
                        strokeCap = StrokeCap.Round
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "本月支出 ¥${state.assets.monthlyExpense.toInt()} / ¥${state.assets.monthlyBudget.toInt()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // Extensions Quick Summary Card (Study, Diary, Knowledge Base, Projects)
        if (HomeModuleKeys.EXTENSIONS !in hidden) item {
            DayOsCard(contentPadding = PaddingValues(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("扩展空间", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    DayOsStatusBadge("本地模块化", SkyDeep, SkySoft)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExtensionQuickChip(
                        icon = Icons.Default.School,
                        label = "学习",
                        countText = "${state.extensions.studyItems.size} 项",
                        onClick = { onNavigateRoute("ext/study") },
                        modifier = Modifier.weight(1f)
                    )
                    ExtensionQuickChip(
                        icon = Icons.Default.Book,
                        label = "日记",
                        countText = "${state.extensions.diaryEntries.size} 篇",
                        onClick = { onNavigateRoute("ext/diary") },
                        modifier = Modifier.weight(1f)
                    )
                    ExtensionQuickChip(
                        icon = Icons.Default.MenuBook,
                        label = "知识库",
                        countText = "${state.extensions.knowledgeNotes.size} 条",
                        onClick = { onNavigateRoute("ext/kb") },
                        modifier = Modifier.weight(1f)
                    )
                    ExtensionQuickChip(
                        icon = Icons.Default.FolderCopy,
                        label = "项目",
                        countText = "${state.extensions.projectItems.size} 个",
                        onClick = { onNavigateRoute("ext/proj") },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // AI Proactive Suggestion Card (customizable visibility)
        if (HomeModuleKeys.AI_ADVICE !in hidden) item {
            Surface(
                onClick = onNavigateAi,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_ai_suggestion_card"),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.28f))
            ) {
                Row(
                    modifier = Modifier
                        .background(DayOsAiCardGradient)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DayOsRobotAvatar(size = 48.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("AI 今日主动建议", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            DayOsStatusBadge(
                                text = "跨模块洞察",
                                textColor = SkyDeep,
                                backgroundColor = Color.White.copy(alpha = 0.8f)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "昨晚睡眠 ${state.body.sleep.score} 分恢复良好，建议按计划完成 40 分钟有氧慢跑；若晚间有聚餐，可点击「计划维护」由 AI 做温和补偿。",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "进入 AI 助手",
                        tint = MintDeep
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    if (showNotificationDialog) {
        AlertDialog(
            onDismissRequest = { showNotificationDialog = false },
            containerColor = CardWhite,
            title = { Text("系统提醒与洞察", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    state.notifications.forEach { n ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CanvasWhite,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(n.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text(n.timeLabel, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(n.body, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotificationDialog = false }) {
                    Text("我知道了", color = MintDeep)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showNotificationDialog = false
                    onNavigateMaintenance()
                }) {
                    Text("前往计划维护", color = SkyDeep)
                }
            }
        )
    }

    if (showCustomizeHomeDialog) {
        AlertDialog(
            onDismissRequest = { showCustomizeHomeDialog = false },
            containerColor = CardWhite,
            title = { Text("自定义首页显示模块", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "自由开启或隐藏首页汇聚卡片，关闭后仍可从「应用」标签页进入对应功能。",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    HomeModuleKeys.allModules.forEach { (key, title) ->
                        val visible = key !in hidden
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                            Switch(
                                checked = visible,
                                onCheckedChange = { viewModel.toggleHomeModuleVisibility(key) },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MintPrimary),
                                modifier = Modifier.testTag("home_toggle_$key")
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCustomizeHomeDialog = false }) {
                    Text("完成", color = MintDeep)
                }
            }
        )
    }
}

@Composable
private fun ExtensionQuickChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    countText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = CanvasWhite,
        border = BorderStroke(1.dp, CardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = MintPrimary, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextPrimary, maxLines = 1)
            Text(countText, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), color = TextSecondary, maxLines = 1)
        }
    }
}
