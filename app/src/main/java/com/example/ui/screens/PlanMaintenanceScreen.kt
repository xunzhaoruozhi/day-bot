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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Dining
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.DayOsUiState
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsPrimaryButton
import com.example.ui.components.DayOsRobotAvatar
import com.example.ui.components.DayOsSecondaryButton
import com.example.ui.components.DayOsSegmentedTabs
import com.example.ui.components.DayOsShieldIcon
import com.example.ui.components.DayOsStatusBadge
import com.example.ui.components.DayOsTopBar
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.DayOsAiCardGradient
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MintDeep
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.MintSoft
import com.example.ui.theme.SkyDeep
import com.example.ui.theme.SkySoft
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel

@Composable
fun PlanMaintenanceScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onBack: () -> Unit,
    onOpenAssessment: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val dateOptions = listOf("12月26日 (周四)", "12月27日 (周五)", "12月28日 (周六)", "12月29日 (周日)")
    var selectedDate by remember { mutableStateOf(dateOptions.first()) }
    val reasons = listOf(
        "外出/聚餐" to Icons.Default.Dining,
        "工作/学习安排" to Icons.Default.WorkOutline,
        "身体不适" to Icons.Default.MedicalServices,
        "特殊情况（如：出差、考试）" to Icons.Default.EventBusy,
        "其他（需详细说明）" to Icons.Default.MoreHoriz
    )
    var selectedReason by remember { mutableStateOf(reasons.first().first) }
    var explanation by remember { mutableStateOf("晚上与朋友聚餐，无法按原计划训练，饮食可能超出约 300 kcal。") }
    var recordFilter by remember { mutableStateOf("全部") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = "计划维护",
            subtitle = "防止随意修改导致整体计划失效",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Shield hero header (mirrors reference top-3rd screen)
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .background(DayOsAiCardGradient)
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DayOsShieldIcon(size = 50.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("计划维护中心", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                "确保计划稳定、科学、有效执行 · 本周已用 ${state.plan.weeklyAdjustmentsUsed}/${state.plan.weeklyAdjustmentsLimit} 次调整",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            item {
                DayOsSegmentedTabs(
                    tabs = listOf("申请调整", "计划锁定", "维护记录"),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it }
                )
            }

            when (selectedTab) {
                0 -> {
                    item {
                        DayOsCard {
                            Text("选择调整日期", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(dateOptions) { d ->
                                    val active = d == selectedDate
                                    Surface(
                                        onClick = { selectedDate = d },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (active) MintSoft else CanvasWhite,
                                        border = BorderStroke(1.dp, if (active) MintPrimary else CardBorder)
                                    ) {
                                        Text(
                                            text = d,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) MintDeep else TextPrimary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Text("调整类型（需合理理由）", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                            Spacer(modifier = Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                reasons.forEach { (label, icon) ->
                                    val selected = selectedReason == label
                                    Surface(
                                        onClick = { selectedReason = label },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) MintSoft else Color(0xFFF9FBFD),
                                        border = BorderStroke(1.dp, if (selected) MintPrimary else CardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = if (selected) MintPrimary else TextSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextPrimary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "已选中",
                                                    tint = MintPrimary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Text("情况说明 *", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedTextField(
                                value = explanation,
                                onValueChange = { if (it.length <= 200) explanation = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("maintenance_explanation_input"),
                                minLines = 3,
                                supportingText = {
                                    Text(
                                        text = "${explanation.length}/200",
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.End
                                    )
                                }
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            DayOsPrimaryButton(
                                text = "提交申请 · AI 影响评估",
                                onClick = {
                                    viewModel.submitMaintenanceRequest(selectedDate, selectedReason, explanation)
                                    onOpenAssessment()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("maintenance_submit_button")
                            )
                        }
                    }
                }

                1 -> {
                    // Plan Protection Rules (mirrors reference bottom-4th screen)
                    item {
                        DayOsCard {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                DayOsShieldIcon(size = 64.dp)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("计划保护机制", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    "保持计划的科学性与连续性，避免随意调整",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            val rules = listOf(
                                "1" to ("调整次数限制" to "每周最多可申请 2 次计划调整，防止高频变动破坏习惯曲线。"),
                                "2" to ("需选择合理理由" to "如聚餐、工作加班、身体不适等，简要说明便于 AI 归因分析。"),
                                "3" to ("影响评估机制" to "AI 综合体态与作息记忆评估影响，自动给出局部补偿方案。"),
                                "4" to ("计划锁定" to "确认应用后计划自动锁定并递增版本号，避免情绪化随意改动。"),
                                "5" to ("连续缺勤预警" to "连续 3 天未执行且无合理理由将触发提醒与周期弹性顺延建议。")
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                rules.forEach { (num, pair) ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(MintSoft),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = num,
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                                                color = MintDeep
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pair.first, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(pair.second, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        DayOsCard(
                            onClick = { viewModel.togglePlanLock(!state.plan.isPlanLocked) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("开启计划锁定（推荐）", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text("锁定后需通过 AI 评估才能局部调整", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                Switch(
                                    checked = state.plan.isPlanLocked,
                                    onCheckedChange = { viewModel.togglePlanLock(it) },
                                    modifier = Modifier.testTag("plan_lock_switch"),
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = MintPrimary
                                    )
                                )
                            }
                        }
                    }
                }

                2 -> {
                    // Maintenance records: adjustments, absences, version logs, periodic reviews
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("全部", "局部调整", "缺席记录", "周期复盘")) { filter ->
                                val active = filter == recordFilter
                                Surface(
                                    onClick = { recordFilter = filter },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) MintPrimary else CardWhite,
                                    border = BorderStroke(1.dp, if (active) MintPrimary else CardBorder)
                                ) {
                                    Text(
                                        text = filter,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) Color.White else TextSecondary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }

                    val filtered = state.plan.maintenanceRecords.filter {
                        recordFilter == "全部" || it.type == recordFilter
                    }
                    items(filtered, key = { it.id }) { rec ->
                        DayOsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    DayOsStatusBadge(
                                        text = rec.type,
                                        textColor = when (rec.type) {
                                            "局部调整" -> MintDeep
                                            "缺席记录" -> StatusWarn
                                            else -> SkyDeep
                                        },
                                        backgroundColor = when (rec.type) {
                                            "局部调整" -> MintSoft
                                            "缺席记录" -> StatusWarnBg
                                            else -> SkySoft
                                        }
                                    )
                                    Text(rec.dateLabel, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                }
                                DayOsStatusBadge(rec.versionTag, TextSecondary, CanvasWhite)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(rec.reason, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("影响评估：${rec.impactNote}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("执行方案：${rec.appliedChanges}", style = MaterialTheme.typography.bodySmall, color = MintDeep)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
fun AiPlanAssessmentScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onBack: () -> Unit,
    onApplied: () -> Unit
) {
    val assessment = state.plan.pendingAssessment
    var showDiffDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = "AI 计划评估",
            subtitle = "本地推理评估与局部调整建议",
            onBack = onBack
        )

        if (assessment == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("暂无待评估申请，请先提交计划维护申请。", color = TextSecondary)
            }
            return
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    DayOsRobotAvatar(size = 76.dp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("AI 已完成评估", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "根据你的申请与当前计划，为你生成可行的局部调整方案",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = StatusSuccessBg,
                    border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess)
                        Text(
                            text = "评估结果：${assessment.verdict}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFF065F46)
                        )
                    }
                }
            }

            item {
                DayOsCard {
                    Text("影响评估", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(12.dp))
                    ImpactRow("对本周目标影响", assessment.goalImpact, MintDeep)
                    Spacer(modifier = Modifier.height(8.dp))
                    ImpactRow("计划稳定性", "${assessment.stabilityBefore}% → ${assessment.stabilityAfter}%", SkyDeep)
                    Spacer(modifier = Modifier.height(8.dp))
                    ImpactRow("预计达成时间", "${assessment.etaBeforeDays} 天 → ${assessment.etaAfterDays} 天", TextPrimary)
                }
            }

            item {
                DayOsCard {
                    Text("AI 调整方案（推荐）", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        assessment.recommendations.forEach { rec ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = MintPrimary,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(18.dp)
                                )
                                Text(rec, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DayOsSecondaryButton(
                        text = "查看对比",
                        icon = Icons.Default.CompareArrows,
                        onClick = { showDiffDialog = true },
                        modifier = Modifier
                            .weight(0.45f)
                            .testTag("assessment_diff_button")
                    )
                    DayOsPrimaryButton(
                        text = "确认并应用",
                        onClick = {
                            viewModel.applyPendingAssessment()
                            onApplied()
                        },
                        modifier = Modifier
                            .weight(0.55f)
                            .testTag("assessment_apply_button")
                    )
                }
            }

            item {
                Text(
                    text = "* 计划处于保护锁定状态，应用后将生成新版本号并记入维护历史。",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }

    if (showDiffDialog && assessment != null) {
        AlertDialog(
            onDismissRequest = { showDiffDialog = false },
            containerColor = CardWhite,
            title = { Text("调整前后方案对比") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = RoundedCornerShape(12.dp), color = CanvasWhite) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("调整前", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(assessment.beforeSummary, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    }
                    Surface(shape = RoundedCornerShape(12.dp), color = MintSoft) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("AI 调整后", style = MaterialTheme.typography.labelMedium, color = MintDeep)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(assessment.afterSummary, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDiffDialog = false }) {
                    Text("关闭对比", color = MintDeep)
                }
            }
        )
    }
}

@Composable
private fun ImpactRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
            color = valueColor
        )
    }
}
