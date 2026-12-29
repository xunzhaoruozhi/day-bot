package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DayOsUiState
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsMetricMiniCard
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
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun StudyTrackerScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onBack: () -> Unit
) {
    val items = state.extensions.studyItems
    var selectedItemId by remember(items) { mutableStateOf(items.firstOrNull()?.id.orEmpty()) }
    var isFocusMode by remember { mutableStateOf(true) }
    var remainingSec by remember { mutableIntStateOf(25 * 60) }
    var isRunning by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    LaunchedEffect(isRunning, isFocusMode) {
        if (!isRunning) return@LaunchedEffect
        while (isRunning && remainingSec > 0) {
            delay(1000L)
            remainingSec -= 1
        }
        if (remainingSec == 0 && isRunning) {
            isRunning = false
            if (isFocusMode && selectedItemId.isNotBlank()) {
                viewModel.logStudyPomodoro(selectedItemId, 25)
            }
            remainingSec = if (isFocusMode) 5 * 60 else 25 * 60
            isFocusMode = !isFocusMode
        }
    }

    val timerText = String.format(Locale.US, "%02d:%02d", remainingSec / 60, remainingSec % 60)
    val totalMinutes = items.sumOf { it.completedMinutes }
    val totalPomodoros = items.sumOf { it.pomodoroCount }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = "学习追踪",
            subtitle = "内置番茄专注计时 · 学科目标进度 · 本地复盘",
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("study_add_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "新增学习目标", tint = MintDeep)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Pomodoro Focus Timer Card
            item {
                DayOsCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = MintPrimary)
                            Text("番茄专注钟", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        DayOsStatusBadge(
                            text = if (isFocusMode) "专注 25 分钟" else "休息 5 分钟",
                            textColor = if (isFocusMode) MintDeep else SkyDeep,
                            backgroundColor = if (isFocusMode) MintSoft else SkySoft
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    DayOsSegmentedTabs(
                        tabs = listOf("深度专注 (25m)", "短暂休息 (5m)"),
                        selectedIndex = if (isFocusMode) 0 else 1,
                        onSelect = { idx ->
                            isRunning = false
                            isFocusMode = idx == 0
                            remainingSec = if (isFocusMode) 25 * 60 else 5 * 60
                        }
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = timerText,
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 42.sp
                            ),
                            color = if (isFocusMode) MintDeep else SkyDeep
                        )
                        val activeTitle = items.firstOrNull { it.id == selectedItemId }?.title ?: "未选择学习目标"
                        Text("当前绑定：$activeTitle", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        DayOsPrimaryButton(
                            text = if (isRunning) "暂停专注" else "开始计时",
                            icon = if (isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            onClick = { isRunning = !isRunning },
                            modifier = Modifier
                                .weight(1.2f)
                                .testTag("study_timer_toggle")
                        )
                        DayOsSecondaryButton(
                            text = "重置",
                            icon = Icons.Default.Refresh,
                            onClick = {
                                isRunning = false
                                remainingSec = if (isFocusMode) 25 * 60 else 5 * 60
                            },
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                }
            }

            // Stats Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DayOsMetricMiniCard("累计学习", "${totalMinutes}分", "${items.size} 门课程", MintDeep, MintSoft, Modifier.weight(1f))
                    DayOsMetricMiniCard("番茄总数", "$totalPomodoros 个", "高效专注", SkyDeep, SkySoft, Modifier.weight(1f))
                }
            }

            item {
                Text("学习计划清单", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
            }

            items(items, key = { it.id }) { item ->
                val isSelected = item.id == selectedItemId
                DayOsCard(
                    onClick = { selectedItemId = item.id },
                    borderColor = if (isSelected) MintPrimary else CardBorder,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isSelected) MintSoft else CanvasWhite),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.School, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(20.dp))
                            }
                            Column {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    DayOsStatusBadge(item.subject, SkyDeep, SkySoft)
                                    Text("${item.pomodoroCount} 番茄", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                        }
                        IconButton(onClick = { viewModel.deleteStudyItem(item.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "删除学习项", tint = StatusDanger, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { item.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MintPrimary,
                        trackColor = Color(0xFFE5EFF5),
                        strokeCap = StrokeCap.Round
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${item.completedMinutes} / ${item.targetMinutes} 分钟 (${(item.progress * 100).toInt()}%)",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = MintDeep
                        )
                        TextButton(onClick = { viewModel.logStudyPomodoro(item.id, 25) }) {
                            Text("+ 记录 1 番茄 (25分)", color = SkyDeep)
                        }
                    }
                    if (item.reviewNote.isNotBlank()) {
                        Text("复盘要点：${item.reviewNote}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var subject by remember { mutableStateOf("专业技能") }
        var targetMinutes by remember { mutableStateOf("180") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = CardWhite,
            title = { Text("新增学习目标") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("学习主题") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("学科 / 领域") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = targetMinutes,
                        onValueChange = { targetMinutes = it },
                        label = { Text("目标时长（分钟）") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("学习重点备注") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addStudyItem(title.ifBlank { "每日深度阅读" }, subject, targetMinutes.toIntOrNull() ?: 120, note)
                    showAddDialog = false
                }) { Text("保存", color = MintDeep) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("取消", color = TextSecondary) } }
        )
    }
}

@Composable
fun PrivateDiaryScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onBack: () -> Unit
) {
    val entries = state.extensions.diaryEntries
    val moods = listOf("全部", "平静", "开心", "专注", "疲惫", "焦虑")
    var selectedMood by remember { mutableStateOf("全部") }
    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(entries, selectedMood, searchQuery) {
        entries.filter { entry ->
            val moodOk = selectedMood == "全部" || entry.mood == selectedMood
            val q = searchQuery.trim()
            val queryOk = q.isEmpty() || entry.title.contains(q, true) || entry.content.contains(q, true) || entry.tags.contains(q, true)
            moodOk && queryOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = "私人日记",
            subtitle = "纯本地加密空间 · 情绪随记与个人沉淀",
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("diary_add_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "写一篇新日记", tint = MintDeep)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("搜索日记标题、正文或标签...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    moods.forEach { mood ->
                        val active = mood == selectedMood
                        Surface(
                            onClick = { selectedMood = mood },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) MintSoft else CardWhite,
                            border = BorderStroke(1.dp, if (active) MintPrimary else CardBorder)
                        ) {
                            Text(
                                text = mood,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) MintDeep else TextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            item {
                DayOsPrimaryButton(
                    text = "记录今日心情与随想",
                    icon = Icons.Default.Book,
                    onClick = { showAddDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            items(filtered, key = { it.id }) { entry ->
                DayOsCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            DayOsStatusBadge(
                                text = entry.mood,
                                textColor = if (entry.mood in listOf("疲惫", "焦虑")) StatusWarn else MintDeep,
                                backgroundColor = if (entry.mood in listOf("疲惫", "焦虑")) StatusWarnBg else MintSoft
                            )
                            Text("${entry.localDate} · ${entry.timeLabel}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        IconButton(onClick = { viewModel.deleteDiaryEntry(entry.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "删除日记", tint = StatusDanger, modifier = Modifier.size(18.dp))
                        }
                    }
                    Text(entry.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(entry.content, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    if (entry.tags.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("# ${entry.tags.replace(",", "  # ")}", style = MaterialTheme.typography.labelSmall, color = SkyDeep)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        var mood by remember { mutableStateOf("平静") }
        var tags by remember { mutableStateOf("生活,复盘") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = CardWhite,
            title = { Text("写一篇私人日记") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("平静", "开心", "专注", "疲惫", "焦虑").forEach { m ->
                            val sel = mood == m
                            Surface(
                                onClick = { mood = m },
                                shape = RoundedCornerShape(999.dp),
                                color = if (sel) MintSoft else CanvasWhite,
                                border = BorderStroke(1.dp, if (sel) MintPrimary else CardBorder)
                            ) {
                                Text(m, style = MaterialTheme.typography.labelMedium, color = if (sel) MintDeep else TextSecondary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                            }
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("日记标题") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("写下今天的思考与感受...") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("标签（逗号分隔）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addDiaryEntry(title.ifBlank { "今日随记" }, content.ifBlank { "保持节奏，专注当下。" }, mood, tags)
                    showAddDialog = false
                }) { Text("保存到本机", color = MintDeep) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("取消", color = TextSecondary) } }
        )
    }
}
