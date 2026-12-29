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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppModuleItem
import com.example.data.DayOsUiState
import com.example.ui.DayOsRoutes
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsStatusBadge
import com.example.ui.components.DayOsTopBar
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardWhite
import com.example.ui.theme.DayOsHeroGradient
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MintDeep
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.MintSoft
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.SkyDeep
import com.example.ui.theme.SkySoft
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusPurple
import com.example.ui.theme.StatusPurpleBg
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel
import java.util.Locale

private data class ModuleVisualStyle(
    val icon: ImageVector,
    val iconTint: Color,
    val containerBrush: Brush,
    val badgeColor: Color,
    val badgeBg: Color
)

@Composable
fun AppCenterScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onNavigateRoute: (String) -> Unit
) {
    val coreModules = state.appModules.filter { it.category == "核心模块" }
    val extModules = state.appModules.filter { it.category == "扩展插件" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = "应用中心",
            subtitle = "AI 小屋 · MOSS-Live 语音 · 原生设备操控 · 模块化个人 OS"
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Spotlight AI Cabin Hero Banner
            item {
                Surface(
                    onClick = { onNavigateRoute(DayOsRoutes.AI_CABIN) },
                    shape = RoundedCornerShape(22.dp),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("apps_open_ai_cabin")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DayOsHeroGradient)
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Forum,
                                    contentDescription = "进入 AI 小屋",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "AI 小屋",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                    DayOsStatusBadge(
                                        text = "${state.cabinSessions.size} 个会话 · 流式",
                                        textColor = MintDeep,
                                        backgroundColor = Color.White.copy(alpha = 0.92f)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "日常主对话入口 · 多轮会话管理、图片/文件/识屏理解与工具调用追踪",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.92f),
                                    maxLines = 2
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "打开 AI 小屋",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // 2. Realtime Voice + Android Real Device Control Dual Launch Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SpotlightMiniCard(
                        icon = Icons.Default.GraphicEq,
                        title = "MOSS-Live 语音",
                        badge = if (state.realtimeVoice.isSessionActive) "通话中" else "全双工 · 可打断",
                        subtitle = "Lookout 前后台协同 · 视觉/屏幕共享",
                        accentBrush = Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF10B981))),
                        badgeColor = SkyDeep,
                        badgeBg = SkySoft,
                        onClick = { onNavigateRoute(DayOsRoutes.REALTIME_VOICE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("apps_open_realtime_voice")
                    )
                    SpotlightMiniCard(
                        icon = Icons.Default.Security,
                        title = "设备权限中心",
                        badge = "${state.aiSettings.harnessToolCount} 项工具",
                        subtitle = "原生设备操控 · 文件授权 · 屏幕共享",
                        accentBrush = Brush.linearGradient(listOf(Color(0xFF059669), Color(0xFF14B8A6))),
                        badgeColor = MintDeep,
                        badgeBg = MintSoft,
                        onClick = { onNavigateRoute(DayOsRoutes.DEVICE_PERMISSIONS) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("apps_open_device_permissions")
                    )
                }
            }

            // 3. Core Life Modules Grid with Live Telemetry Pills
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("核心生活矩阵", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    DayOsStatusBadge("共享 Harness 记忆", MintDeep, MintSoft)
                }
            }

            val corePairs = coreModules.chunked(2)
            items(corePairs.size) { rowIdx ->
                val pair = corePairs[rowIdx]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { mod ->
                        CoreModuleRichTile(
                            module = mod,
                            style = styleForModule(mod.id),
                            liveMetric = liveMetricForModule(mod.id, state),
                            onClick = { onNavigateRoute(mod.route) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            // 4. Dedicated Asset Sub-Modules (Liabilities & Storage Box)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("资产专项空间", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    DayOsStatusBadge("财务算法 + 实物台账", SkyDeep, SkySoft)
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SpotlightMiniCard(
                        icon = Icons.Default.CreditCard,
                        title = "负债管理中心",
                        badge = "${state.assets.liabilities.size} 笔负债",
                        subtitle = "本金/利息/利率 · 统一 3% 违约金测算",
                        accentBrush = Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFEF4444))),
                        badgeColor = StatusWarn,
                        badgeBg = StatusWarnBg,
                        onClick = { onNavigateRoute(DayOsRoutes.ASSETS_LIABILITIES) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("apps_open_liabilities")
                    )
                    SpotlightMiniCard(
                        icon = Icons.Default.Inventory2,
                        title = "个人储物箱",
                        badge = "${state.assets.storageItems.size} 件物品",
                        subtitle = "现值 ¥${state.assets.totalStorageValue.toInt()} · 实物资产追踪",
                        accentBrush = Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFF0EA5E9))),
                        badgeColor = StatusPurple,
                        badgeBg = StatusPurpleBg,
                        onClick = { onNavigateRoute(DayOsRoutes.ASSETS_STORAGE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("apps_open_storage_box")
                    )
                }
            }

            // 5. Phase-2 Extension Modules
            item {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("扩展插件空间", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    DayOsStatusBadge("可插拔本地模块", MintDeep, MintSoft)
                }
            }

            items(extModules.size) { idx ->
                val ext = extModules[idx]
                val style = styleForModule(ext.id)
                val countLabel = liveMetricForModule(ext.id, state)
                DayOsCard(
                    onClick = { onNavigateRoute(ext.route) },
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.testTag("ext_module_${ext.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(style.containerBrush),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = style.icon,
                                contentDescription = ext.name,
                                tint = style.iconTint,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(ext.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                DayOsStatusBadge(
                                    text = countLabel,
                                    textColor = style.badgeColor,
                                    backgroundColor = style.badgeBg
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = ext.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = ext.enabled,
                            onCheckedChange = { viewModel.toggleAppModuleEnabled(ext.id) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = MintPrimary
                            )
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun SpotlightMiniCard(
    icon: ImageVector,
    title: String,
    badge: String,
    subtitle: String,
    accentBrush: Brush,
    badgeColor: Color,
    badgeBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(21.dp))
                }
                DayOsStatusBadge(badge, badgeColor, badgeBg)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1)
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CoreModuleRichTile(
    module: AppModuleItem,
    style: ModuleVisualStyle,
    liveMetric: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = CardWhite,
        border = BorderStroke(1.dp, CardBorder),
        shadowElevation = 2.dp,
        modifier = modifier.testTag("app_module_${module.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(style.containerBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = style.icon,
                        contentDescription = module.name,
                        tint = style.iconTint,
                        modifier = Modifier.size(24.dp)
                    )
                }
                DayOsStatusBadge(
                    text = liveMetric,
                    textColor = style.badgeColor,
                    backgroundColor = style.badgeBg
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = module.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = TextPrimary,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = module.description,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun liveMetricForModule(id: String, state: DayOsUiState): String = when (id) {
    "mod_body" -> "${String.format(Locale.US, "%.1f", state.profile.currentWeightKg)} kg"
    "mod_sleep" -> "${state.body.sleep.score} 分"
    "mod_tasks" -> "${state.tasks.count { it.completed }}/${state.tasks.size}"
    "mod_assets" -> "¥${String.format(Locale.US, "%.1f", state.assets.netWorth / 10000.0)}万"
    "mod_maint" -> "稳 ${state.plan.stabilityPercent}%"
    "mod_workout" -> "${state.liveActivity.todaySteps} 步"
    "ext_study" -> "${state.extensions.studyItems.size} 项计划"
    "ext_diary" -> "${state.extensions.diaryEntries.size} 篇日记"
    "ext_kb" -> "${state.extensions.knowledgeNotes.size} 条知识"
    "ext_proj" -> "${state.extensions.projectItems.size} 个项目"
    else -> "已启用"
}

private fun styleForModule(id: String): ModuleVisualStyle = when (id) {
    "mod_body" -> ModuleVisualStyle(
        icon = Icons.Default.FitnessCenter,
        iconTint = Color.White,
        containerBrush = Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF059669))),
        badgeColor = MintDeep,
        badgeBg = MintSoft
    )
    "mod_sleep" -> ModuleVisualStyle(
        icon = Icons.Default.Bedtime,
        iconTint = Color.White,
        containerBrush = Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFF3B82F6))),
        badgeColor = StatusInfo,
        badgeBg = StatusInfoBg
    )
    "mod_tasks" -> ModuleVisualStyle(
        icon = Icons.Default.CheckBox,
        iconTint = Color.White,
        containerBrush = Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF06B6D4))),
        badgeColor = SkyDeep,
        badgeBg = SkySoft
    )
    "mod_assets" -> ModuleVisualStyle(
        icon = Icons.Default.AccountBalanceWallet,
        iconTint = Color.White,
        containerBrush = Brush.linearGradient(listOf(Color(0xFF0D9488), Color(0xFF10B981))),
        badgeColor = MintDeep,
        badgeBg = MintSoft
    )
    "mod_maint" -> ModuleVisualStyle(
        icon = Icons.Default.Shield,
        iconTint = Color.White,
        containerBrush = Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFD97706))),
        badgeColor = StatusWarn,
        badgeBg = StatusWarnBg
    )
    "mod_workout" -> ModuleVisualStyle(
        icon = Icons.AutoMirrored.Filled.DirectionsRun,
        iconTint = Color.White,
        containerBrush = Brush.linearGradient(listOf(Color(0xFF14B8A6), Color(0xFF0284C7))),
        badgeColor = SkyDeep,
        badgeBg = SkySoft
    )
    "ext_study" -> ModuleVisualStyle(
        icon = Icons.Default.School,
        iconTint = Color.White,
        containerBrush = Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF2563EB))),
        badgeColor = SkyDeep,
        badgeBg = SkySoft
    )
    "ext_diary" -> ModuleVisualStyle(
        icon = Icons.Default.Book,
        iconTint = Color.White,
        containerBrush = Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFFA855F7))),
        badgeColor = StatusPurple,
        badgeBg = StatusPurpleBg
    )
    "ext_kb" -> ModuleVisualStyle(
        icon = Icons.Default.MenuBook,
        iconTint = Color.White,
        containerBrush = Brush.linearGradient(listOf(Color(0xFF10B981), Color(0xFF14B8A6))),
        badgeColor = MintDeep,
        badgeBg = MintSoft
    )
    else -> ModuleVisualStyle(
        icon = Icons.Default.FolderCopy,
        iconTint = Color.White,
        containerBrush = Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFEA580C))),
        badgeColor = StatusWarn,
        badgeBg = StatusWarnBg
    )
}
