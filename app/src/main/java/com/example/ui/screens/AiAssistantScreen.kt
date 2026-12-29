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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AiMessage
import com.example.data.DayOsUiState
import com.example.data.ModelProviderType
import com.example.data.ModelRole
import com.example.ui.components.DayOsRobotAvatar
import com.example.ui.components.DayOsStatusBadge
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.DayOsPrimaryGradient
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MintDeep
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.MintSoft
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SkyDeep
import com.example.ui.theme.SkySoft
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel

@Composable
fun AiAssistantScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onOpenMaintenance: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAiCabin: () -> Unit = {},
    onOpenRealtimeVoice: () -> Unit = {},
    onOpenDevicePermissions: () -> Unit = {}
) {
    var inputText by remember { mutableStateOf("") }
    var showContextDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val chatModel = state.aiSettings.models.firstOrNull { it.role == ModelRole.CHAT }

    LaunchedEffect(state.aiMessages.size) {
        if (state.aiMessages.isNotEmpty()) {
            listState.animateScrollToItem(state.aiMessages.lastIndex)
        }
    }

    val quickPrompts = listOf(
        "今晚聚餐，帮我评估计划调整",
        "分析近期身体与睡眠状态",
        "汇总本月预算与资产负债",
        "帮我规划今晚的高效任务"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        // AI Assistant Top Header
        Surface(
            color = CardWhite,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    DayOsRobotAvatar(size = 42.dp)
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Day OS AI 助手", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            DayOsStatusBadge(
                                text = if (chatModel?.providerType == ModelProviderType.LOCAL) "本地引擎" else "自定义接口",
                                textColor = MintDeep,
                                backgroundColor = MintSoft
                            )
                        }
                        Text(
                            text = "Harness · ${state.aiSettings.harnessToolCount} 项工具 · ${state.aiSettings.memories.size} 条记忆",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = TextSecondary
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showContextDialog = true },
                        modifier = Modifier.testTag("ai_context_info_button")
                    ) {
                        Icon(Icons.Default.Security, contentDescription = "上下文与数据传输说明", tint = SkyDeep)
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("ai_open_engine_settings_button")
                    ) {
                        Icon(Icons.Default.Tune, contentDescription = "AI 引擎与模型配置", tint = MintDeep)
                    }
                }
            }
        }

        // Quick Launch Strip for AI Cabin, MOSS-Live Voice & Device Permissions
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Surface(
                    onClick = onOpenAiCabin,
                    shape = RoundedCornerShape(14.dp),
                    color = MintSoft,
                    border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("ai_open_cabin_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Forum, contentDescription = null, tint = MintDeep, modifier = Modifier.size(16.dp))
                        Text("进入 AI 小屋", style = MaterialTheme.typography.labelMedium, color = MintDeep)
                    }
                }
            }
            item {
                Surface(
                    onClick = onOpenRealtimeVoice,
                    shape = RoundedCornerShape(14.dp),
                    color = SkySoft,
                    border = BorderStroke(1.dp, SkyAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("ai_open_voice_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = SkyDeep, modifier = Modifier.size(16.dp))
                        Text("MOSS-Live 语音", style = MaterialTheme.typography.labelMedium, color = SkyDeep)
                    }
                }
            }
            item {
                Surface(
                    onClick = onOpenDevicePermissions,
                    shape = RoundedCornerShape(14.dp),
                    color = CardWhite,
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.testTag("ai_open_device_perm_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        Text("设备权限中心", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }
                }
            }
        }

        // Sensitive Action Confirmation Gate Banner
        state.pendingSensitiveAction?.let { pending ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = StatusWarnBg,
                border = BorderStroke(1.dp, StatusWarn.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.WarningAmber, contentDescription = null, tint = StatusWarn, modifier = Modifier.size(18.dp))
                        Text("敏感操作待确认：${pending.title}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    }
                    Text(pending.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { viewModel.rejectSensitiveAction() }, modifier = Modifier.weight(1f)) {
                            Text("取消")
                        }
                        Button(
                            onClick = { viewModel.approveSensitiveAction() },
                            colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("确认执行", color = Color.White)
                        }
                    }
                }
            }
        }

        // Messages list
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(state.aiMessages, key = { it.id }) { msg ->
                AiChatBubble(
                    message = msg,
                    onExecuteAction = {
                        viewModel.executeAiActionCard(msg.id, onOpenMaintenance)
                    }
                )
            }
        }

        // Quick cross-module prompt chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(quickPrompts) { prompt ->
                Surface(
                    onClick = { viewModel.sendAiMessage(prompt) },
                    shape = RoundedCornerShape(999.dp),
                    color = CardWhite,
                    border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.35f)),
                    modifier = Modifier.testTag("ai_quick_prompt")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(14.dp))
                        Text(prompt, style = MaterialTheme.typography.labelMedium, color = MintDeep)
                    }
                }
            }
        }

        // Refined Floating Pill Composer Dock
        val canSend = inputText.isNotBlank()
        fun submitMessage() {
            if (inputText.isNotBlank()) {
                viewModel.sendAiMessage(inputText.trim())
                inputText = ""
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(CanvasWhite)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = CardWhite,
                border = BorderStroke(
                    width = if (canSend) 1.5.dp else 1.dp,
                    color = if (canSend) MintPrimary.copy(alpha = 0.65f) else CardBorder
                ),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = if (canSend) MintPrimary else TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = "对 Day OS 说点什么，如记录体重、调整计划...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted,
                                maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                            cursorBrush = SolidColor(MintPrimary),
                            maxLines = 4,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitMessage() }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_chat_input")
                        )
                    }
                    Surface(
                        onClick = { submitMessage() },
                        enabled = canSend,
                        shape = CircleShape,
                        color = Color.Transparent,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ai_send_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(
                                    if (canSend) DayOsPrimaryGradient
                                    else androidx.compose.ui.graphics.Brush.linearGradient(
                                        listOf(Color(0xFFE2E8F0), Color(0xFFE2E8F0))
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "发送消息",
                                tint = if (canSend) Color.White else TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showContextDialog) {
        val allowedRead = state.aiSettings.permissions.filter { it.canRead }.joinToString("、") { it.moduleName }
        AlertDialog(
            onDismissRequest = { showContextDialog = false },
            containerColor = CardWhite,
            title = { Text("当前上下文与数据传输范围") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "当前对话模型：${chatModel?.modelName} (${chatModel?.providerType?.label})",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "已授权读取模块：$allowedRead",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Surface(shape = RoundedCornerShape(12.dp), color = MintSoft) {
                        Text(
                            text = if (chatModel?.providerType == ModelProviderType.LOCAL) {
                                "所有推理与向量检索均在本机完成，零数据外传。"
                            } else {
                                "调用第三方接口时，仅发送您当前对话与已勾选模块的脱敏摘要，不会上传未授权资产明细。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MintDeep,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showContextDialog = false }) {
                    Text("知道了", color = MintDeep)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showContextDialog = false
                    onOpenSettings()
                }) {
                    Text("管理权限与接口", color = SkyDeep)
                }
            }
        )
    }
}

@Composable
private fun AiChatBubble(
    message: AiMessage,
    onExecuteAction: () -> Unit
) {
    if (message.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                    .background(DayOsPrimaryGradient)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(0.94f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                color = CardWhite,
                border = BorderStroke(1.dp, CardBorder),
                shadowElevation = 1.dp
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    if (message.toolSteps.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CanvasWhite,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Default.Memory, contentDescription = null, tint = SkyAccent, modifier = Modifier.size(14.dp))
                                    Text("跨模块协同调用", style = MaterialTheme.typography.labelSmall, color = SkyDeep)
                                }
                                message.toolSteps.forEach { step ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(13.dp))
                                        Text(
                                            text = "[${step.moduleName}] ${step.actionDesc}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )

                    message.actionCard?.let { card ->
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            onClick = { if (!card.executed) onExecuteAction() },
                            shape = RoundedCornerShape(14.dp),
                            color = if (card.executed) CanvasWhite else MintSoft,
                            border = BorderStroke(
                                1.dp,
                                if (card.executed) CardBorder else MintPrimary.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_action_card_${card.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (card.executed) StatusSuccess else MintPrimary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (card.executed) Icons.Default.CheckCircle else Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (card.executed) "${card.title}（已执行）" else card.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (card.executed) TextSecondary else MintDeep
                                    )
                                    Text(card.subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = message.timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }
    }
}
