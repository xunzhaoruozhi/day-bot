package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.core.hardware.GpsWorkoutTracker
import com.example.core.hardware.MotionState
import com.example.data.DayOsUiState
import com.example.data.WorkoutSessionRecord
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsMetricMiniCard
import com.example.ui.components.DayOsPrimaryButton
import com.example.ui.components.DayOsSecondaryButton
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
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel
import java.util.Locale

@Composable
fun WorkoutTrackScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val telemetry = state.liveWorkout
    var selectedSession by remember { mutableStateOf<WorkoutSessionRecord?>(null) }
    var permissionDeniedNotice by remember { mutableStateOf(false) }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val grantedLocation = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (grantedLocation) {
            permissionDeniedNotice = false
            viewModel.startGpsWorkout()
        } else {
            permissionDeniedNotice = true
        }
    }

    fun requestAndStartTracking() {
        if (hasLocationPermission()) {
            permissionDeniedNotice = false
            viewModel.startGpsWorkout()
        } else {
            val perms = buildList {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(Manifest.permission.ACTIVITY_RECOGNITION)
                }
            }.toTypedArray()
            permissionLauncher.launch(perms)
        }
    }

    val elapsedFormatted = remember(telemetry.elapsedSeconds) {
        val mins = telemetry.elapsedSeconds / 60L
        val secs = telemetry.elapsedSeconds % 60L
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = "GPS 户外运动轨迹",
            subtitle = "仅前台使用定位 · 实时路线、运动状态与距离记录",
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Activity mode selector
            item {
                val modes = listOf("户外健走", "户外慢跑", "户外骑行")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    modes.forEach { mode ->
                        val selected = telemetry.activityType == mode
                        Surface(
                            onClick = { if (!telemetry.isTracking) viewModel.selectWorkoutActivityType(mode) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MintSoft else CardWhite,
                            border = BorderStroke(1.dp, if (selected) MintPrimary else CardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("workout_mode_$mode")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val icon = when (mode) {
                                    "户外健走" -> Icons.AutoMirrored.Filled.DirectionsWalk
                                    "户外慢跑" -> Icons.AutoMirrored.Filled.DirectionsRun
                                    else -> Icons.AutoMirrored.Filled.DirectionsBike
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) MintDeep else TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(5.dp))
                                Text(
                                    text = mode,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) MintDeep else TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            if (permissionDeniedNotice) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = StatusWarnBg,
                        border = BorderStroke(1.dp, StatusWarn.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.LocationOff, contentDescription = null, tint = StatusWarn)
                            Text(
                                text = "未获得定位权限，无法读取真实 GPS 路线与距离。请允许应用在前台使用时访问位置信息。",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF92400E)
                            )
                        }
                    }
                }
            }

            // Live GPS Route Map Canvas Card
            item {
                DayOsCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.GpsFixed, contentDescription = null, tint = MintPrimary, modifier = Modifier.size(18.dp))
                            Text(
                                text = telemetry.gpsStatusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                        }
                        DayOsStatusBadge(
                            text = telemetry.motionState.label,
                            textColor = if (telemetry.motionState == MotionState.IDLE) TextSecondary else MintDeep,
                            backgroundColor = if (telemetry.motionState == MotionState.IDLE) CanvasWhite else MintSoft
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    val rawPoints = remember(telemetry.routePoints) {
                        telemetry.routePoints.map { it.latitude to it.longitude }
                    }
                    GpsRouteCanvas(
                        points = rawPoints,
                        isTracking = telemetry.isTracking,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Big Distance & Elapsed Time Display
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text("累计距离", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = String.format(Locale.US, "%.2f", telemetry.distanceKm),
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 34.sp
                                    ),
                                    color = TextPrimary
                                )
                                Text(
                                    text = " km",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("运动用时", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            Text(
                                text = elapsedFormatted,
                                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                                color = MintDeep
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DayOsMetricMiniCard(
                            label = "平均配速",
                            value = telemetry.paceMinutesPerKm,
                            badge = "/km",
                            badgeColor = SkyDeep,
                            badgeBg = SkySoft,
                            modifier = Modifier.weight(1f)
                        )
                        DayOsMetricMiniCard(
                            label = "实时步数",
                            value = "${telemetry.steps}",
                            badge = "步",
                            badgeColor = MintDeep,
                            badgeBg = MintSoft,
                            modifier = Modifier.weight(1f)
                        )
                        DayOsMetricMiniCard(
                            label = "预估消耗",
                            value = "${telemetry.estimatedKcal}",
                            badge = "kcal",
                            badgeColor = TextSecondary,
                            badgeBg = CanvasWhite,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (!telemetry.isTracking) {
                        DayOsPrimaryButton(
                            text = "开始 GPS 实时记录",
                            icon = Icons.Default.PlayArrow,
                            onClick = { requestAndStartTracking() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("workout_start_button")
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DayOsSecondaryButton(
                                text = if (telemetry.isPaused) "继续运动" else "暂停",
                                icon = if (telemetry.isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                onClick = { viewModel.togglePauseGpsWorkout() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("workout_pause_button")
                            )
                            DayOsPrimaryButton(
                                text = "结束并保存",
                                icon = Icons.Default.Stop,
                                onClick = { viewModel.finishAndSaveGpsWorkout() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("workout_finish_button")
                            )
                        }
                    }
                }
            }

            // Saved Workout History
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("本地运动轨迹历史", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    DayOsStatusBadge("${state.workoutSessions.size} 条记录", SkyDeep, SkySoft)
                }
            }

            if (state.workoutSessions.isEmpty()) {
                item {
                    DayOsCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(MintSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Route, contentDescription = null, tint = MintDeep)
                            }
                            Column {
                                Text("暂无本地 GPS 轨迹记录", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    "点击上方「开始 GPS 实时记录」，户外步行、跑步或骑行结束后将自动保存路线并同步至今日运动消耗。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            } else {
                items(state.workoutSessions, key = { it.id }) { session ->
                    DayOsCard(
                        onClick = { selectedSession = session },
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.testTag("workout_history_${session.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MintSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Route, contentDescription = null, tint = MintDeep)
                                }
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(session.activityType, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                        DayOsStatusBadge(session.motionStateLabel, MintDeep, MintSoft)
                                    }
                                    Text("${session.dateLabel} · 用时 ${session.durationFormatted} · 配速 ${session.avgPaceText}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${String.format(Locale.US, "%.2f", session.distanceKm)} km",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MintDeep
                                )
                                Text(
                                    text = "${session.caloriesKcal} kcal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    selectedSession?.let { session ->
        val decodedPoints = remember(session.encodedRoute) {
            GpsWorkoutTracker.decodeRoutePoints(session.encodedRoute)
        }
        var replayProgress by remember(session.id) { mutableFloatStateOf(0f) }
        var isPlaying by remember(session.id) { mutableStateOf(decodedPoints.size >= 2) }
        var speedMultiplier by remember(session.id) { mutableFloatStateOf(1f) }

        LaunchedEffect(session.id, isPlaying, speedMultiplier) {
            if (!isPlaying || decodedPoints.size < 2) return@LaunchedEffect
            if (replayProgress >= 0.995f) replayProgress = 0f
            while (isPlaying && replayProgress < 1f) {
                delay(32L)
                replayProgress = (replayProgress + 0.008f * speedMultiplier).coerceAtMost(1f)
            }
            if (replayProgress >= 1f) {
                isPlaying = false
            }
        }

        val currentKm = session.distanceKm * replayProgress
        val currentSec = (session.durationSeconds * replayProgress).toLong()
        val currentElapsedText = String.format(Locale.US, "%02d:%02d", currentSec / 60L, currentSec % 60L)

        AlertDialog(
            onDismissRequest = { selectedSession = null },
            containerColor = CardWhite,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${session.activityType} · 轨迹回放", style = MaterialTheme.typography.titleLarge)
                    DayOsStatusBadge("${(replayProgress * 100).toInt()}%", MintDeep, MintSoft)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GpsRouteCanvas(
                        points = decodedPoints,
                        isTracking = false,
                        replayProgress = if (decodedPoints.size >= 2) replayProgress else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "已行进 ${String.format(Locale.US, "%.2f", currentKm)} / ${String.format(Locale.US, "%.2f", session.distanceKm)} km",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = MintDeep
                        )
                        Text(
                            text = "$currentElapsedText / ${session.durationFormatted}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                            color = TextSecondary
                        )
                    }

                    if (decodedPoints.size >= 2) {
                        Slider(
                            value = replayProgress,
                            onValueChange = {
                                isPlaying = false
                                replayProgress = it
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = MintPrimary,
                                activeTrackColor = MintPrimary
                            ),
                            modifier = Modifier.testTag("workout_replay_slider")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DayOsPrimaryButton(
                                text = if (isPlaying) "暂停" else "播放回放",
                                icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                onClick = {
                                    if (!isPlaying && replayProgress >= 0.99f) replayProgress = 0f
                                    isPlaying = !isPlaying
                                },
                                modifier = Modifier
                                    .weight(1.2f)
                                    .testTag("workout_replay_toggle_button")
                            )
                            DayOsSecondaryButton(
                                text = "重播",
                                icon = Icons.Default.Replay,
                                onClick = {
                                    replayProgress = 0f
                                    isPlaying = true
                                },
                                modifier = Modifier.weight(0.8f)
                            )
                            Surface(
                                onClick = {
                                    speedMultiplier = when (speedMultiplier) {
                                        1f -> 2f
                                        2f -> 4f
                                        else -> 1f
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = SkySoft,
                                border = BorderStroke(1.dp, SkyAccent.copy(alpha = 0.4f)),
                                modifier = Modifier.testTag("workout_replay_speed_button")
                            ) {
                                Text(
                                    text = "${speedMultiplier.toInt()}x",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                    color = SkyDeep,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = "${session.dateLabel} · 消耗 ${session.caloriesKcal} kcal · ${session.note}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedSession = null }) {
                    Text("关闭", color = MintDeep)
                }
            }
        )
    }
}

@Composable
private fun GpsRouteCanvas(
    points: List<Pair<Double, Double>>,
    isTracking: Boolean,
    replayProgress: Float? = null,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFF0F7FA)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle technical map grid
            val step = 28.dp.toPx()
            val gridColor = Color(0xFFDCECF4)
            var x = step
            while (x < size.width) {
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                x += step
            }
            var y = step
            while (y < size.height) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                y += step
            }

            if (points.size >= 2) {
                val minLat = points.minOf { it.first }
                val maxLat = points.maxOf { it.first }
                val minLng = points.minOf { it.second }
                val maxLng = points.maxOf { it.second }
                val latSpan = (maxLat - minLat).coerceAtLeast(0.0002)
                val lngSpan = (maxLng - minLng).coerceAtLeast(0.0002)

                val pad = 26.dp.toPx()
                val drawW = (size.width - pad * 2).coerceAtLeast(1f)
                val drawH = (size.height - pad * 2).coerceAtLeast(1f)

                val mapped = points.map { (lat, lng) ->
                    val px = pad + (((lng - minLng) / lngSpan) * drawW).toFloat()
                    val py = pad + ((1.0 - (lat - minLat) / latSpan) * drawH).toFloat()
                    Offset(px, py)
                }

                val fullPath = Path().apply {
                    moveTo(mapped.first().x, mapped.first().y)
                    for (i in 1 until mapped.size) {
                        lineTo(mapped[i].x, mapped[i].y)
                    }
                }

                if (replayProgress != null) {
                    // Ghost base route from start to end
                    drawPath(
                        path = fullPath,
                        color = Color(0xFFCBDCE8),
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    val clamped = replayProgress.coerceIn(0f, 1f)
                    val segCount = mapped.size - 1
                    val exactPos = clamped * segCount
                    val lastFullIdx = exactPos.toInt().coerceIn(0, segCount)
                    val frac = (exactPos - lastFullIdx).coerceIn(0f, 1f)
                    val headPoint = if (lastFullIdx < segCount) {
                        val a = mapped[lastFullIdx]
                        val b = mapped[lastFullIdx + 1]
                        Offset(a.x + (b.x - a.x) * frac, a.y + (b.y - a.y) * frac)
                    } else {
                        mapped.last()
                    }

                    val activePath = Path().apply {
                        moveTo(mapped.first().x, mapped.first().y)
                        for (i in 1..lastFullIdx) {
                            lineTo(mapped[i].x, mapped[i].y)
                        }
                        if (lastFullIdx < segCount) {
                            lineTo(headPoint.x, headPoint.y)
                        }
                    }
                    drawPath(
                        path = activePath,
                        brush = Brush.linearGradient(listOf(MintPrimary, SkyAccent)),
                        style = Stroke(width = 5.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Start marker (green)
                    drawCircle(color = Color.White, radius = 7.dp.toPx(), center = mapped.first())
                    drawCircle(color = MintPrimary, radius = 4.5.dp.toPx(), center = mapped.first())

                    // Destination marker (sky ring)
                    drawCircle(color = Color.White, radius = 6.dp.toPx(), center = mapped.last())
                    drawCircle(color = SkyDeep, radius = 3.5.dp.toPx(), center = mapped.last())

                    // Animated moving runner dot
                    drawCircle(color = MintPrimary.copy(alpha = 0.25f), radius = 14.dp.toPx(), center = headPoint)
                    drawCircle(color = Color.White, radius = 7.5.dp.toPx(), center = headPoint)
                    drawCircle(color = SkyAccent, radius = 4.5.dp.toPx(), center = headPoint)
                } else {
                    drawPath(
                        path = fullPath,
                        brush = Brush.linearGradient(listOf(MintPrimary, SkyAccent)),
                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Start point marker
                    drawCircle(color = Color.White, radius = 7.dp.toPx(), center = mapped.first())
                    drawCircle(color = MintPrimary, radius = 4.5.dp.toPx(), center = mapped.first())

                    // Current / End point marker
                    val last = mapped.last()
                    drawCircle(color = SkyAccent.copy(alpha = 0.22f), radius = 12.dp.toPx(), center = last)
                    drawCircle(color = Color.White, radius = 6.dp.toPx(), center = last)
                    drawCircle(color = SkyAccent, radius = 4.dp.toPx(), center = last)
                }
            } else if (points.size == 1) {
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(color = MintPrimary.copy(alpha = 0.18f), radius = 18.dp.toPx(), center = center)
                drawCircle(color = Color.White, radius = 7.dp.toPx(), center = center)
                drawCircle(color = MintPrimary, radius = 4.5.dp.toPx(), center = center)
            }
        }

        if (points.isEmpty()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Route,
                    contentDescription = null,
                    tint = SkyAccent.copy(alpha = 0.7f),
                    modifier = Modifier.size(30.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (isTracking) "已开启 GPS，移动后将实时绘制轨迹路线" else "开始运动后，这里将实时呈现您的 GPS 移动路线",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}
