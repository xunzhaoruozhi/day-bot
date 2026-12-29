package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCode2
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DayOsUiState
import com.example.domain.finance.DebtLoanCalculator
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsMetricMiniCard
import com.example.ui.components.DayOsPrimaryButton
import com.example.ui.components.DayOsSegmentedTabs
import com.example.ui.components.DayOsStatusBadge
import com.example.ui.components.DayOsTopBar
import com.example.ui.components.SmoothTrendLineChart
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.DayOsAiCardGradient
import com.example.ui.theme.DayOsHeroGradient
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MintDeep
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.MintSoft
import com.example.ui.theme.SkyAccent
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
import java.util.Locale

private data class ChannelStyle(
    val icon: ImageVector,
    val tint: Color,
    val bg: Color
)

private fun styleForPaymentChannel(channel: String): ChannelStyle = when (channel) {
    "微信" -> ChannelStyle(Icons.Default.Chat, Color(0xFF07C160), Color(0xFFE7F9EE))
    "支付宝" -> ChannelStyle(Icons.Default.QrCode2, Color(0xFF1677FF), Color(0xFFE8F3FF))
    "银行卡" -> ChannelStyle(Icons.Default.AccountBalance, Color(0xFF0F766E), Color(0xFFE6FAF5))
    "现金" -> ChannelStyle(Icons.Default.Payments, Color(0xFFD97706), Color(0xFFFEF3C7))
    else -> ChannelStyle(Icons.Default.AccountBalanceWallet, SkyDeep, SkySoft)
}

@Composable
fun AssetsScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onBack: () -> Unit,
    onOpenLiabilities: () -> Unit = {},
    onOpenStorageBox: () -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showRecordDialog by remember { mutableStateOf(false) }
    var showAddAccountDialog by remember { mutableStateOf(false) }

    val portfolioAdvice = remember(state.assets) { DebtLoanCalculator.buildPortfolioAssetAdvice(state.assets) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = "资产管理",
            subtitle = "多维仪表盘 · 支付方式 · 负债与储物箱",
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = { showRecordDialog = true },
                    modifier = Modifier.testTag("assets_add_tx_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "记一笔", tint = MintDeep)
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Comprehensive Net Worth Hero Card
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(DayOsHeroGradient)
                        .padding(18.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("综合净资产（含储物箱实物）", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.9f))
                            Surface(shape = RoundedCornerShape(999.dp), color = Color.White.copy(alpha = 0.22f)) {
                                Text(
                                    text = "${portfolioAdvice.healthLevel} ${portfolioAdvice.healthScore}分",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "¥ ${String.format(Locale.US, "%,.2f", state.assets.comprehensiveNetWorth)}",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 28.sp
                            ),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            AssetHeroStat("流动资金", "¥${String.format(Locale.US, "%,.0f", state.assets.totalAssets)}")
                            AssetHeroStat("储物箱估值", "¥${String.format(Locale.US, "%,.0f", state.assets.totalStorageValue)}")
                            AssetHeroStat("总负债", "¥${String.format(Locale.US, "%,.0f", state.assets.totalLiabilities)}")
                        }
                    }
                }
            }

            // Dedicated Sub-module Entry Cards: Liabilities & Storage Box
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DayOsCard(
                        onClick = onOpenLiabilities,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.weight(1f).testTag("assets_open_liabilities")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(StatusWarnBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.CreditCard, contentDescription = null, tint = StatusWarn, modifier = Modifier.size(20.dp))
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("负债管理", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                        Text("${state.assets.liabilities.size} 笔 · 3% 违约金测算", fontSize = 11.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DayOsCard(
                        onClick = onOpenStorageBox,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.weight(1f).testTag("assets_open_storage")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(MintSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Inventory2, contentDescription = null, tint = MintDeep, modifier = Modifier.size(20.dp))
                            }
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("储物箱", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                        Text("${state.assets.storageItems.size} 件实物 · ¥${String.format(Locale.US, "%,.0f", state.assets.totalStorageValue)}", fontSize = 11.sp, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            item {
                DayOsSegmentedTabs(
                    tabs = listOf("多维仪表盘", "收支明细", "支付方式"),
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it }
                )
            }

            when (selectedTab) {
                0 -> {
                    // Multi-Dashboard Metrics Row
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DayOsMetricMiniCard(
                                label = "资产负债率",
                                value = "${portfolioAdvice.debtToAssetRatioPercent}%",
                                badge = if (portfolioAdvice.debtToAssetRatioPercent < 25) "稳健" else "关注",
                                modifier = Modifier.weight(1f)
                            )
                            DayOsMetricMiniCard(
                                label = "本月储蓄率",
                                value = "${portfolioAdvice.savingsRatePercent.toInt()}%",
                                badge = "现金流",
                                badgeColor = SkyDeep,
                                badgeBg = SkySoft,
                                modifier = Modifier.weight(1f)
                            )
                            DayOsMetricMiniCard(
                                label = "本月结余",
                                value = "¥${String.format(Locale.US, "%,.0f", state.assets.monthlyIncome - state.assets.monthlyExpense)}",
                                badge = "净流入",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // AI Portfolio Maintenance Suggestion Card
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.background(DayOsAiCardGradient).padding(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MintDeep, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("AI 资产维护洞察", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(portfolioAdvice.actionSuggestion, fontSize = 12.sp, color = TextSecondary, lineHeight = 18.sp)
                            }
                        }
                    }

                    // Monthly budget card
                    item {
                        val ratio = (state.assets.monthlyExpense / state.assets.monthlyBudget).toFloat().coerceIn(0f, 1f)
                        DayOsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("本月预算执行", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                DayOsStatusBadge(
                                    text = "已用 ${(ratio * 100).toInt()}%",
                                    textColor = if (ratio > 0.85f) StatusDanger else MintDeep,
                                    backgroundColor = if (ratio > 0.85f) StatusDangerBg else MintSoft
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                                color = if (ratio > 0.85f) StatusWarn else MintPrimary,
                                trackColor = Color(0xFFE5EFF5),
                                strokeCap = StrokeCap.Round
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("本月收入 ¥${String.format(Locale.US, "%,.0f", state.assets.monthlyIncome)}", style = MaterialTheme.typography.bodySmall, color = MintDeep)
                                Text("本月支出 ¥${String.format(Locale.US, "%,.0f", state.assets.monthlyExpense)} / ¥${state.assets.monthlyBudget.toInt()}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                        }
                    }

                    // 6-Month Net Worth Trend
                    item {
                        DayOsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("净资产趋势（近 6 个月 · 万元）", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                DayOsStatusBadge("+29.6%", MintDeep, MintSoft)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            SmoothTrendLineChart(
                                labels = state.assets.netWorthLabels,
                                values = state.assets.netWorthSeries,
                                lineColor = SkyAccent,
                                secondaryColor = MintPrimary
                            )
                        }
                    }
                }

                1 -> {
                    item {
                        DayOsPrimaryButton(
                            text = "快速记一笔（收入 / 支出）",
                            icon = Icons.Default.Add,
                            onClick = { showRecordDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    items(state.assets.transactions, key = { it.id }) { tx ->
                        val isIncome = tx.amount > 0
                        DayOsCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text("${tx.category} · ${tx.accountName} · ${tx.dateLabel}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                Text(
                                    text = "${if (isIncome) "+" else "-"}¥${String.format(Locale.US, "%,.2f", kotlin.math.abs(tx.amount))}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isIncome) MintDeep else TextPrimary
                                )
                                IconButton(onClick = { viewModel.deleteTransaction(tx.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "删除流水", tint = TextMuted, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        OutlinedButton(
                            onClick = { showAddAccountDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("assets_add_account_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, tint = MintDeep)
                            Spacer(Modifier.width(6.dp))
                            Text("新增支付方式 / 资金账户（微信/支付宝/银行卡/现金等）", color = MintDeep, fontSize = 13.sp)
                        }
                    }
                    items(state.assets.accounts, key = { it.id }) { acc ->
                        val style = styleForPaymentChannel(acc.channel)
                        DayOsCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(style.bg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(style.icon, contentDescription = acc.channel, tint = style.tint, modifier = Modifier.size(22.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(acc.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        DayOsStatusBadge(acc.channel, style.tint, style.bg)
                                    }
                                    Text(acc.note.ifBlank { "本地资金账户" }, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(
                                    text = "¥${String.format(Locale.US, "%,.2f", acc.balance)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold),
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    // Fixed & Clean "记一笔" Dialog with scrollable channel chips + icons (Zero misalignment!)
    if (showRecordDialog) {
        var isIncomeIdx by remember { mutableIntStateOf(0) }
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("餐饮饮食") }
        var amountText by remember { mutableStateOf("") }
        var selectedAccountId by remember { mutableStateOf(state.assets.accounts.firstOrNull()?.id ?: "") }

        AlertDialog(
            onDismissRequest = { showRecordDialog = false },
            containerColor = CardWhite,
            title = { Text("本地记一笔", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DayOsSegmentedTabs(
                        tabs = listOf("支出", "收入"),
                        selectedIndex = isIncomeIdx,
                        onSelect = { isIncomeIdx = it }
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("项目名称") },
                        placeholder = { Text("如：轻食午餐 / 工资入账") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            label = { Text("金额 (¥)") },
                            placeholder = { Text("例如 48.5") },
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
                    Text("选择支付方式", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.assets.accounts.forEach { acc ->
                            val selected = acc.id == selectedAccountId
                            val style = styleForPaymentChannel(acc.channel)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) style.bg else CanvasWhite,
                                border = BorderStroke(1.dp, if (selected) style.tint else CardBorder),
                                modifier = Modifier.clickable { selectedAccountId = acc.id }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(style.icon, contentDescription = null, tint = style.tint, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = acc.channel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) style.tint else TextPrimary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountText.toDoubleOrNull() ?: 0.0
                        val acc = state.assets.accounts.firstOrNull { it.id == selectedAccountId }
                            ?: state.assets.accounts.firstOrNull()
                        if (acc != null && amt > 0.0) {
                            viewModel.addTransaction(
                                title = title.ifBlank { if (isIncomeIdx == 1) "日常收入" else "日常消费" },
                                category = category.ifBlank { "日常" },
                                accountId = acc.id,
                                amount = amt,
                                isIncome = isIncomeIdx == 1
                            )
                        }
                        showRecordDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary)
                ) { Text("保存记账") }
            },
            dismissButton = { TextButton(onClick = { showRecordDialog = false }) { Text("取消", color = TextSecondary) } }
        )
    }

    // Add Custom Payment Method Dialog
    if (showAddAccountDialog) {
        var name by remember { mutableStateOf("") }
        var selectedChannel by remember { mutableStateOf("银行卡") }
        var balanceText by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        val channelOptions = listOf("微信", "支付宝", "银行卡", "现金", "数字人民币", "其他")

        AlertDialog(
            onDismissRequest = { showAddAccountDialog = false },
            containerColor = CardWhite,
            title = { Text("添加支付方式 / 资金账户") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("账户名称") },
                        placeholder = { Text("如：招商银行储蓄卡 / 微信零钱通") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("支付渠道图标", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        channelOptions.forEach { ch ->
                            val style = styleForPaymentChannel(ch)
                            val selected = selectedChannel == ch
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) style.bg else CanvasWhite,
                                border = BorderStroke(1.dp, if (selected) style.tint else CardBorder),
                                modifier = Modifier.clickable { selectedChannel = ch }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(style.icon, contentDescription = null, tint = style.tint, modifier = Modifier.size(16.dp))
                                    Text(ch, fontSize = 12.sp, color = if (selected) style.tint else TextPrimary)
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = balanceText,
                        onValueChange = { balanceText = it },
                        label = { Text("当前余额 (¥)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("备注") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addAssetAccount(
                            name = name.ifBlank { "${selectedChannel}账户" },
                            channel = selectedChannel,
                            initialBalanceYuan = balanceText.toDoubleOrNull() ?: 0.0,
                            note = note
                        )
                        showAddAccountDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPrimary)
                ) { Text("添加") }
            },
            dismissButton = { TextButton(onClick = { showAddAccountDialog = false }) { Text("取消", color = TextSecondary) } }
        )
    }
}

@Composable
private fun AssetHeroStat(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
            color = Color.White
        )
    }
}
