package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.core.common.TimeSpec
import com.example.data.DailyTaskStatusRecord
import com.example.data.DayOsUiState
import com.example.data.TaskItem
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsMetricMiniCard
import com.example.ui.components.DayOsPrimaryButton
import com.example.ui.components.DayOsSecondaryButton
import com.example.ui.components.DayOsStatusBadge
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MintDeep
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.MintSoft
import com.example.ui.theme.SkyDeep
import com.example.ui.theme.SkySoft
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel
import java.util.Calendar
import java.util.Locale

@Composable
fun TaskMonthlyCalendarSection(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onRequestAddTaskForDate: (String) -> Unit
) {
    val todayIso = remember { TimeSpec.todayIso() }
    val tomorrowIso = remember { TimeSpec.offsetDateIso(1) }
    val todayCal = remember {
        Calendar.getInstance().apply {
            val parts = todayIso.split("-")
            if (parts.size == 3) {
                set(Calendar.YEAR, parts[0].toIntOrNull() ?: get(Calendar.YEAR))
                set(Calendar.MONTH, (parts[1].toIntOrNull() ?: 1) - 1)
                set(Calendar.DAY_OF_MONTH, parts[2].toIntOrNull() ?: 1)
            }
        }
    }

    var displayYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH) + 1) } // 1..12
    var selectedDateIso by remember { mutableStateOf(todayIso) }

    val monthKey = String.format(Locale.US, "%04d-%02d", displayYear, displayMonth)
    val daysInMonth = remember(displayYear, displayMonth) {
        Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }.getActualMaximum(Calendar.DAY_OF_MONTH)
    }
    // Monday = 0 .. Sunday = 6
    val firstDayOffset = remember(displayYear, displayMonth) {
        val dow = Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }.get(Calendar.DAY_OF_WEEK)
        if (dow == Calendar.SUNDAY) 6 else dow - Calendar.MONDAY
    }

    val statusByDate = remember(state.dailyStatuses, state.tasks, state.body, todayIso) {
        val map = state.dailyStatuses.associateBy { it.localDate }.toMutableMap()
        // Overlay live task counts for any date that has explicit task rows
        state.tasks.groupBy { it.scheduledDate.ifBlank { todayIso } }.forEach { (dateKey, dayTasks) ->
            val done = dayTasks.count { it.completed }
            val total = dayTasks.size
            val existing = map[dateKey]
            val code = when {
                total == 0 -> existing?.statusCode ?: "REST"
                done >= total -> "COMPLETED"
                done > 0 -> "PARTIAL"
                else -> "UNFINISHED"
            }
            val isToday = dateKey == todayIso
            map[dateKey] = DailyTaskStatusRecord(
                localDate = dateKey,
                monthKey = dateKey.take(7),
                completedCount = done,
                totalCount = total,
                statusCode = code,
                waterMl = if (isToday) state.body.waterMl else (existing?.waterMl ?: 0),
                dietKcal = if (isToday) state.body.consumedCalorieKcal else (existing?.dietKcal ?: 0),
                sleepScore = if (isToday) state.body.sleep.score else (existing?.sleepScore ?: 0),
                note = existing?.note.orEmpty()
            )
        }
        map
    }

    // Monthly aggregate metrics
    val monthRecords = remember(statusByDate, monthKey) {
        statusByDate.values.filter { it.monthKey == monthKey }
    }
    val completedDays = monthRecords.count { it.statusCode == "COMPLETED" }
    val partialDays = monthRecords.count { it.statusCode == "PARTIAL" }
    val unfinishedDays = monthRecords.count { it.statusCode == "UNFINISHED" }
    val monthDoneTasks = monthRecords.sumOf { it.completedCount }
    val monthTotalTasks = monthRecords.sumOf { it.totalCount }
    val monthRate = if (monthTotalTasks == 0) 0 else ((monthDoneTasks * 100) / monthTotalTasks).coerceIn(0, 100)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Month Header + Monthly KPI Summary
        DayOsCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        if (displayMonth == 1) {
                            displayYear -= 1
                            displayMonth = 12
                        } else {
                            displayMonth -= 1
                        }
                    },
                    modifier = Modifier.testTag("calendar_prev_month_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "上个月", tint = TextPrimary)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${displayYear} 年 ${displayMonth} 月",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "月度任务执行日历与每日状态复盘",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                IconButton(
                    onClick = {
                        if (displayMonth == 12) {
                            displayYear += 1
                            displayMonth = 1
                        } else {
                            displayMonth += 1
                        }
                    },
                    modifier = Modifier.testTag("calendar_next_month_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "下个月", tint = TextPrimary)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DayOsMetricMiniCard(
                    label = "本月完成率",
                    value = "$monthRate%",
                    badge = "$monthDoneTasks/$monthTotalTasks 项",
                    badgeColor = MintDeep,
                    badgeBg = MintSoft,
                    modifier = Modifier.weight(1f)
                )
                DayOsMetricMiniCard(
                    label = "全勤达成",
                    value = "${completedDays}天",
                    badge = "全部完成",
                    badgeColor = StatusSuccess,
                    badgeBg = StatusSuccessBg,
                    modifier = Modifier.weight(1f)
                )
                DayOsMetricMiniCard(
                    label = "部分/未完",
                    value = "${partialDays}/${unfinishedDays}",
                    badge = "天",
                    badgeColor = if (unfinishedDays > 0) StatusDanger else StatusWarn,
                    badgeBg = if (unfinishedDays > 0) StatusDangerBg else StatusWarnBg,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Legend row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CalendarLegendDot("全完成", MintPrimary)
                CalendarLegendDot("部分完成", StatusWarn)
                CalendarLegendDot("未完成", StatusDanger)
                CalendarLegendDot("休息/无排程", TextMuted)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Weekday header
            val weekdays = listOf("一", "二", "三", "四", "五", "六", "日")
            Row(modifier = Modifier.fillMaxWidth()) {
                weekdays.forEach { wd ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(wd, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 7-column calendar cells
            val totalCells = firstDayOffset + daysInMonth
            val rows = (totalCells + 6) / 7
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (r in 0 until rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (c in 0 until 7) {
                            val cellIndex = r * 7 + c
                            val dayNum = cellIndex - firstDayOffset + 1
                            if (dayNum !in 1..daysInMonth) {
                                Spacer(modifier = Modifier.weight(1f))
                            } else {
                                val dateIso = String.format(Locale.US, "%04d-%02d-%02d", displayYear, displayMonth, dayNum)
                                val record = statusByDate[dateIso]
                                val isToday = dateIso == todayIso
                                val isSelected = dateIso == selectedDateIso
                                val dotColor = when (record?.statusCode) {
                                    "COMPLETED" -> MintPrimary
                                    "PARTIAL" -> StatusWarn
                                    "UNFINISHED" -> StatusDanger
                                    "REST" -> TextMuted.copy(alpha = 0.5f)
                                    else -> Color.Transparent
                                }
                                val cellBg = when {
                                    isSelected -> MintPrimary
                                    record?.statusCode == "COMPLETED" -> MintSoft.copy(alpha = 0.65f)
                                    record?.statusCode == "PARTIAL" -> StatusWarnBg.copy(alpha = 0.7f)
                                    record?.statusCode == "UNFINISHED" -> StatusDangerBg.copy(alpha = 0.7f)
                                    else -> CanvasWhite
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.92f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(cellBg)
                                        .then(
                                            if (isToday && !isSelected) {
                                                Modifier.border(1.5.dp, MintDeep, RoundedCornerShape(12.dp))
                                            } else Modifier
                                        )
                                        .clickable { selectedDateIso = dateIso }
                                        .testTag("calendar_day_$dayNum"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "$dayNum",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFamily,
                                                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = if (isSelected) Color.White else TextPrimary
                                        )
                                        if (record != null && record.totalCount > 0) {
                                            Text(
                                                text = "${record.completedCount}/${record.totalCount}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                color = if (isSelected) Color.White.copy(alpha = 0.9f) else TextSecondary
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) Color.White else dotColor)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Selected Day Status & Task Breakdown Card
        val selectedRecord = statusByDate[selectedDateIso]
        val dayTasks: List<TaskItem> = remember(state.tasks, selectedDateIso, todayIso) {
            state.tasks.filter { it.scheduledDate.ifBlank { todayIso } == selectedDateIso }
        }
        val unfinishedCount = dayTasks.count { !it.completed }
        val (statusLabel, statusFg, statusBg) = when (selectedRecord?.statusCode) {
            "COMPLETED" -> Triple("全勤达成", StatusSuccess, StatusSuccessBg)
            "PARTIAL" -> Triple("部分完成", StatusWarn, StatusWarnBg)
            "UNFINISHED" -> Triple("未完成 / 需补救", StatusDanger, StatusDangerBg)
            "REST" -> Triple("休息 / 恢复日", SkyDeep, SkySoft)
            else -> Triple(if (selectedDateIso > todayIso) "未来排程" else "无任务记录", TextSecondary, CanvasWhite)
        }

        var noteDraft by remember(selectedDateIso) { mutableStateOf(selectedRecord?.note.orEmpty()) }
        LaunchedEffect(selectedRecord?.note, selectedDateIso) {
            noteDraft = selectedRecord?.note.orEmpty()
        }

        DayOsCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = if (selectedDateIso == todayIso) "$selectedDateIso · 今日状态" else "$selectedDateIso · 每日详情",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    val summaryLine = when {
                        selectedRecord != null && selectedRecord.totalCount > 0 ->
                            "任务完成 ${selectedRecord.completedCount}/${selectedRecord.totalCount} 项"
                        else -> "暂无排程任务，可随时补充或标记当日状态"
                    }
                    Text(summaryLine, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                DayOsStatusBadge(statusLabel, statusFg, statusBg)
            }

            // Lifestyle metrics strip for the selected day
            if (selectedRecord != null && (selectedRecord.waterMl > 0 || selectedRecord.dietKcal > 0 || selectedRecord.sleepScore > 0)) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (selectedRecord.waterMl > 0) {
                        DayOsStatusBadge("饮水 ${selectedRecord.waterMl}ml", SkyDeep, SkySoft)
                    }
                    if (selectedRecord.dietKcal > 0) {
                        DayOsStatusBadge("饮食 ${selectedRecord.dietKcal} kcal", StatusWarn, StatusWarnBg)
                    }
                    if (selectedRecord.sleepScore > 0) {
                        DayOsStatusBadge("睡眠 ${selectedRecord.sleepScore}分", MintDeep, MintSoft)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quick status tag switcher (especially helpful when marking rest/unfinished/completed days)
            Text("快速标记当日状态", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "COMPLETED" to "全完成",
                    "PARTIAL" to "部分",
                    "UNFINISHED" to "未完成",
                    "REST" to "休息日"
                ).forEach { (code, label) ->
                    val active = selectedRecord?.statusCode == code
                    Surface(
                        onClick = { viewModel.updateDailyStatus(selectedDateIso, statusCode = code, note = noteDraft) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) MintPrimary else CanvasWhite,
                        border = BorderStroke(1.dp, if (active) MintPrimary else CardBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) Color.White else TextSecondary
                            )
                        }
                    }
                }
            }

            // Tasks scheduled on selected date
            if (dayTasks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Text("当日任务清单（点击直接勾选）", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    dayTasks.forEach { task ->
                        Surface(
                            onClick = { viewModel.toggleTask(task.id) },
                            shape = RoundedCornerShape(12.dp),
                            color = CanvasWhite,
                            border = BorderStroke(1.dp, CardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (task.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = if (task.completed) "已完成" else "未完成",
                                    tint = if (task.completed) MintPrimary else StatusDanger,
                                    modifier = Modifier.size(20.dp)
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
                                        text = "${task.timeLabel} · ${task.category}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                DayOsStatusBadge(
                                    text = if (task.completed) "已完成" else "未完成",
                                    textColor = if (task.completed) StatusSuccess else StatusDanger,
                                    backgroundColor = if (task.completed) StatusSuccessBg else StatusDangerBg
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Daily review / unfinished reason note
            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it },
                label = { Text("当日复盘 / 未完成原因备注") },
                placeholder = { Text("例如：临时加班，剩余 2 项任务顺延至明天") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DayOsSecondaryButton(
                    text = "保存备注",
                    icon = Icons.Default.Save,
                    onClick = { viewModel.updateDailyStatus(selectedDateIso, note = noteDraft.trim()) },
                    modifier = Modifier.weight(1f)
                )
                DayOsPrimaryButton(
                    text = "为该日加任务",
                    icon = Icons.Default.Add,
                    onClick = { onRequestAddTaskForDate(selectedDateIso) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("calendar_add_task_for_date_btn")
                )
            }

            if (unfinishedCount > 0) {
                Spacer(modifier = Modifier.height(8.dp))
                val targetCarryDate = if (selectedDateIso < todayIso) todayIso else tomorrowIso
                val targetLabel = if (selectedDateIso < todayIso) "今日 ($todayIso)" else "明日 ($tomorrowIso)"
                DayOsSecondaryButton(
                    text = "将 $unfinishedCount 项未完成任务一键顺延至$targetLabel",
                    icon = Icons.Default.EventRepeat,
                    onClick = { viewModel.carryOverUnfinishedTasks(selectedDateIso, targetCarryDate) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calendar_carry_over_btn")
                )
            }
        }
    }
}

@Composable
private fun CalendarLegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    }
}
