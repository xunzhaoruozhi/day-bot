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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.DayOsUiState
import com.example.data.TaskPriority
import com.example.ui.components.DayOsCard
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
import com.example.ui.theme.SkyDeep
import com.example.ui.theme.SkySoft
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel

@Composable
fun TasksScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var priorityFilter by remember { mutableStateOf<TaskPriority?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var addDialogTargetDate by remember { mutableStateOf(com.example.core.common.TimeSpec.todayIso()) }

    val todayIso = remember { com.example.core.common.TimeSpec.todayIso() }
    val todayTasks = remember(state.tasks, todayIso) {
        state.tasks.filter { it.scheduledDate.isBlank() || it.scheduledDate == todayIso }
    }
    val doneCount = todayTasks.count { it.completed }
    val unfinishedTodayCount = todayTasks.count { !it.completed }
    val completionRatio = if (todayTasks.isEmpty()) 0f else doneCount / todayTasks.size.toFloat()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = "日常任务",
            subtitle = "待办排程 · 习惯打卡 · 月度日历统计",
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = {
                        addDialogTargetDate = todayIso
                        showAddDialog = true
                    },
                    modifier = Modifier.testTag("tasks_add_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "新增任务", tint = MintDeep)
                }
            }
        )

        DayOsSegmentedTabs(
            tabs = listOf("今日待办", "习惯打卡", "月度日历"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (selectedTab != 2) {
                item {
                    DayOsCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("今日执行进度", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                Text("已完成 $doneCount / ${todayTasks.size} 项任务", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            Text(
                                text = "${(completionRatio * 100).toInt()}%",
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = MintDeep
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { completionRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = MintPrimary,
                            trackColor = Color(0xFFE5EFF5),
                            strokeCap = StrokeCap.Round
                        )
                        if (unfinishedTodayCount > 0) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                onClick = { selectedTab = 2 },
                                shape = RoundedCornerShape(12.dp),
                                color = StatusWarnBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("tasks_open_calendar_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "今日还有 $unfinishedTodayCount 项未完成，点此查看月度日历与一键顺延 →",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StatusWarn
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            PriorityChip("全部", priorityFilter == null) { priorityFilter = null }
                        }
                        items(TaskPriority.entries) { p ->
                            PriorityChip(p.label, priorityFilter == p) { priorityFilter = p }
                        }
                    }
                }

                val filtered = todayTasks.filter { priorityFilter == null || it.priority == priorityFilter }
                items(filtered, key = { it.id }) { task ->
                    val (pColor, pBg) = when (task.priority) {
                        TaskPriority.HIGH -> StatusDanger to StatusDangerBg
                        TaskPriority.MEDIUM -> StatusWarn to StatusWarnBg
                        TaskPriority.LOW -> SkyDeep to SkySoft
                    }
                    DayOsCard(
                        onClick = { viewModel.toggleTask(task.id) },
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.testTag("task_card_${task.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (task.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = if (task.completed) "已完成" else "未完成",
                                tint = if (task.completed) MintPrimary else TextMuted,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = if (task.completed) TextMuted else TextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(task.timeLabel, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Icon(Icons.Default.Repeat, contentDescription = null, tint = TextMuted, modifier = Modifier.size(12.dp))
                                        Text(task.repeatRule, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    if (task.reminderEnabled) {
                                        Icon(Icons.Default.NotificationsActive, contentDescription = "已设提醒", tint = MintPrimary, modifier = Modifier.size(13.dp))
                                    }
                                }
                            }
                            DayOsStatusBadge(task.priority.label.removeSuffix("优先级"), pColor, pBg)
                        }
                    }
                }
            } else if (selectedTab == 1) {
                items(state.habits, key = { it.id }) { habit ->
                    DayOsCard(
                        onClick = { viewModel.toggleHabit(habit.id) },
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.testTag("habit_card_${habit.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (habit.completedToday) MintSoft else CanvasWhite),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = if (habit.completedToday) MintPrimary else TextMuted
                                    )
                                }
                                Column {
                                    Text(habit.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(
                                        "${habit.targetLabel} · 连续坚持 ${habit.streakDays} 天",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            DayOsStatusBadge(
                                text = if (habit.completedToday) "已打卡" else "点击打卡",
                                textColor = if (habit.completedToday) Color.White else MintDeep,
                                backgroundColor = if (habit.completedToday) MintPrimary else MintSoft
                            )
                        }
                    }
                }
            } else {
                item {
                    TaskMonthlyCalendarSection(
                        state = state,
                        viewModel = viewModel,
                        onRequestAddTaskForDate = { targetDate ->
                            addDialogTargetDate = targetDate
                            showAddDialog = true
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var time by remember { mutableStateOf("20:00") }
        var category by remember { mutableStateOf("效率") }
        var priorityIdx by remember { mutableIntStateOf(1) }
        var repeatRule by remember { mutableStateOf("每日重复") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = CardWhite,
            title = { Text("新建任务 ($addDialogTargetDate)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("任务标题") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = time,
                            onValueChange = { time = it },
                            label = { Text("时间安排") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = category,
                            onValueChange = { category = it },
                            label = { Text("分类") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    DayOsSegmentedTabs(
                        tabs = listOf("高", "中", "低"),
                        selectedIndex = priorityIdx,
                        onSelect = { priorityIdx = it }
                    )
                    OutlinedTextField(
                        value = repeatRule,
                        onValueChange = { repeatRule = it },
                        label = { Text("重复规则（如：仅今日 / 每日重复）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val t = title.ifBlank { "晚间 20 分钟计划回顾" }
                    if (addDialogTargetDate == todayIso) {
                        viewModel.addTask(t, category, time, TaskPriority.entries[priorityIdx], repeatRule)
                    } else {
                        viewModel.addTaskForDate(addDialogTargetDate, t, category, time, TaskPriority.entries[priorityIdx], repeatRule)
                    }
                    showAddDialog = false
                }) {
                    Text("创建", color = MintDeep)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("取消", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun PriorityChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MintPrimary else CardWhite,
        border = BorderStroke(1.dp, if (selected) MintPrimary else CardBorder)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.White else TextSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}
