package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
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
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsPrimaryButton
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
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel

@Composable
fun KnowledgeBaseScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onBack: () -> Unit
) {
    val notes = state.extensions.knowledgeNotes
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("全部") }
    var showAddDialog by remember { mutableStateOf(false) }

    val categories = remember(notes) {
        listOf("全部") + notes.map { it.category }.distinct()
    }

    val filtered = remember(notes, searchQuery, selectedCategory) {
        notes.filter { note ->
            val catOk = selectedCategory == "全部" || note.category == selectedCategory
            val q = searchQuery.trim()
            val queryOk = q.isEmpty() || note.title.contains(q, true) || note.content.contains(q, true) || note.tags.contains(q, true)
            catOk && queryOk
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = "个人知识库",
            subtitle = "本地知识卡片 · 一键同步至 AI 长期记忆库",
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("kb_add_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "新建知识卡片", tint = MintDeep)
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
                    placeholder = { Text("检索本地知识卡片、关键词或标签...") },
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
                    categories.forEach { cat ->
                        val active = cat == selectedCategory
                        Surface(
                            onClick = { selectedCategory = cat },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) MintSoft else CardWhite,
                            border = BorderStroke(1.dp, if (active) MintPrimary else CardBorder)
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) MintDeep else TextSecondary,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            items(filtered, key = { it.id }) { note ->
                DayOsCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            DayOsStatusBadge(note.category, SkyDeep, SkySoft)
                            Text(note.updatedLabel, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        Row {
                            IconButton(onClick = { viewModel.toggleKnowledgePin(note.id) }) {
                                Icon(
                                    Icons.Default.PushPin,
                                    contentDescription = "置顶知识卡片",
                                    tint = if (note.pinned) MintPrimary else TextMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(onClick = { viewModel.deleteKnowledgeNote(note.id) }) {
                                Icon(
                                    Icons.Default.DeleteOutline,
                                    contentDescription = "删除知识卡片",
                                    tint = StatusDanger,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    Text(note.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(note.content, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (note.tags.isNotBlank()) "# ${note.tags.replace(",", "  # ")}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            onClick = { viewModel.syncKnowledgeNoteToAiMemory(note) },
                            shape = RoundedCornerShape(999.dp),
                            color = MintSoft,
                            modifier = Modifier.testTag("kb_sync_ai_${note.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MintDeep, modifier = Modifier.size(14.dp))
                                Text("同步到 AI 记忆", style = MaterialTheme.typography.labelSmall, color = MintDeep)
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("方法论") }
        var content by remember { mutableStateOf("") }
        var tags by remember { mutableStateOf("笔记") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = CardWhite,
            title = { Text("新建本地知识卡片") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("知识标题") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("分类（如：营养学、技术、财务）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("核心要点正文") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("标签（逗号分隔）") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addKnowledgeNote(title.ifBlank { "未命名知识卡片" }, category, content.ifBlank { "记录关键结论以便后续检索。" }, tags)
                    showAddDialog = false
                }) { Text("保存", color = MintDeep) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("取消", color = TextSecondary) } }
        )
    }
}

@Composable
fun ProjectBoardScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onBack: () -> Unit
) {
    val projects = state.extensions.projectItems
    var filterTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(projects, filterTab) {
        when (filterTab) {
            1 -> projects.filter { it.status == "进行中" }
            2 -> projects.filter { it.status == "计划中" }
            3 -> projects.filter { it.status == "已完成" }
            else -> projects
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = "项目管理",
            subtitle = "个人多阶段项目 · 里程碑勾选自动算进度",
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("proj_add_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "创建新项目", tint = MintDeep)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                DayOsSegmentedTabs(
                    tabs = listOf("全部", "进行中", "计划中", "已完成"),
                    selectedIndex = filterTab,
                    onSelect = { filterTab = it }
                )
            }

            item {
                DayOsPrimaryButton(
                    text = "创建新个人项目",
                    icon = Icons.Default.Add,
                    onClick = { showAddDialog = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            items(filtered, key = { it.id }) { proj ->
                val doneBadge = proj.status == "已完成"
                DayOsCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(proj.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                DayOsStatusBadge(
                                    text = proj.status,
                                    textColor = if (doneBadge) StatusSuccess else MintDeep,
                                    backgroundColor = if (doneBadge) StatusSuccessBg else MintSoft
                                )
                            }
                            if (proj.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(proj.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                        IconButton(onClick = { viewModel.deleteProjectItem(proj.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "删除项目", tint = StatusDanger, modifier = Modifier.size(18.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("截止日期：${proj.deadlineDate}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        Text(
                            text = "${proj.progressPercent}%",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                            color = MintDeep
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (proj.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (doneBadge) StatusSuccess else SkyAccent,
                        trackColor = Color(0xFFE5EFF5),
                        strokeCap = StrokeCap.Round
                    )

                    if (proj.milestones.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            proj.milestones.forEachIndexed { idx, ms ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { viewModel.toggleProjectMilestone(proj.id, idx) }
                                        .padding(vertical = 8.dp, horizontal = 4.dp)
                                        .testTag("proj_milestone_${proj.id}_$idx"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (ms.done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = if (ms.done) "已完成" else "未完成",
                                        tint = if (ms.done) MintPrimary else TextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = ms.label,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textDecoration = if (ms.done) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = if (ms.done) TextMuted else TextPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    if (showAddDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var deadline by remember { mutableStateOf("2027-03-31") }
        var milestonesText by remember { mutableStateOf("需求梳理\n核心执行\n复盘交付") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = CardWhite,
            title = { Text("创建个人项目") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("项目名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("目标简介") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = deadline, onValueChange = { deadline = it }, label = { Text("目标截止日期") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = milestonesText,
                        onValueChange = { milestonesText = it },
                        label = { Text("里程碑步骤（每行一项）") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val steps = milestonesText.lines().map { it.trim() }.filter { it.isNotBlank() }
                    viewModel.addProjectItem(title.ifBlank { "新个人项目" }, desc, deadline, steps)
                    showAddDialog = false
                }) { Text("创建", color = MintDeep) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("取消", color = TextSecondary) } }
        )
    }
}
