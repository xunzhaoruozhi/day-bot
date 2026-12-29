package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.CalendarDayMark
import com.example.data.DayOsUiState
import com.example.data.PlanDayStatus
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsPrimaryButton
import com.example.ui.components.DayOsSecondaryButton
import com.example.ui.components.DayOsSegmentedTabs
import com.example.ui.components.DayOsStatusBadge
import com.example.ui.components.DayOsTopBar
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MintDeep
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.MintSoft
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SkyDeep
import com.example.ui.theme.SkySoft
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel

@Composable
fun PlanScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onNavigateMaintenance: () -> Unit,
    onNavigateAi: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showLockedDialog by remember { mutableStateOf(false) }
    var selectedCalendarDay by remember { mutableIntStateOf(26) }
    var weekOffset by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = "计划管理",
            subtitle = "AI 协同制定与科学保护 · 版本 ${state.plan.currentVersion}",
            trailing = {
                Surface(
                    onClick = onNavigateMaintenance,
                    shape = RoundedCornerShape(999.dp),
                    color = if (state.plan.isPlanLocked) MintSoft else StatusWarnBg,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("plan_lock_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (state.plan.isPlanLocked) Icons.Default.Lock else Icons.Default.Shield,
                            contentDescription = "计划维护状态",
                            tint = if (state.plan.isPlanLocked) MintDeep else StatusWarn,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (state.plan.isPlanLocked) "已锁定" else "未锁定",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.plan.isPlanLocked) MintDeep else StatusWarn
                        )
                    }
                }
            }
        )

        DayOsSegmentedTabs(
            tabs = listOf("周计划", "月计划", "长期计划"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    // Week switcher
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(onClick = { weekOffset-- }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上一周")
                            }
                            Text(
                                text = when (weekOffset) {
                                    0 -> state.plan.weekTitle
                                    -1 -> "第 2 周 (12/16 - 12/22)"
                                    1 -> "第 4 周 (12/30 - 01/05)"
                                    else -> "第 ${3 + weekOffset} 周计划"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            IconButton(onClick = { weekOffset++ }) {
                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下一周")
                            }
                        }
                    }

                    // Completion ring + 4 compliance metrics
                    item {
                        DayOsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                CircularProgressRing(
                                    progress = state.plan.completionPercent / 100f,
                                    centerTitle = "${state.plan.completionPercent}%",
                                    centerSubtitle = "本周完成度",
                                    size = 102.dp,
                                    strokeWidth = 9.dp
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PlanComplianceRow("饮食达标", state.plan.dietCompliance, MintPrimary)
                                    PlanComplianceRow("运动达标", state.plan.workoutCompliance, SkyAccent)
                                    PlanComplianceRow("睡眠达标", state.plan.sleepCompliance, Color(0xFF6366F1))
                                    PlanComplianceRow("计划稳定性", "${state.plan.stabilityPercent}%", MintDeep)
                                }
                            }
                        }
                    }

                    // Weekly schedule items
                    item {
                        DayOsCard(contentPadding = PaddingValues(vertical = 8.dp, horizontal = 12.dp)) {
                            state.plan.weeklyDays.forEach { day ->
                                val isActive = day.status == PlanDayStatus.ACTIVE
                                val isAdjusted = day.status == PlanDayStatus.ADJUSTED
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = when {
                                        isActive -> MintSoft
                                        isAdjusted -> SkySoft
                                        else -> Color.Transparent
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.width(56.dp)) {
                                            Text(
                                                text = day.dayOfWeek,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (isActive) MintDeep else TextPrimary
                                            )
                                            Text(
                                                text = day.dateLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                color = TextMuted
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = day.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                color = if (isActive) MintDeep else TextPrimary
                                            )
                                            Text(
                                                text = day.detail,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        when (day.status) {
                                            PlanDayStatus.COMPLETED -> {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "已完成",
                                                    tint = StatusSuccess,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            PlanDayStatus.ADJUSTED -> {
                                                DayOsStatusBadge("已调整", SkyDeep, Color.White)
                                            }
                                            PlanDayStatus.ACTIVE -> {
                                                DayOsStatusBadge("进行中", Color.White, MintPrimary)
                                            }
                                            else -> {
                                                DayOsStatusBadge("计划", TextSecondary, Color(0xFFF1F5F9))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom dual CTA buttons (mirrors reference screen 2)
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            DayOsSecondaryButton(
                                text = "修改计划",
                                icon = Icons.Default.EditNote,
                                onClick = {
                                    if (state.plan.isPlanLocked) showLockedDialog = true
                                    else onNavigateAi()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("plan_edit_button")
                            )
                            DayOsPrimaryButton(
                                text = "计划维护",
                                icon = Icons.Default.Shield,
                                onClick = onNavigateMaintenance,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("plan_maintenance_button")
                            )
                        }
                    }
                }

                1 -> {
                    // Monthly Plan View (mirrors reference bottom-3rd screen)
                    item {
                        DayOsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("本月目标", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text(
                                    text = "${state.plan.monthProgressPercent}%",
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MintDeep
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(state.plan.monthTargetLabel, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { state.plan.monthProgressPercent / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = MintPrimary,
                                trackColor = Color(0xFFE5EFF5),
                                strokeCap = StrokeCap.Round
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MonthStatCol("运动达标", "16 / 20 天", MintDeep)
                                MonthStatCol("饮食达标", "19 / 31 天", SkyDeep)
                                MonthStatCol("睡眠达标", "26 / 31 天", Color(0xFF4F46E5))
                            }
                        }
                    }

                    item {
                        DayOsCard {
                            Text(state.plan.monthTitle, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(modifier = Modifier.fillMaxWidth()) {
                                listOf("一", "二", "三", "四", "五", "六", "日").forEach { d ->
                                    Text(
                                        text = d,
                                        modifier = Modifier.weight(1f),
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextMuted
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            val weeks = (1..31).chunked(7)
                            weeks.forEach { rowDays ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    rowDays.forEach { dayNum ->
                                        val mark = state.plan.monthMarks[dayNum] ?: CalendarDayMark.PLANNED
                                        val isSelected = dayNum == selectedCalendarDay
                                        val dotColor = when (mark) {
                                            CalendarDayMark.COMPLETED -> StatusSuccess
                                            CalendarDayMark.PARTIAL -> SkyAccent
                                            CalendarDayMark.REST -> StatusWarn
                                            CalendarDayMark.ABSENT -> StatusDanger
                                            CalendarDayMark.PLANNED -> Color(0xFFCBD5E1)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(if (isSelected) MintSoft else Color.Transparent)
                                                .clickable { selectedCalendarDay = dayNum }
                                                .padding(vertical = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text(
                                                    text = "$dayNum",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = JetBrainsMonoFamily,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = if (isSelected) MintDeep else TextPrimary
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor)
                                                )
                                            }
                                        }
                                    }
                                    repeat(7 - rowDays.size) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                CalendarLegendDot("完成", StatusSuccess)
                                CalendarLegendDot("部分", SkyAccent)
                                CalendarLegendDot("休息", StatusWarn)
                                CalendarLegendDot("缺勤", StatusDanger)
                                CalendarLegendDot("计划", Color(0xFFCBD5E1))
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            val activeMark = state.plan.monthMarks[selectedCalendarDay] ?: CalendarDayMark.PLANNED
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = CanvasWhite,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("12月${selectedCalendarDay}日 · ${activeMark.label}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text(
                                            text = when (activeMark) {
                                                CalendarDayMark.COMPLETED -> "当日饮食、训练与睡眠均达标"
                                                CalendarDayMark.REST -> "AI 维护批准的弹性休息与饮食微调日"
                                                CalendarDayMark.ABSENT -> "临时加班缺席，已记录并保持后续锁定"
                                                CalendarDayMark.PARTIAL -> "饮食与睡眠达标，运动量完成 65%"
                                                CalendarDayMark.PLANNED -> "待执行计划日程，可随时咨询 AI 微调"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // Long-term plan milestones
                    items(state.plan.longTermMilestones.size) { idx ->
                        val milestone = state.plan.longTermMilestones[idx]
                        DayOsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DayOsStatusBadge(milestone.horizon, MintDeep, MintSoft)
                                Text(
                                    text = "${milestone.versionTag} · 目标 ${milestone.targetDate}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                    color = TextMuted
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(milestone.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(milestone.summary, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                LinearProgressIndicator(
                                    progress = { milestone.progress },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = MintPrimary,
                                    trackColor = Color(0xFFE5EFF5),
                                    strokeCap = StrokeCap.Round
                                )
                                Text(
                                    text = "${(milestone.progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MintDeep
                                )
                            }
                        }
                    }

                    item {
                        DayOsPrimaryButton(
                            text = "让 AI 生成新阶段长期计划与复盘",
                            icon = Icons.Default.AutoAwesome,
                            onClick = onNavigateAi,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (showLockedDialog) {
        AlertDialog(
            onDismissRequest = { showLockedDialog = false },
            containerColor = CardWhite,
            icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = MintPrimary) },
            title = { Text("当前计划已处于保护锁定状态") },
            text = {
                Text(
                    "为防止临时波动导致整体计划失效，已锁定的计划不可直接手动改写。请前往「计划维护中心」说明理由，由 AI 评估影响后执行局部调整。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showLockedDialog = false
                    onNavigateMaintenance()
                }) {
                    Text("前往计划维护中心", color = MintDeep)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLockedDialog = false }) {
                    Text("取消", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun PlanComplianceRow(label: String, value: String, dotColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
            color = TextPrimary
        )
    }
}

@Composable
private fun MonthStatCol(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
            color = color
        )
    }
}

@Composable
private fun CalendarLegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}
