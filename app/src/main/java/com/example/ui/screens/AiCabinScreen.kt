package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.device.ScreenCaptureCoordinator
import com.example.data.AiAttachment
import com.example.data.AiChatSession
import com.example.data.AiMessage
import com.example.data.DayOsUiState
import com.example.data.PendingSensitiveAction
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsStatusBadge
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.DayOsHeroGradient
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
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiCabinScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onBack: () -> Unit,
    onOpenRealtimeVoice: () -> Unit,
    onOpenDevicePermissions: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onOpenPlanMaintenance: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val screenShareState by ScreenCaptureCoordinator.state.collectAsState()

    var inputText by remember { mutableStateOf("") }
    var pendingAttachment by remember { mutableStateOf<AiAttachment?>(null) }
    var showSessionSheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<AiChatSession?>(null) }
    var renameText by remember { mutableStateOf("") }

    val activeSession = state.cabinSessions.firstOrNull { it.id == state.activeCabinSessionId }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = viewModel.copyMealPhotoUri(uri)
                if (savedPath.isNotBlank()) {
                    pendingAttachment = AiAttachment("IMAGE", "已选图片", savedPath)
                }
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingAttachment = AiAttachment("FILE", uri.lastPathSegment?.substringAfterLast('/') ?: "本地文件", uri.toString())
        }
    }

    val screenProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            viewModel.startScreenShare(res.resultCode, res.data!!)
        }
    }

    LaunchedEffect(state.cabinMessages.size, state.streamingReplyText) {
        val totalItems = state.cabinMessages.size + if (state.isStreamingReply) 1 else 0
        if (totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
            .imePadding()
    ) {
        // Top Bar
        Surface(color = CardWhite, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("cabin_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = TextPrimary)
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showSessionSheet = true }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = activeSession?.title ?: "AI 小屋",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(6.dp))
                        DayOsStatusBadge(
                            text = "${state.aiSettings.harnessToolCount} 工具",
                            textColor = MintDeep,
                            backgroundColor = MintSoft
                        )
                    }
                    Text(
                        text = "点击切换历史会话 · 共用底层记忆与本机工具",
                        fontSize = 11.sp,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { showSessionSheet = true }, modifier = Modifier.testTag("cabin_sessions_button")) {
                    Icon(Icons.Default.Forum, contentDescription = "历史会话", tint = MintPrimary)
                }
                IconButton(onClick = onOpenRealtimeVoice, modifier = Modifier.testTag("cabin_voice_button")) {
                    Icon(Icons.Default.GraphicEq, contentDescription = "实时语音", tint = SkyAccent)
                }
                IconButton(onClick = onOpenDevicePermissions, modifier = Modifier.testTag("cabin_permissions_button")) {
                    Icon(Icons.Default.Security, contentDescription = "设备权限", tint = TextSecondary)
                }
            }
        }

        // Sensitive Action Confirmation Banner
        AnimatedVisibility(visible = state.pendingSensitiveAction != null) {
            state.pendingSensitiveAction?.let { pending ->
                SensitiveActionBanner(
                    action = pending,
                    onApprove = { viewModel.approveSensitiveAction() },
                    onReject = { viewModel.rejectSensitiveAction() }
                )
            }
        }

        val runningCount = state.backgroundJobs.count { it.status == "RUNNING" || it.status == "WAITING_CONFIRMATION" }
        if (runningCount > 0) {
            Surface(
                color = SkySoft,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenRealtimeVoice() }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Build, contentDescription = null, tint = SkyDeep, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Lookout 后台 Agent 正在并行处理 $runningCount 项任务 · 点击查看或人工接管",
                        fontSize = 12.sp,
                        color = SkyDeep,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.cabinMessages.isEmpty()) {
                item {
                    CabinWelcomeHero(
                        onOpenVoice = onOpenRealtimeVoice,
                        onOpenSettings = onOpenAiSettings,
                        onQuickPrompt = { prompt -> viewModel.sendCabinMessage(prompt) }
                    )
                }
            }

            items(state.cabinMessages, key = { it.id }) { msg ->
                CabinMessageBubble(
                    message = msg,
                    onExecuteAction = { viewModel.executeAiActionCard(msg.id, onOpenPlanMaintenance) }
                )
            }

            if (state.isStreamingReply) {
                item(key = "streaming_bubble") {
                    StreamingAssistantBubble(text = state.streamingReplyText)
                }
            }
        }

        // Quick Prompt Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "查看本机型号、电量与内存",
                "打开拼多多，找100元以内的蓝牙耳机对比价格和评价",
                "列出授权目录文件",
                "帮我分析负债与3%违约金"
            ).forEach { chip ->
                Surface(
                    color = CardWhite,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    modifier = Modifier.clickable { viewModel.sendCabinMessage(chip) }
                ) {
                    Text(
                        text = chip,
                        fontSize = 12.sp,
                        color = TextSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        // Polished Composer Bar
        Surface(
            color = CardWhite,
            shadowElevation = 6.dp,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                pendingAttachment?.let { att ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MintSoft)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (att.type) {
                                "SCREEN" -> Icons.Default.ScreenShare
                                "IMAGE" -> Icons.Default.Image
                                else -> Icons.Default.AttachFile
                            },
                            contentDescription = null,
                            tint = MintDeep,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${att.label} (${att.type})",
                            fontSize = 12.sp,
                            color = MintDeep,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(
                            onClick = { pendingAttachment = null },
                            modifier = Modifier.testTag("cabin_clear_attachment")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "移除附件", tint = MintDeep, modifier = Modifier.size(16.dp))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("cabin_pick_image")
                    ) {
                        Icon(Icons.Default.Image, contentDescription = "添加图片", tint = TextSecondary)
                    }
                    IconButton(
                        onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.testTag("cabin_pick_file")
                    ) {
                        Icon(Icons.Default.AttachFile, contentDescription = "添加文件", tint = TextSecondary)
                    }
                    IconButton(
                        onClick = {
                            if (screenShareState.isActive) {
                                viewModel.captureScreenAttachmentForCabin()?.let { pendingAttachment = it }
                            } else {
                                val pm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                screenProjectionLauncher.launch(pm.createScreenCaptureIntent())
                            }
                        },
                        modifier = Modifier.testTag("cabin_capture_screen")
                    ) {
                        Icon(
                            Icons.Default.ScreenShare,
                            contentDescription = "截屏识屏",
                            tint = if (screenShareState.isActive) MintPrimary else TextSecondary
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onOpenRealtimeVoice) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = SkyDeep, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("MOSS-Live 语音", fontSize = 12.sp, color = SkyDeep, fontWeight = FontWeight.SemiBold)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("发消息、发图或下达本机设备指令...", fontSize = 14.sp, color = TextMuted) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("cabin_message_input"),
                        shape = RoundedCornerShape(24.dp),
                        maxLines = 4,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MintPrimary,
                            unfocusedBorderColor = CardBorder,
                            focusedContainerColor = Color(0xFFF8FAFC),
                            unfocusedContainerColor = Color(0xFFF8FAFC)
                        )
                    )
                    Spacer(Modifier.width(8.dp))
                    val canSend = (inputText.isNotBlank() || pendingAttachment != null) && !state.isStreamingReply
                    IconButton(
                        onClick = {
                            if (canSend) {
                                val textToSend = inputText
                                val attToSend = pendingAttachment
                                inputText = ""
                                pendingAttachment = null
                                viewModel.sendCabinMessage(textToSend, attToSend)
                            }
                        },
                        enabled = canSend,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (canSend) MintPrimary else Color(0xFFE2E8F0))
                            .testTag("cabin_send_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Send,
                            contentDescription = "发送",
                            tint = if (canSend) Color.White else TextMuted
                        )
                    }
                }
            }
        }
    }

    if (showSessionSheet) {
        var searchQuery by remember { mutableStateOf("") }
        val filtered = state.cabinSessions.filter {
            searchQuery.isBlank() ||
                it.title.contains(searchQuery, ignoreCase = true) ||
                it.previewText.contains(searchQuery, ignoreCase = true)
        }
        ModalBottomSheet(onDismissRequest = { showSessionSheet = false }, containerColor = CardWhite) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("AI 小屋历史会话", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = TextPrimary)
                    Button(
                        onClick = {
                            viewModel.createCabinSession("新对话 ${state.cabinSessions.size + 1}")
                            showSessionSheet = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("新建会话", fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("搜索历史会话标题或内容...", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { session ->
                        val isCurrent = session.id == state.activeCabinSessionId
                        Surface(
                            color = if (isCurrent) MintSoft else Color(0xFFF8FAFC),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (isCurrent) MintPrimary else CardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectCabinSession(session.id)
                                    showSessionSheet = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = session.title,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = session.previewText.ifBlank { "暂无消息" },
                                        fontSize = 12.sp,
                                        color = TextMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = {
                                    renameTarget = session
                                    renameText = session.title
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "重命名", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                }
                                if (state.cabinSessions.size > 1) {
                                    IconButton(onClick = { viewModel.deleteCabinSession(session.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "删除会话", tint = StatusDanger, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("重命名会话") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("会话名称") }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameCabinSession(target.id, renameText)
                        renameTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary)
                ) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun CabinWelcomeHero(
    onOpenVoice: () -> Unit,
    onOpenSettings: () -> Unit,
    onQuickPrompt: (String) -> Unit
) {
    DayOsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(DayOsHeroGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("欢迎来到 Day OS AI 小屋", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
                Text("共用底层 Harness Agent、长期记忆与真实设备工具", fontSize = 12.sp, color = TextSecondary)
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, contentDescription = "模型配置", tint = TextSecondary)
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onOpenVoice,
                colors = ButtonDefaults.buttonColors(containerColor = SkyAccent),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("进入实时语音", fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = { onQuickPrompt("查看本机型号、电量、网络与存储空间") },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text("读取本机状态", fontSize = 13.sp, color = MintDeep)
            }
        }
    }
}

@Composable
private fun SensitiveActionBanner(
    action: PendingSensitiveAction,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    Surface(
        color = StatusWarnBg,
        border = BorderStroke(1.dp, StatusWarn),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = StatusWarn, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("敏感操作待确认：${action.title}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF92400E))
            }
            Spacer(Modifier.height(4.dp))
            Text(action.detail, fontSize = 12.sp, color = Color(0xFF78350F))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onApprove,
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).testTag("sensitive_approve_button")
                ) { Text("确认执行", fontSize = 12.sp) }
                OutlinedButton(
                    onClick = onReject,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).testTag("sensitive_reject_button")
                ) { Text("取消 / 人工接管", fontSize = 12.sp, color = Color(0xFFB45309)) }
            }
        }
    }
}

@Composable
private fun CabinMessageBubble(
    message: AiMessage,
    onExecuteAction: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = if (message.isUser) MintPrimary else CardWhite,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (message.isUser) 18.dp else 4.dp,
                bottomEnd = if (message.isUser) 4.dp else 18.dp
            ),
            shadowElevation = if (message.isUser) 0.dp else 1.dp,
            border = if (message.isUser) null else BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth(0.88f)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                message.attachment?.let { att ->
                    DayOsStatusBadge(
                        text = "[${att.type}] ${att.label}",
                        textColor = if (message.isUser) Color.White else SkyDeep,
                        backgroundColor = if (message.isUser) Color.White.copy(alpha = 0.22f) else SkySoft
                    )
                    Spacer(Modifier.height(6.dp))
                }

                if (!message.isUser && message.toolSteps.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFF8FAFC))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        message.toolSteps.forEach { step ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Build, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = "${step.moduleName}：${step.actionDesc}",
                                    fontSize = 11.sp,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Text(
                    text = message.text,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = if (message.isUser) Color.White else TextPrimary
                )

                message.actionCard?.let { card ->
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onExecuteAction,
                        enabled = !card.executed,
                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (card.executed) "已执行 · ${card.title}" else card.title, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingAssistantBubble(text: String) {
    Surface(
        color = CardWhite,
        shape = RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp),
        border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth(0.88f)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("AI 小屋正在思考并流式输出...", fontSize = 11.sp, color = MintDeep, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                text = text.ifBlank { "正在调用本机工具与记忆库..." },
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = TextPrimary
            )
        }
    }
}
