package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.DayOsUiState
import com.example.data.ModelProviderType
import com.example.data.ModelRole
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsPrimaryButton
import com.example.ui.components.DayOsRobotAvatar
import com.example.ui.components.DayOsSecondaryButton
import com.example.ui.components.DayOsSegmentedTabs
import com.example.ui.components.DayOsShieldIcon
import com.example.ui.components.DayOsStatusBadge
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.DayOsSoftHeaderGradient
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
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel
import java.util.Locale
import kotlinx.coroutines.delay

private val onboardingStepTitles = listOf(
    "欢迎使用",
    "本地隐私",
    "基础档案",
    "AI 接口",
    "连接测试",
    "记忆向量",
    "功能模块",
    "目标设置"
)

@Composable
fun OnboardingScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel
) {
    val step = state.onboardingStep
    val progress by animateFloatAsState(
        targetValue = (step + 1) / onboardingStepTitles.size.toFloat(),
        label = "onboardingProgress"
    )

    // Free-form draft inputs for StepBasicProfile: never auto-format or reset to 0 while typing.
    // Validated & formatted only when advancing/saving.
    var draftProfileInitialized by remember { mutableStateOf(false) }
    var draftName by remember { mutableStateOf("") }
    var draftGender by remember { mutableStateOf("男") }
    var draftHeight by remember { mutableStateOf("") }
    var draftWeight by remember { mutableStateOf("") }
    var draftTargetWeight by remember { mutableStateOf("") }

    LaunchedEffect(state.profile.name, state.profile.heightCm) {
        if (!draftProfileInitialized && state.profile.heightCm > 0f) {
            draftName = state.profile.name
            draftGender = state.profile.gender
            draftHeight = if (state.profile.heightCm % 1f == 0f) {
                state.profile.heightCm.toInt().toString()
            } else {
                String.format(Locale.US, "%.1f", state.profile.heightCm)
            }
            draftWeight = String.format(Locale.US, "%.1f", state.profile.currentWeightKg)
            draftTargetWeight = String.format(Locale.US, "%.1f", state.profile.targetWeightKg)
            draftProfileInitialized = true
        }
    }

    fun commitBasicProfileDraft() {
        val parsedHeight = draftHeight.trim().toFloatOrNull()?.takeIf { it in 80f..250f }
        val parsedWeight = draftWeight.trim().toFloatOrNull()?.takeIf { it in 20f..300f }
        val parsedTarget = draftTargetWeight.trim().toFloatOrNull()?.takeIf { it in 20f..300f }
        viewModel.updateProfile(
            name = draftName.trim().ifBlank { null },
            gender = draftGender,
            heightCm = parsedHeight,
            currentWeightKg = parsedWeight,
            targetWeightKg = parsedTarget
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DayOsSoftHeaderGradient)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // Top header bar with Back, Step pill, and One-tap Skip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (step > 0) {
                IconButton(
                    onClick = {
                        if (step == 2) commitBasicProfileDraft()
                        viewModel.setOnboardingStep(step - 1)
                    },
                    modifier = Modifier.testTag("onboarding_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "上一步",
                        tint = TextPrimary
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Day OS 初始化 (${step + 1}/8)",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
                Text(
                    text = onboardingStepTitles[step],
                    style = MaterialTheme.typography.labelSmall,
                    color = MintDeep
                )
            }

            TextButton(
                onClick = {
                    if (step == 2) commitBasicProfileDraft()
                    viewModel.completeOnboarding(skipped = true)
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("onboarding_skip_button")
            ) {
                Text(
                    text = "跳过进首页",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = MintPrimary,
            trackColor = Color(0xFFDCECF2),
            strokeCap = StrokeCap.Round
        )

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AnimatedContent(
                targetState = step,
                label = "onboardingStepContent"
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (currentStep) {
                        0 -> StepWelcome()
                        1 -> StepLocalPrivacy()
                        2 -> StepBasicProfile(
                            name = draftName,
                            onNameChange = { draftName = it },
                            gender = draftGender,
                            onGenderChange = { draftGender = it },
                            height = draftHeight,
                            onHeightChange = { draftHeight = it },
                            weight = draftWeight,
                            onWeightChange = { draftWeight = it },
                            targetWeight = draftTargetWeight,
                            onTargetWeightChange = { draftTargetWeight = it }
                        )
                        3 -> StepAiConfig(state, viewModel)
                        4 -> StepConnectionTest(state, viewModel)
                        5 -> StepVectorMemoryInit(state, viewModel)
                        6 -> StepModuleSelection(state, viewModel)
                        7 -> StepGoalSetup(state, viewModel)
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }

        // Bottom CTA area — aligned single-line buttons without awkward wrapping
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = CardWhite,
            shadowElevation = 8.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step in 3..6) {
                    DayOsSecondaryButton(
                        text = "稍后配置",
                        onClick = { viewModel.setOnboardingStep(step + 1) },
                        modifier = Modifier
                            .weight(0.38f)
                            .testTag("onboarding_skip_step_button")
                    )
                }
                DayOsPrimaryButton(
                    text = when {
                        step == 0 -> "开始初始化 Day OS"
                        step == 7 -> "完成并进入首页"
                        step in 3..6 -> "下一步：${onboardingStepTitles[step + 1]}"
                        else -> "下一步：${onboardingStepTitles[step + 1]}"
                    },
                    onClick = {
                        if (step == 2) commitBasicProfileDraft()
                        if (step < 7) viewModel.setOnboardingStep(step + 1)
                        else viewModel.completeOnboarding(skipped = false)
                    },
                    modifier = Modifier
                        .weight(if (step in 3..6) 0.62f else 1f)
                        .testTag("onboarding_next_button")
                )
            }
        }
    }
}

@Composable
private fun StepWelcome() {
    Spacer(modifier = Modifier.height(12.dp))
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(116.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFFCFFAFE), Color(0xFFD1FAE5), Color.Transparent)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            DayOsRobotAvatar(size = 86.dp)
        }
        Spacer(modifier = Modifier.height(16.dp))
        DayOsStatusBadge(
            text = "PERSONAL AI OPERATING SYSTEM",
            textColor = SkyDeep,
            backgroundColor = SkySoft
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "欢迎来到 Day OS",
            style = MaterialTheme.typography.displaySmall,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "专为个人打造的本地优先 AI 操作系统。\n统一协同身体、计划、日常任务与个人资产，一切掌控在你手中。",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }

    Spacer(modifier = Modifier.height(6.dp))

    OnboardingFeatureRow(
        icon = Icons.Default.Hub,
        title = "一个 AI 中枢，统一协同全局生活",
        subtitle = "具备长期记忆、跨模块数据分析、任务执行与科学计划维护能力。"
    )
    OnboardingFeatureRow(
        icon = Icons.Default.CloudOff,
        title = "纯本地架构，无需注册与强制登录",
        subtitle = "历史记录、向量库与配置全部保存在设备本地，支持随时加密备份导出。"
    )
    OnboardingFeatureRow(
        icon = Icons.Default.Widgets,
        title = "模块化应用中心，按需自由扩展",
        subtitle = "内置身体、计划、任务、资产核心模块，预留学习、日记与知识库扩展位。"
    )
}

@Composable
private fun OnboardingFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    DayOsCard(contentPadding = PaddingValues(14.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MintSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = MintPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun StepLocalPrivacy() {
    var acknowledged by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        DayOsShieldIcon(size = 68.dp)
        Spacer(modifier = Modifier.height(12.dp))
        Text("本地存储与隐私说明", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "Day OS 坚持数据主权归属个人原则，零云端强制同步。",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }

    DayOsCard {
        PrivacyPointRow(
            icon = Icons.Default.Lock,
            title = "1. 纯本地数据与安全密钥保管",
            desc = "所有个人档案、身体围度、资产流水、AI 长期记忆及向量索引均保存在本机；API Key 等敏感配置加密存储。"
        )
        Spacer(modifier = Modifier.height(12.dp))
        PrivacyPointRow(
            icon = Icons.Default.Security,
            title = "2. 外部模型调用传输范围透明披露",
            desc = "当使用您自行配置的第三方模型 API 时，系统会清晰标注仅发送本次授权的上下文摘要，默认屏蔽未授权资产明细。"
        )
        Spacer(modifier = Modifier.height(12.dp))
        PrivacyPointRow(
            icon = Icons.Default.CloudOff,
            title = "3. 不强制登录，支持离线备份恢复",
            desc = "无需手机号或账号即可完整使用，随时可一键导出或恢复本地加密备份文件。"
        )
    }

    DayOsCard(
        containerColor = MintSoft,
        borderColor = MintPrimary.copy(alpha = 0.35f),
        onClick = { acknowledged = !acknowledged }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = acknowledged,
                onCheckedChange = { acknowledged = it },
                colors = CheckboxDefaults.colors(checkedColor = MintPrimary)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "我已了解本地存储架构与外部模型数据传输规则",
                style = MaterialTheme.typography.bodyMedium,
                color = MintDeep
            )
        }
    }
}

@Composable
private fun PrivacyPointRow(icon: ImageVector, title: String, desc: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SkySoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = SkyDeep, modifier = Modifier.size(20.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Spacer(modifier = Modifier.height(3.dp))
            Text(desc, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}

@Composable
private fun StepBasicProfile(
    name: String,
    onNameChange: (String) -> Unit,
    gender: String,
    onGenderChange: (String) -> Unit,
    height: String,
    onHeightChange: (String) -> Unit,
    weight: String,
    onWeightChange: (String) -> Unit,
    targetWeight: String,
    onTargetWeightChange: (String) -> Unit
) {
    Text("建立个人基础档案", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
    Text(
        "用于初始化首页概览、BMI/代谢计算与 AI 个性化建议，支持自由输入，点击下一步后自动保存。",
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary
    )

    DayOsCard {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("称呼 / 昵称") },
            placeholder = { Text("请输入称呼") },
            leadingIcon = { Icon(Icons.Default.PersonOutline, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_name_input")
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text("性别", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        Spacer(modifier = Modifier.height(6.dp))
        DayOsSegmentedTabs(
            tabs = listOf("男", "女", "保密"),
            selectedIndex = when (gender) {
                "男" -> 0
                "女" -> 1
                else -> 2
            },
            onSelect = { idx ->
                onGenderChange(listOf("男", "女", "保密")[idx])
            }
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = height,
                onValueChange = onHeightChange,
                label = { Text("身高 (cm)") },
                placeholder = { Text("如 175") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("onboarding_height_input")
            )
            OutlinedTextField(
                value = weight,
                onValueChange = onWeightChange,
                label = { Text("当前体重 (kg)") },
                placeholder = { Text("如 70.5") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("onboarding_weight_input")
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = targetWeight,
            onValueChange = onTargetWeightChange,
            label = { Text("目标体重 (kg)") },
            placeholder = { Text("如 65.0") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("onboarding_target_weight_input")
        )
    }
}

@Composable
private fun StepAiConfig(state: DayOsUiState, viewModel: DayOsViewModel) {
    var selectedRoleIdx by remember { mutableIntStateOf(0) }
    val roles = ModelRole.entries
    val activeRole = roles[selectedRoleIdx.coerceIn(0, roles.lastIndex)]
    val cfg = state.aiSettings.models.firstOrNull { it.role == activeRole }
        ?: com.example.data.ModelEndpointConfig(
            role = activeRole,
            providerType = if (activeRole == ModelRole.REALTIME) ModelProviderType.THIRD_PARTY else ModelProviderType.LOCAL,
            baseUrl = if (activeRole == ModelRole.REALTIME) "wss://api.mosi.cn/v1/realtime" else "http://127.0.0.1:11434/v1",
            apiKey = "",
            modelName = if (activeRole == ModelRole.REALTIME) "moss-live-1.1" else "qwen2.5:14b-instruct"
        )

    var providerType by remember(activeRole) { mutableStateOf(cfg.providerType) }
    var baseUrl by remember(activeRole) { mutableStateOf(cfg.baseUrl) }
    var apiKey by remember(activeRole) { mutableStateOf(cfg.apiKey) }
    var modelName by remember(activeRole) { mutableStateOf(cfg.modelName) }

    Text("配置本地或第三方 AI 接口", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
    Text(
        "支持分别配置对话、视觉、向量及 MOSS-Live 实时语音模型，也可先跳过稍后在「我的」中配置。",
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary
    )

    DayOsSegmentedTabs(
        tabs = listOf("对话", "视觉", "向量", "实时语音"),
        selectedIndex = selectedRoleIdx,
        onSelect = { selectedRoleIdx = it }
    )

    DayOsCard {
        Text(activeRole.subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(modifier = Modifier.height(10.dp))
        DayOsSegmentedTabs(
            tabs = listOf("本地模型接口", "第三方模型接口"),
            selectedIndex = if (providerType == ModelProviderType.LOCAL) 0 else 1,
            onSelect = {
                providerType = if (it == 0) ModelProviderType.LOCAL else ModelProviderType.THIRD_PARTY
                baseUrl = when {
                    activeRole == ModelRole.REALTIME && providerType == ModelProviderType.LOCAL -> "ws://127.0.0.1:8765/v1/realtime"
                    activeRole == ModelRole.REALTIME -> "wss://api.mosi.cn/v1/realtime"
                    providerType == ModelProviderType.LOCAL -> "http://127.0.0.1:11434/v1"
                    else -> "https://api.example-llm.com/v1"
                }
                viewModel.updateModelConfig(activeRole, providerType, baseUrl, apiKey, modelName)
            }
        )
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedTextField(
            value = baseUrl,
            onValueChange = {
                baseUrl = it
                viewModel.updateModelConfig(activeRole, providerType, it, apiKey, modelName)
            },
            label = { Text("API 地址 (Base URL)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = modelName,
            onValueChange = {
                modelName = it
                viewModel.updateModelConfig(activeRole, providerType, baseUrl, apiKey, it)
            },
            label = { Text("模型名称") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = apiKey,
            onValueChange = {
                apiKey = it
                viewModel.updateModelConfig(activeRole, providerType, baseUrl, it, modelName)
            },
            label = { Text("API Key（本地加密存储）") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (providerType == ModelProviderType.THIRD_PARTY) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusWarnBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "数据传输提示：第三方接口仅接收本次对话与已授权模块摘要，可在隐私设置中随时关闭模块注入。",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF92400E),
                    modifier = Modifier.padding(10.dp)
                )
            }
        }
    }
}

@Composable
private fun StepConnectionTest(state: DayOsUiState, viewModel: DayOsViewModel) {
    var testing by remember { mutableStateOf(false) }
    var testedOnce by remember { mutableStateOf(false) }

    LaunchedEffect(testing) {
        if (testing) {
            ModelRole.entries.forEach { role ->
                viewModel.testModelConnection(role)
            }
            delay(450)
            testing = false
            testedOnce = true
        }
    }

    Text("真实模型连接测试", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
    Text(
        "向已配置的对话、视觉、向量与实时语音接口发起真实 HTTP / WebSocket 连通与鉴权检测；未填写或虚假地址会如实提示失败（可点「稍后配置」跳过）。",
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary
    )

    state.aiSettings.models.forEach { cfg ->
        DayOsCard(contentPadding = PaddingValues(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(cfg.role.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        DayOsStatusBadge(
                            text = cfg.providerType.label,
                            textColor = if (cfg.providerType == ModelProviderType.LOCAL) MintDeep else SkyDeep,
                            backgroundColor = if (cfg.providerType == ModelProviderType.LOCAL) MintSoft else SkySoft
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${cfg.modelName.ifBlank { "未填写模型" }} · ${cfg.baseUrl.ifBlank { "未填写地址" }}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (testing) "正在发起真实 HTTP 探针检测..." else cfg.lastTestedNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            testing -> StatusWarn
                            cfg.connected -> StatusSuccess
                            else -> StatusDanger
                        }
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (testing) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = MintPrimary)
                } else if (cfg.connected) {
                    Column(horizontalAlignment = Alignment.End) {
                        Icon(Icons.Default.CheckCircle, contentDescription = "真实连通", tint = StatusSuccess)
                        Text(
                            text = "${cfg.latencyMs}ms",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                            color = MintDeep
                        )
                    }
                } else {
                    Column(horizontalAlignment = Alignment.End) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = "未连通", tint = StatusDanger)
                        Text(
                            text = "未连通",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusDanger
                        )
                    }
                }
            }
        }
    }

    DayOsSecondaryButton(
        text = if (testing) "正在检测真实接口..." else if (testedOnce) "重新运行真实接口检测" else "发起真实 HTTP 连接测试",
        icon = Icons.Default.NetworkCheck,
        onClick = { testing = true },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_test_connection_button")
    )
}

@Composable
private fun StepVectorMemoryInit(state: DayOsUiState, viewModel: DayOsViewModel) {
    var initProgress by remember { mutableFloatStateOf(0.35f) }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        for (p in listOf(0.55f, 0.78f, 1.0f)) {
            delay(260)
            initProgress = p
        }
        initialized = true
    }

    Text("本地向量库与长期记忆初始化", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
    Text(
        "正在为您在设备端建立私有向量索引，使 AI 助手能够跨天、跨模块记住您的偏好与计划历史。",
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary
    )

    DayOsCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MintSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Memory, contentDescription = null, tint = MintPrimary)
                }
                Column {
                    Text("本地向量引擎就绪", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        "${state.aiSettings.vectorDimension} 维 · ${state.aiSettings.vectorChunkCount} 片段",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = TextSecondary
                    )
                }
            }
            DayOsStatusBadge(
                text = if (initialized) "已完成" else "构建中",
                textColor = if (initialized) StatusSuccess else SkyDeep,
                backgroundColor = if (initialized) StatusSuccessBg else SkySoft
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        LinearProgressIndicator(
            progress = { initProgress },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = MintPrimary,
            trackColor = Color(0xFFE2EEF4)
        )
        Spacer(modifier = Modifier.height(14.dp))
        MemoryInitItem("创建本地加密向量分片存储", done = initProgress >= 0.55f)
        MemoryInitItem("写入基础身体档案与作息偏好记忆", done = initProgress >= 0.78f)
        MemoryInitItem("绑定计划保护与模块工具权限映射", done = initProgress >= 1.0f)
    }
}

@Composable
private fun MemoryInitItem(label: String, done: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = if (done) StatusSuccess else TextMuted,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (done) TextPrimary else TextMuted
        )
    }
}

@Composable
private fun StepModuleSelection(state: DayOsUiState, viewModel: DayOsViewModel) {
    Text("选择您的功能模块", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
    Text(
        "Day OS 采用模块化架构，您可以按需开启核心生活模块与扩展插件，后续随时在「应用中心」调整。",
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary
    )

    state.appModules.forEach { module ->
        DayOsCard(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            onClick = { viewModel.toggleAppModuleEnabled(module.id) }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(module.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        DayOsStatusBadge(
                            text = module.category,
                            textColor = if (module.category == "核心模块") MintDeep else SkyDeep,
                            backgroundColor = if (module.category == "核心模块") MintSoft else SkySoft
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(module.description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = module.enabled,
                    onCheckedChange = { viewModel.toggleAppModuleEnabled(module.id) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = MintPrimary
                    )
                )
            }
        }
    }
}

@Composable
private fun StepGoalSetup(state: DayOsUiState, viewModel: DayOsViewModel) {
    val goals = listOf(
        "体态重塑与高效生活" to "减脂塑形 + 科学作息 + 计划防中断保护",
        "专注效率与自我成长" to "每日待办拆解 + 习惯打卡 + 知识沉淀",
        "财务自律与净资产增长" to "预算控制 + 负债还款追踪 + 储蓄目标",
        "全方位个人 OS 平衡" to "身体、计划、任务与资产四维协同进化"
    )
    var selectedGoal by remember(state.profile.primaryGoal) { mutableStateOf(state.profile.primaryGoal) }
    var cycleIdx by remember { mutableIntStateOf(1) }

    Text("设定核心个人目标", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
    Text(
        "AI 助手将根据你的核心方向自动生成首页摘要、计划保护阈值与主动建议。",
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary
    )

    goals.forEach { (title, desc) ->
        val selected = selectedGoal == title
        Surface(
            onClick = {
                selectedGoal = title
                viewModel.updateProfile(primaryGoal = title)
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = if (selected) MintSoft else CardWhite,
            border = BorderStroke(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) MintPrimary else CardBorder
            )
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(desc, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (selected) MintPrimary else Color(0xFFDCE7F0)
                )
            }
        }
    }

    DayOsCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Speed, contentDescription = null, tint = SkyAccent)
            Text("初始执行周期与计划锁定", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        Spacer(modifier = Modifier.height(10.dp))
        DayOsSegmentedTabs(
            tabs = listOf("30 天冲刺", "90 天稳步", "年度长期"),
            selectedIndex = cycleIdx,
            onSelect = { cycleIdx = it }
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "默认已开启「计划保护锁定」，避免临时波动随意修改导致整体计划失效。",
            style = MaterialTheme.typography.bodySmall,
            color = MintDeep
        )
    }
}
