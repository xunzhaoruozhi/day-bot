package com.example.ui.screens

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.hardware.LiveSleepMonitorState
import com.example.data.CalorieCatalogItem
import com.example.data.CalorieLookupCatalog
import com.example.data.SleepAudioEventRecord
import com.example.data.SleepOverview
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsMetricMiniCard
import com.example.ui.components.DayOsPrimaryButton
import com.example.ui.components.DayOsSecondaryButton
import com.example.ui.components.DayOsStatusBadge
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
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun MealPhotoThumbnail(
    photoPath: String,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(photoPath) {
        if (photoPath.isNotBlank() && File(photoPath).exists()) {
            runCatching { BitmapFactory.decodeFile(photoPath) }.getOrNull()
        } else {
            null
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "餐食照片",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
        )
    }
}

@Composable
fun CalorieLookupDialog(
    onDismiss: () -> Unit,
    onAddItem: (CalorieCatalogItem, Float) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("全部") }
    var portionFactor by remember { mutableFloatStateOf(1.0f) }

    val results = remember(query, selectedCategory) {
        CalorieLookupCatalog.search(query, selectedCategory)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("离线热量百科查询", style = MaterialTheme.typography.titleLarge)
                DayOsStatusBadge("${results.size} 项", MintDeep, MintSoft)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("搜索食物或运动，如：鸡胸肉、拿铁、慢跑") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("calorie_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CalorieLookupCatalog.categories.forEach { cat ->
                        val active = cat == selectedCategory
                        Surface(
                            onClick = { selectedCategory = cat },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) MintSoft else CanvasWhite,
                            border = BorderStroke(1.dp, if (active) MintPrimary else CardBorder)
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) MintDeep else TextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("份量倍率", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    listOf(0.5f, 1.0f, 1.5f, 2.0f).forEach { factor ->
                        val selected = portionFactor == factor
                        Surface(
                            onClick = { portionFactor = factor },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) SkySoft else CanvasWhite,
                            border = BorderStroke(1.dp, if (selected) SkyAccent else CardBorder)
                        ) {
                            Text(
                                text = "${if (factor == 1.0f || factor == 2.0f) factor.toInt() else factor}x",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                color = if (selected) SkyDeep else TextSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(results, key = { it.id }) { item ->
                        val scaledKcal = (item.kcalPerUnit * portionFactor).roundToInt().coerceAtLeast(1)
                        val typeLabel = if (item.isExercise) "运动" else "饮食"
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CanvasWhite,
                            border = BorderStroke(1.dp, CardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        DayOsStatusBadge(
                                            text = typeLabel,
                                            textColor = if (!item.isExercise) StatusWarn else MintDeep,
                                            backgroundColor = if (!item.isExercise) StatusWarnBg else MintSoft
                                        )
                                    }
                                    Text(
                                        text = "${item.unitLabel} · ${item.macroNote}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "$scaledKcal kcal",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                        color = if (!item.isExercise) TextPrimary else MintDeep
                                    )
                                    Surface(
                                        onClick = { onAddItem(item, portionFactor) },
                                        shape = RoundedCornerShape(999.dp),
                                        color = MintSoft,
                                        modifier = Modifier.testTag("calorie_add_${item.name}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, tint = MintDeep, modifier = Modifier.size(14.dp))
                                            Text("记入", style = MaterialTheme.typography.labelSmall, color = MintDeep)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = MintDeep)
            }
        }
    )
}

@Composable
fun SleepMonitorControlCard(
    live: LiveSleepMonitorState,
    onStartMonitor: () -> Unit,
    onStopMonitor: () -> Unit,
    onOpenManualDialog: () -> Unit
) {
    val elapsedText = remember(live.elapsedSeconds) {
        val h = live.elapsedSeconds / 3600L
        val m = (live.elapsedSeconds % 3600L) / 60L
        val s = live.elapsedSeconds % 60L
        String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
    }

    DayOsCard(
        containerColor = if (live.isMonitoring) Color(0xFFF0FDF8) else CardWhite,
        borderColor = if (live.isMonitoring) MintPrimary.copy(alpha = 0.55f) else CardBorder
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (live.isMonitoring) MintPrimary else SkySoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (live.isMonitoring) Icons.Default.Mic else Icons.Default.Bedtime,
                        contentDescription = null,
                        tint = if (live.isMonitoring) Color.White else SkyDeep,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text("夜间睡眠监测（后台静默监听）", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(
                        text = live.statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (live.isMonitoring) MintDeep else TextSecondary
                    )
                }
            }
            DayOsStatusBadge(
                text = if (live.isMonitoring) "${live.currentDb} dB" else "本地离线",
                textColor = if (live.isMonitoring) MintDeep else SkyDeep,
                backgroundColor = if (live.isMonitoring) MintSoft else SkySoft
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (live.isMonitoring) {
            // Live timer + real-time acoustic dB visualizer bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("监测已持续", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Text(
                        text = elapsedText,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MintDeep
                    )
                }
                Canvas(
                    modifier = Modifier
                        .width(150.dp)
                        .height(44.dp)
                ) {
                    val bars = live.recentDbLevels.ifEmpty { List(20) { 28 } }
                    val gap = 3.dp.toPx()
                    val barW = ((size.width - gap * (bars.size - 1)) / bars.size).coerceAtLeast(2f)
                    bars.forEachIndexed { idx, db ->
                        val norm = ((db - 24f) / 56f).coerceIn(0.12f, 1f)
                        val barH = size.height * norm
                        val barColor = when {
                            db >= 56 -> StatusDanger
                            db >= 48 -> StatusWarn
                            else -> MintPrimary
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(idx * (barW + gap), size.height - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DayOsMetricMiniCard("疑似打鼾", "${live.snoreCount} 次", "低频识别", StatusWarn, StatusWarnBg, Modifier.weight(1f))
                DayOsMetricMiniCard("疑似梦话", "${live.sleepTalkCount} 次", "人声频段", SkyDeep, SkySoft, Modifier.weight(1f))
                DayOsMetricMiniCard("翻身/声响", "${live.noiseCount} 次", "环境波动", TextSecondary, CanvasWhite, Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(12.dp))

            DayOsPrimaryButton(
                text = "结束睡眠并生成综合报告",
                icon = Icons.Default.Stop,
                onClick = onStopMonitor,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sleep_stop_monitor_button")
            )
        } else {
            Text(
                text = "睡前点击「开始睡眠监测」，应用将在后台持续监听本地麦克风声学特征，自动识别打鼾、梦话与深浅睡眠周期，早起结束即生成综合评分；数据 100% 留存本机。",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DayOsPrimaryButton(
                    text = "开始睡眠监测",
                    icon = Icons.Default.Bedtime,
                    onClick = onStartMonitor,
                    modifier = Modifier
                        .weight(1.2f)
                        .testTag("sleep_start_monitor_button")
                )
                DayOsSecondaryButton(
                    text = "手动补录",
                    icon = Icons.Default.EditCalendar,
                    onClick = onOpenManualDialog,
                    modifier = Modifier
                        .weight(0.8f)
                        .testTag("sleep_manual_log_button")
                )
            }
        }
    }
}

@Composable
fun SleepStagesBreakdownCard(sleep: SleepOverview) {
    val total = (sleep.deepMinutes + sleep.lightMinutes + sleep.remMinutes + sleep.awakeMinutes).coerceAtLeast(1)
    val deepFrac = sleep.deepMinutes.toFloat() / total
    val lightFrac = sleep.lightMinutes.toFloat() / total
    val remFrac = sleep.remMinutes.toFloat() / total
    val awakeFrac = sleep.awakeMinutes.toFloat() / total

    DayOsCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("深浅睡眠分期结构", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            DayOsStatusBadge(
                text = "打鼾 ${sleep.snoreCount} · 梦话 ${sleep.sleepTalkCount}",
                textColor = if (sleep.snoreCount > 3) StatusWarn else MintDeep,
                backgroundColor = if (sleep.snoreCount > 3) StatusWarnBg else MintSoft
            )
        }
        Spacer(modifier = Modifier.height(12.dp))

        // Stacked horizontal bar
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(999.dp))
        ) {
            var x = 0f
            val segments = listOf(
                deepFrac to MintPrimary,
                lightFrac to SkyAccent,
                remFrac to Color(0xFF8B5CF6),
                awakeFrac to StatusWarn
            )
            segments.forEach { (frac, color) ->
                val w = size.width * frac
                if (w > 0.5f) {
                    drawRect(color = color, topLeft = Offset(x, 0f), size = Size(w, size.height))
                    x += w
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StageLegendChip("重度/深睡", "${sleep.deepMinutes}分", MintPrimary, Modifier.weight(1f))
            StageLegendChip("轻度睡眠", "${sleep.lightMinutes}分", SkyAccent, Modifier.weight(1f))
            StageLegendChip("REM 眼动", "${sleep.remMinutes}分", Color(0xFF8B5CF6), Modifier.weight(1f))
            StageLegendChip("清醒片段", "${sleep.awakeMinutes}分", StatusWarn, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StageLegendChip(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = CanvasWhite,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                color = TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SleepAudioEventsCard(events: List<SleepAudioEventRecord>) {
    var playingId by remember { mutableStateOf<String?>(null) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            }
            mediaPlayer = null
        }
    }

    fun toggleClipPlayback(event: SleepAudioEventRecord) {
        if (playingId == event.id) {
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            }
            mediaPlayer = null
            playingId = null
            return
        }
        if (event.clipPath.isBlank() || !File(event.clipPath).exists()) return
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            val mp = MediaPlayer().apply {
                setDataSource(event.clipPath)
                setOnCompletionListener {
                    playingId = null
                    runCatching { release() }
                    mediaPlayer = null
                }
                prepare()
                start()
            }
            mediaPlayer = mp
            playingId = event.id
        }
    }

    DayOsCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.GraphicEq, contentDescription = null, tint = SkyAccent, modifier = Modifier.size(18.dp))
                Text("打鼾与梦话声学片段", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            }
            DayOsStatusBadge("${events.size} 条记录", SkyDeep, SkySoft)
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (events.isEmpty()) {
            Text(
                text = "暂无捕捉到的打鼾或梦话片段。开启「开始睡眠监测」后，系统检测到超过阈值的打鼾或人声会自动本地录制短音频供晨起回听。",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                events.take(10).forEach { evt ->
                    val isSnore = evt.eventType == "SNORE"
                    val isTalk = evt.eventType == "SLEEP_TALK"
                    val hasClip = evt.clipPath.isNotBlank() && File(evt.clipPath).exists()
                    val isPlaying = playingId == evt.id

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CanvasWhite,
                        border = BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (isSnore) StatusWarnBg else if (isTalk) SkySoft else MintSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isTalk) Icons.Default.RecordVoiceOver else Icons.Default.GraphicEq,
                                        contentDescription = null,
                                        tint = if (isSnore) StatusWarn else if (isTalk) SkyDeep else MintDeep,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(evt.typeLabel, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        Text(
                                            text = "${evt.peakDb} dB",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                            color = if (isSnore) StatusWarn else SkyDeep
                                        )
                                    }
                                    Text(
                                        text = "${evt.timeLabel} · 持续 ${evt.durationSec} 秒",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            if (hasClip) {
                                IconButton(onClick = { toggleClipPlayback(evt) }) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                                        contentDescription = if (isPlaying) "停止回听" else "回听声学片段",
                                        tint = MintPrimary
                                    )
                                }
                            } else {
                                DayOsStatusBadge("声学标记", TextMuted, CardWhite)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ManualSleepLogDialog(
    defaultBedTime: String,
    defaultWakeTime: String,
    onDismiss: () -> Unit,
    onSave: (bedTime: String, wakeTime: String, note: String) -> Unit
) {
    var bedTime by remember { mutableStateOf(defaultBedTime) }
    var wakeTime by remember { mutableStateOf(defaultWakeTime) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardWhite,
        title = { Text("手动补录昨晚睡眠") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "输入入睡与起床时间（24 小时制 HH:mm），系统将自动计算睡眠时长与综合评分。",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = bedTime,
                        onValueChange = { bedTime = it },
                        label = { Text("入睡时间") },
                        placeholder = { Text("23:10") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = wakeTime,
                        onValueChange = { wakeTime = it },
                        label = { Text("起床时间") },
                        placeholder = { Text("06:45") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("睡眠感受备注（可选）") },
                    placeholder = { Text("如：入睡快、精神饱满") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(bedTime.trim().ifBlank { "23:00" }, wakeTime.trim().ifBlank { "06:30" }, note.trim())
            }) {
                Text("保存记录", color = MintDeep)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = TextSecondary)
            }
        }
    )
}
