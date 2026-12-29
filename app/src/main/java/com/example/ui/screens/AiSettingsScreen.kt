package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.ChannelIntegrationConfig
import com.example.data.DayOsUiState
import com.example.data.ModelEndpointConfig
import com.example.data.ModelProviderType
import com.example.data.ModelRole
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
import com.example.ui.theme.SkyDeep
import com.example.ui.theme.SkySoft
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel
import java.util.Locale

@Composable
fun AiSettingsScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onBack: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingModel by remember { mutableStateOf<ModelEndpointConfig?>(null) }
    var editingChannel by remember { mutableStateOf<ChannelIntegrationConfig?>(null) }
    var showAddMemoryDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = "AI 引擎与模型中心",
            subtitle = "自定义模型 · MOSS-Live · 向量记忆 · 飞书/微信 Claw",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                DayOsSegmentedTabs(
                    tabs = listOf("模型接口", "记忆向量", "权限矩阵", "外部通道"),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it }
                )
            }

            when (selectedTab) {
                0 -> {
                    items(state.aiSettings.models, key = { it.role.name }) { cfg ->
                        DayOsCard {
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
                                        Text(cfg.role.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        DayOsStatusBadge(
                                            text = cfg.providerType.label,
                                            textColor = if (cfg.providerType == ModelProviderType.LOCAL) MintDeep else SkyDeep,
                                            backgroundColor = if (cfg.providerType == ModelProviderType.LOCAL) MintSoft else SkySoft
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(cfg.role.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                DayOsStatusBadge(
                                    text = if (cfg.connected) "已连通 ${cfg.latencyMs}ms" else "未连通",
                                    textColor = if (cfg.connected) StatusSuccess else StatusDanger,
                                    backgroundColor = if (cfg.connected) StatusSuccessBg else StatusDangerBg
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CanvasWhite,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text("模型：${cfg.modelName.ifBlank { "未填写" }}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily), color = TextPrimary)
                                    Text("地址：${cfg.baseUrl.ifBlank { "未填写" }}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily), color = TextSecondary)
                                    Text(
                                        text = "状态：${cfg.lastTestedNote}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (cfg.connected) MintDeep else StatusDanger
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DayOsSecondaryButton(
                                    text = "编辑配置",
                                    onClick = { editingModel = cfg },
                                    modifier = Modifier.weight(1f)
                                )
                                DayOsPrimaryButton(
                                    text = "连接测试",
                                    icon = Icons.Default.NetworkCheck,
                                    onClick = { viewModel.testModelConnection(cfg.role) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("test_model_${cfg.role.name}")
                                )
                            }
                        }
                    }

                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = StatusWarnBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(Icons.Default.CloudOff, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(18.dp))
                                Text(
                                    text = "外部模型传输透明承诺：API Key 保存在本机 Keystore 加密存储区；启用第三方接口时，系统会在对话前明确提示发送的数据摘要范围。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF92400E)
                                )
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        DayOsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.Memory, contentDescription = null, tint = MintPrimary)
                                    Text("本地向量数据库", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                }
                                DayOsStatusBadge("${state.aiSettings.vectorDimension} 维", SkyDeep, SkySoft)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("向量分片：${state.aiSettings.vectorChunkCount} 条", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Text("本地占用：${String.format(Locale.US, "%.1f", state.aiSettings.vectorStorageMb)} MB", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            DayOsSecondaryButton(
                                text = "重建本地向量索引",
                                icon = Icons.Default.Refresh,
                                onClick = { viewModel.rebuildVectorIndex() },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("rebuild_vector_button")
                            )
                        }
                    }

                    item {
                        DayOsCard {
                            Text("上下文窗口与注入策略", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("单次上下文预算", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Text(
                                    "${state.aiSettings.contextTokenBudget} tokens",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MintDeep
                                )
                            }
                            Slider(
                                value = state.aiSettings.contextTokenBudget.toFloat(),
                                onValueChange = { viewModel.updateContextSettings(tokenBudget = it.toInt()) },
                                valueRange = 2048f..32768f,
                                colors = SliderDefaults.colors(thumbColor = MintPrimary, activeTrackColor = MintPrimary)
                            )
                            AiContextSwitchRow("自动注入身体与睡眠摘要", state.aiSettings.injectBodyContext) {
                                viewModel.updateContextSettings(injectBody = it)
                            }
                            AiContextSwitchRow("自动注入周/月计划状态", state.aiSettings.injectPlanContext) {
                                viewModel.updateContextSettings(injectPlan = it)
                            }
                            AiContextSwitchRow("自动注入资产摘要（默认关闭）", state.aiSettings.injectAssetContext) {
                                viewModel.updateContextSettings(injectAsset = it)
                            }
                            AiContextSwitchRow("调用外部模型前提示传输范围", state.aiSettings.showTransferDisclosure) {
                                viewModel.updateContextSettings(showTransferDisclosure = it)
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("AI 长期记忆 (${state.aiSettings.memories.size})", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            TextButton(onClick = { showAddMemoryDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = null, tint = MintDeep, modifier = Modifier.size(18.dp))
                                Text("新增记忆", color = MintDeep)
                            }
                        }
                    }

                    items(state.aiSettings.memories, key = { it.id }) { mem ->
                        DayOsCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    DayOsStatusBadge(mem.category, MintDeep, MintSoft)
                                    Text(mem.updatedAt, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                }
                                Row {
                                    IconButton(onClick = { viewModel.toggleMemoryPin(mem.id) }) {
                                        Icon(
                                            imageVector = Icons.Default.PushPin,
                                            contentDescription = "置顶记忆",
                                            tint = if (mem.pinned) MintPrimary else TextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deleteMemory(mem.id) }) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "删除记忆",
                                            tint = StatusDanger,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            Text(mem.content, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                    }
                }

                2 -> {
                    item {
                        DayOsCard {
                            Text("AI 工具与模块权限管理", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("精细控制 AI 助手对各本地模块的读取与写入执行权限，未授权模块 AI 无法调用。", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Spacer(modifier = Modifier.height(12.dp))
                            state.aiSettings.permissions.forEach { perm ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(perm.moduleName, style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        AiPermissionTogglePill("读取", perm.canRead) {
                                            viewModel.updateModulePermission(perm.moduleId, canRead = !perm.canRead)
                                        }
                                        AiPermissionTogglePill("写入", perm.canWrite) {
                                            viewModel.updateModulePermission(perm.moduleId, canWrite = !perm.canWrite)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MintSoft,
                            border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "支持将 Day OS Agent Harness 接入飞书自定义机器人 Webhook 与微信 Claw 网关，通过真实 HTTP/HTTPS 通道发送摘要或指令（外发操作均需确认门禁）。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MintDeep,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    items(state.aiSettings.channels, key = { it.id }) { ch ->
                        DayOsCard {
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
                                        Text(ch.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        DayOsStatusBadge(
                                            text = if (ch.connected) "已连通" else "未连通",
                                            textColor = if (ch.connected) StatusSuccess else StatusDanger,
                                            backgroundColor = if (ch.connected) StatusSuccessBg else StatusDangerBg
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = if (ch.enabled) "通道已开启 · 最近状态：${ch.lastSyncedLabel}" else "通道已关闭",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                                Switch(
                                    checked = ch.enabled,
                                    onCheckedChange = { enabled ->
                                        viewModel.saveChannelIntegration(ch.id, ch.endpointUrl, "", enabled)
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = MintPrimary
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CanvasWhite,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = "地址：${ch.endpointUrl.ifBlank { "尚未配置 Webhook / 网关地址" }}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "密钥：${ch.maskedToken.ifBlank { "未填写" }}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = TextSecondary
                                    )
                                    Text(
                                        text = "探针：${ch.lastStatusNote}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (ch.connected) MintDeep else StatusDanger
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DayOsSecondaryButton(
                                    text = "编辑通道",
                                    onClick = { editingChannel = ch },
                                    modifier = Modifier.weight(1f)
                                )
                                DayOsPrimaryButton(
                                    text = "真实连通测试",
                                    icon = Icons.Default.NetworkCheck,
                                    onClick = { viewModel.testChannelIntegration(ch.id) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("test_channel_${ch.id}")
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    editingModel?.let { cfg ->
        var provider by remember(cfg) { mutableStateOf(cfg.providerType) }
        var baseUrl by remember(cfg) { mutableStateOf(cfg.baseUrl) }
        var modelName by remember(cfg) { mutableStateOf(cfg.modelName) }
        var apiKey by remember(cfg) { mutableStateOf(cfg.apiKey) }

        AlertDialog(
            onDismissRequest = { editingModel = null },
            containerColor = CardWhite,
            title = { Text("配置${cfg.role.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DayOsSegmentedTabs(
                        tabs = listOf("本地接口", "第三方接口"),
                        selectedIndex = if (provider == ModelProviderType.LOCAL) 0 else 1,
                        onSelect = { provider = if (it == 0) ModelProviderType.LOCAL else ModelProviderType.THIRD_PARTY }
                    )
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text(if (cfg.role == ModelRole.REALTIME) "WebSocket 地址 (wss://...)" else "API 地址") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (cfg.role == ModelRole.REALTIME) {
                        TextButton(
                            onClick = {
                                provider = ModelProviderType.THIRD_PARTY
                                baseUrl = "wss://api.mosi.cn/v1/realtime"
                                modelName = "moss-live-1.1"
                            }
                        ) {
                            Text("一键填入 MOSS-Live 1.1 官方接口", color = SkyDeep)
                        }
                    }
                    OutlinedTextField(
                        value = modelName,
                        onValueChange = { modelName = it },
                        label = { Text("模型名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = apiKey,
                        onValueChange = { apiKey = it },
                        label = { Text("API Key（本地安全存储）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateModelConfig(cfg.role, provider, baseUrl, apiKey, modelName)
                    editingModel = null
                }) {
                    Text("保存", color = MintDeep)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingModel = null }) {
                    Text("取消", color = TextSecondary)
                }
            }
        )
    }

    editingChannel?.let { ch ->
        var endpointUrl by remember(ch) { mutableStateOf(ch.endpointUrl) }
        var tokenInput by remember(ch) { mutableStateOf("") }
        var enabled by remember(ch) { mutableStateOf(ch.enabled) }

        AlertDialog(
            onDismissRequest = { editingChannel = null },
            containerColor = CardWhite,
            title = { Text("配置 ${ch.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = endpointUrl,
                        onValueChange = { endpointUrl = it },
                        label = { Text(if (ch.id == "feishu") "飞书 Webhook URL" else "微信 Claw 网关 URL") },
                        placeholder = {
                            Text(
                                if (ch.id == "feishu") "https://open.feishu.cn/open-apis/bot/v2/hook/..."
                                else "https://your-claw-gateway/api/send"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text(if (ch.id == "feishu") "签名密钥（选填，留空保持不变）" else "Bearer Token（留空保持不变）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    AiContextSwitchRow("启用该外部通道", enabled) { enabled = it }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveChannelIntegration(ch.id, endpointUrl.trim(), tokenInput.trim(), enabled)
                    editingChannel = null
                }) {
                    Text("保存", color = MintDeep)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingChannel = null }) {
                    Text("取消", color = TextSecondary)
                }
            }
        )
    }

    if (showAddMemoryDialog) {
        var category by remember { mutableStateOf("个人偏好") }
        var content by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddMemoryDialog = false },
            containerColor = CardWhite,
            title = { Text("写入本地长期记忆") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("记忆分类") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("记忆内容") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.addMemory(category, content.ifBlank { "偏好清淡高蛋白饮食，周三晚上固定保留 1 小时阅读。" })
                    showAddMemoryDialog = false
                }) {
                    Text("写入记忆", color = MintDeep)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddMemoryDialog = false }) {
                    Text("取消", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun AiContextSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = MintPrimary)
        )
    }
}

@Composable
private fun AiPermissionTogglePill(label: String, active: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) MintSoft else CanvasWhite,
        border = BorderStroke(1.dp, if (active) MintPrimary else CardBorder)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) MintDeep else TextMuted,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}
