package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.common.IdGenerator
import com.example.core.common.TimeSpec
import com.example.data.DayOsUiState
import com.example.data.LiabilityItem
import com.example.data.StorageItem
import com.example.domain.finance.DebtCalculationInput
import com.example.domain.finance.DebtLoanCalculator
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsMetricMiniCard
import com.example.ui.components.DayOsSegmentedTabs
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
import java.util.Locale

@Composable
fun LiabilitiesManagementScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onBack: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    val summaries = remember(state.assets.liabilities) {
        state.assets.liabilities.map { it to DebtLoanCalculator.calculateForLiability(it) }
    }
    val totalRemPrincipal = summaries.sumOf { it.second.remainingPrincipalYuan }
    val totalRemInterest = summaries.sumOf { it.second.remainingUnpaidInterestYuan }
    val totalPenalty3Pct = summaries.sumOf { it.second.earlyPayoffPenaltyYuan }
    val advice = remember(state.assets) { DebtLoanCalculator.buildPortfolioAssetAdvice(state.assets) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = "负债管理中心",
            subtitle = "本金 / 利息 / 利率 · 统一 3% 违约金测算与账单解析",
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("liabilities_add_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "添加负债", tint = MintDeep)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Summary Dashboard
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DayOsMetricMiniCard(
                        label = "剩余本金",
                        value = "¥${String.format(Locale.US, "%,.0f", totalRemPrincipal)}",
                        badge = "${state.assets.liabilities.size} 笔",
                        modifier = Modifier.weight(1f)
                    )
                    DayOsMetricMiniCard(
                        label = "剩余未还利息",
                        value = "¥${String.format(Locale.US, "%,.0f", totalRemInterest)}",
                        badge = "实时估算",
                        badgeColor = SkyDeep,
                        badgeBg = SkySoft,
                        modifier = Modifier.weight(1f)
                    )
                    DayOsMetricMiniCard(
                        label = "3% 违约金",
                        value = "¥${String.format(Locale.US, "%,.0f", totalPenalty3Pct)}",
                        badge = "统一标准",
                        badgeColor = StatusWarn,
                        badgeBg = StatusWarnBg,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // AI + Local Algorithm Portfolio Advice Card
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .background(DayOsAiCardGradient)
                            .padding(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MintDeep, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "AI + 本地算法债务维护建议 · ${advice.healthLevel} (${advice.healthScore}分)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextPrimary
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        advice.highlights.forEach { hl ->
                            Text("• $hl", fontSize = 12.sp, color = TextSecondary, lineHeight = 18.sp)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("行动建议：${advice.actionSuggestion}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MintDeep)
                    }
                }
            }

            items(summaries, key = { it.first.id }) { (debt, calc) ->
                val paidRatio = if (debt.totalPeriods > 0) {
                    (debt.paidPeriods.toFloat() / debt.totalPeriods.toFloat()).coerceIn(0f, 1f)
                } else 0f
                DayOsCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.CreditCard, contentDescription = null, tint = SkyDeep, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(debt.title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                                Text(
                                    "${debt.repaymentMethod} · 已还 ${debt.paidPeriods}/${debt.totalPeriods} 期 · 还款日 ${debt.nextDueDate}",
                                    fontSize = 11.sp,
                                    color = TextMuted
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.deleteLiability(debt.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "删除负债", tint = StatusDanger, modifier = Modifier.size(18.dp))
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { paidRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = SkyAccent,
                        trackColor = Color(0xFFE5EFF5),
                        strokeCap = StrokeCap.Round
                    )

                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DebtStatCol("剩余本金", "¥${String.format(Locale.US, "%,.0f", calc.remainingPrincipalYuan)}")
                        DebtStatCol("未还利息", "¥${String.format(Locale.US, "%,.0f", calc.remainingUnpaidInterestYuan)}")
                        DebtStatCol("年化利率", "${calc.effectiveAnnualRatePercent}%")
                        DebtStatCol("3% 违约金", "¥${String.format(Locale.US, "%,.0f", calc.earlyPayoffPenaltyYuan)}")
                    }

                    Spacer(Modifier.height(10.dp))
                    Surface(color = Color(0xFFF8FAFC), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                DayOsStatusBadge(
                                    text = calc.recommendationTag,
                                    textColor = if (calc.netSavingsIfPayoffEarlyYuan > 100) MintDeep else SkyDeep,
                                    backgroundColor = if (calc.netSavingsIfPayoffEarlyYuan > 100) MintSoft else SkySoft
                                )
                                Text(
                                    text = "提前结清合计 ¥${String.format(Locale.US, "%,.0f", calc.totalEarlyPayoffYuan)}",
                                    fontSize = 11.sp,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = TextPrimary
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(calc.recommendationReason, fontSize = 12.sp, color = TextSecondary, lineHeight = 17.sp)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddLiabilityDialog(
            onDismiss = { showAddDialog = false },
            onSave = { item ->
                viewModel.upsertLiability(item)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun DebtStatCol(label: String, value: String) {
    Column {
        Text(label, fontSize = 10.sp, color = TextMuted)
        Text(
            value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = JetBrainsMonoFamily,
            color = TextPrimary
        )
    }
}

@Composable
private fun AddLiabilityDialog(
    onDismiss: () -> Unit,
    onSave: (LiabilityItem) -> Unit
) {
    var bankBillText by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var principalText by remember { mutableStateOf("24000") }
    var totalPeriodsText by remember { mutableStateOf("24") }
    var paidPeriodsText by remember { mutableStateOf("6") }
    var aprText by remember { mutableStateOf("7.2") }
    var monthlyPayText by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf("每月15日") }
    var methodIdx by remember { mutableIntStateOf(0) }
    val methods = listOf("等额本息", "等额本金", "先息后本")

    val previewCalc = remember(principalText, totalPeriodsText, paidPeriodsText, aprText, monthlyPayText, methodIdx) {
        DebtLoanCalculator.calculate(
            DebtCalculationInput(
                principalYuan = principalText.toDoubleOrNull() ?: 0.0,
                totalPeriods = totalPeriodsText.toIntOrNull()?.coerceAtLeast(1) ?: 12,
                paidPeriods = paidPeriodsText.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                annualRatePercent = aprText.toDoubleOrNull() ?: 0.0,
                monthlyPaymentYuan = monthlyPayText.toDoubleOrNull() ?: 0.0,
                penaltyRatePercent = 3.0,
                repaymentMethod = methods[methodIdx]
            )
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        title = { Text("添加负债 / 银行账单智能解析") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = bankBillText,
                    onValueChange = { bankBillText = it },
                    label = { Text("粘贴银行账单 / 短信（可选）") },
                    placeholder = { Text("例：招行分期金额 36000元 分24期 已还6期 年化7.5% 每月18日") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        if (bankBillText.isNotBlank()) {
                            val parsed = DebtLoanCalculator.parseBankStatementText(bankBillText)
                            title = parsed.title
                            principalText = parsed.principalYuan.toString()
                            totalPeriodsText = parsed.totalPeriods.toString()
                            paidPeriodsText = parsed.paidPeriods.toString()
                            aprText = parsed.annualRatePercent.toString()
                            monthlyPayText = parsed.monthlyPaymentYuan.toString()
                            dueDate = parsed.nextDueDate
                            methodIdx = methods.indexOf(parsed.repaymentMethod).coerceAtLeast(0)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("一键解析银行账单并填入", fontSize = 12.sp)
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("负债名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DayOsSegmentedTabs(tabs = methods, selectedIndex = methodIdx, onSelect = { methodIdx = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = principalText,
                        onValueChange = { principalText = it },
                        label = { Text("总本金 (¥)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = aprText,
                        onValueChange = { aprText = it },
                        label = { Text("年化利率 (%)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = totalPeriodsText,
                        onValueChange = { totalPeriodsText = it },
                        label = { Text("总期数") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paidPeriodsText,
                        onValueChange = { paidPeriodsText = it },
                        label = { Text("已还期数") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = monthlyPayText,
                        onValueChange = { monthlyPayText = it },
                        label = { Text("月供(可留空自动算)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dueDate,
                        onValueChange = { dueDate = it },
                        label = { Text("还款日") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(color = MintSoft, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            "实时试算（违约金统一按 3% 计算）",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MintDeep
                        )
                        Text(
                            "剩余本金 ¥${String.format(Locale.US, "%,.0f", previewCalc.remainingPrincipalYuan)} · 未还利息 ¥${String.format(Locale.US, "%,.0f", previewCalc.remainingUnpaidInterestYuan)}\n" +
                                "3% 违约金 ¥${String.format(Locale.US, "%,.0f", previewCalc.earlyPayoffPenaltyYuan)} · 反推年化 ${previewCalc.effectiveAnnualRatePercent}% · ${previewCalc.recommendationTag}",
                            fontSize = 11.sp,
                            color = TextPrimary,
                            lineHeight = 16.sp
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val principal = principalText.toDoubleOrNull() ?: 0.0
                    val totalN = totalPeriodsText.toIntOrNull()?.coerceAtLeast(1) ?: 12
                    val paidK = paidPeriodsText.toIntOrNull()?.coerceIn(0, totalN) ?: 0
                    onSave(
                        LiabilityItem(
                            id = IdGenerator.newId("debt"),
                            title = title.ifBlank { "银行分期负债" },
                            totalAmount = principal,
                            remainingAmount = previewCalc.remainingPrincipalYuan,
                            nextDueDate = dueDate.ifBlank { "每月15日" },
                            monthlyPayment = previewCalc.monthlyPaymentYuan,
                            totalPeriods = totalN,
                            paidPeriods = paidK,
                            principalAmount = principal,
                            annualRatePercent = previewCalc.effectiveAnnualRatePercent,
                            penaltyRatePercent = 3.0,
                            repaymentMethod = methods[methodIdx],
                            bankBillNote = bankBillText.take(120)
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MintPrimary)
            ) { Text("保存负债") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消", color = TextSecondary) } }
    )
}

@Composable
fun StorageBoxScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onBack: () -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = "个人储物箱 · 实物资产",
            subtitle = "管理购入物品、存放位置、购入价与当前估值",
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("storage_add_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "添加物品", tint = MintDeep)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DayOsMetricMiniCard(
                        label = "实物估值总计",
                        value = "¥${String.format(Locale.US, "%,.0f", state.assets.totalStorageValue)}",
                        badge = "${state.assets.storageItems.size} 件",
                        modifier = Modifier.weight(1f)
                    )
                    DayOsMetricMiniCard(
                        label = "累计购入成本",
                        value = "¥${String.format(Locale.US, "%,.0f", state.assets.totalStorageCost)}",
                        badge = "纳入综合资产",
                        badgeColor = SkyDeep,
                        badgeBg = SkySoft,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            items(state.assets.storageItems, key = { it.id }) { item ->
                DayOsCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MintSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Inventory2, contentDescription = null, tint = MintDeep)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(item.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                                DayOsStatusBadge(item.category, SkyDeep, SkySoft)
                            }
                            Spacer(Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = TextMuted, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("${item.location} · ${item.status} · 购于 ${item.purchaseDate}", fontSize = 11.sp, color = TextSecondary)
                            }
                        }
                        IconButton(onClick = { viewModel.deleteStorageItem(item.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "删除物品", tint = StatusDanger, modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "购入价 ¥${String.format(Locale.US, "%,.0f", item.purchasePrice)}",
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                        Text(
                            "当前估值 ¥${String.format(Locale.US, "%,.0f", item.estimatedValue)}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFamily,
                            color = MintDeep
                        )
                    }
                    if (item.note.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(item.note, fontSize = 12.sp, color = TextSecondary)
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("数码设备") }
        var location by remember { mutableStateOf("书房收纳柜") }
        var purchasePriceText by remember { mutableStateOf("") }
        var estimatedValueText by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = CardWhite,
            title = { Text("登记实物资产到储物箱") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("物品名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("分类") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("存放位置") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = purchasePriceText, onValueChange = { purchasePriceText = it }, label = { Text("购入价 (¥)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = estimatedValueText, onValueChange = { estimatedValueText = it }, label = { Text("当前估值 (¥)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("备注/保修信息") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val buy = purchasePriceText.toDoubleOrNull() ?: 0.0
                        val est = estimatedValueText.toDoubleOrNull() ?: (buy * 0.85)
                        viewModel.upsertStorageItem(
                            StorageItem(
                                id = IdGenerator.newId("stg"),
                                name = name.ifBlank { "个人收纳物品" },
                                category = category.ifBlank { "个人物品" },
                                location = location.ifBlank { "家中" },
                                purchasePrice = buy,
                                estimatedValue = est,
                                purchaseDate = TimeSpec.todayIso(),
                                status = "使用中",
                                note = note
                            )
                        )
                        showAddDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary)
                ) { Text("存入储物箱") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("取消", color = TextSecondary) } }
        )
    }
}
