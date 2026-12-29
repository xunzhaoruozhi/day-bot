package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MintBright
import com.example.ui.theme.MintPrimary
import com.example.ui.theme.SkyAccent
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TwilightEnd
import com.example.ui.theme.TwilightMid
import com.example.ui.theme.TwilightStart

@Composable
fun CircularProgressRing(
    progress: Float,
    centerTitle: String,
    centerSubtitle: String,
    size: Dp = 96.dp,
    strokeWidth: Dp = 9.dp,
    modifier: Modifier = Modifier
) {
    val clamped = progress.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = "$centerSubtitle $centerTitle" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = Color(0xFFE6F0F5),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(MintPrimary, MintBright, SkyAccent, MintPrimary)
                ),
                startAngle = -90f,
                sweepAngle = 360f * clamped,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (centerSubtitle.isNotEmpty()) {
                Text(
                    text = centerSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Text(
                text = centerTitle,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = TextPrimary
            )
        }
    }
}

@Composable
fun GradientBarChart(
    labels: List<String>,
    values: List<Float>,
    maxValue: Float,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 136.dp,
    valueFormatter: (Float) -> String = { String.format("%.1f", it) }
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            values.forEachIndexed { idx, value ->
                val ratio = (value / maxValue).coerceIn(0.08f, 1f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = valueFormatter(value),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 10.sp
                        ),
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.5f)
                            .height((chartHeight - 36.dp) * ratio)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(MintPrimary, Color(0xFF2DD4BF), Color(0xFF7DD3FC))
                                )
                            )
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            labels.forEach { label ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
        }
    }
}

@Composable
fun SmoothTrendLineChart(
    labels: List<String>,
    values: List<Float>,
    modifier: Modifier = Modifier,
    lineColor: Color = MintPrimary,
    secondaryColor: Color = SkyAccent,
    chartHeight: Dp = 140.dp
) {
    if (values.size < 2) return
    val minVal = values.minOrNull() ?: 0f
    val maxVal = values.maxOrNull() ?: 1f
    val range = (maxVal - minVal).coerceAtLeast(0.1f)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            val w = size.width
            val h = size.height
            // Horizontal subtle guide lines
            for (i in 0..3) {
                val y = h * (i / 3f)
                drawLine(
                    color = Color(0xFFE2ECF3),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                )
            }
            val stepX = w / (values.size - 1).coerceAtLeast(1)
            val points = values.mapIndexed { index, v ->
                val x = index * stepX
                val normalized = (v - minVal) / range
                val y = h - (normalized * (h * 0.78f)) - h * 0.1f
                Offset(x, y)
            }

            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 0 until points.lastIndex) {
                    val p0 = points[i]
                    val p1 = points[i + 1]
                    val controlX = (p0.x + p1.x) / 2f
                    cubicTo(controlX, p0.y, controlX, p1.y, p1.x, p1.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(points.last().x, h)
                lineTo(points.first().x, h)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lineColor.copy(alpha = 0.24f),
                        secondaryColor.copy(alpha = 0.04f),
                        Color.Transparent
                    )
                )
            )
            drawPath(
                path = linePath,
                brush = Brush.horizontalGradient(listOf(lineColor, secondaryColor)),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            points.forEachIndexed { idx, pt ->
                drawCircle(
                    color = Color.White,
                    radius = if (idx == points.lastIndex) 5.5.dp.toPx() else 4.dp.toPx(),
                    center = pt
                )
                drawCircle(
                    color = if (idx == points.lastIndex) secondaryColor else lineColor,
                    radius = if (idx == points.lastIndex) 4.dp.toPx() else 2.5.dp.toPx(),
                    center = pt
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labels.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }
    }
}

@Composable
fun BodySilhouetteCanvas(
    selectedPartKey: String,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.semantics { contentDescription = "人体体型围度示意图" }
    ) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f

        val silhouetteBrush = Brush.verticalGradient(
            colors = listOf(Color(0xFF6EE7B7), Color(0xFF34D399), Color(0xFF38BDF8))
        )

        // Head
        drawCircle(
            brush = silhouetteBrush,
            radius = w * 0.135f,
            center = Offset(cx, h * 0.105f)
        )
        // Neck
        drawRoundRect(
            brush = silhouetteBrush,
            topLeft = Offset(cx - w * 0.055f, h * 0.175f),
            size = Size(w * 0.11f, h * 0.055f),
            cornerRadius = CornerRadius(8f, 8f)
        )
        // Torso & shoulders
        val torsoPath = Path().apply {
            moveTo(cx - w * 0.28f, h * 0.24f)
            quadraticTo(cx, h * 0.205f, cx + w * 0.28f, h * 0.24f)
            lineTo(cx + w * 0.23f, h * 0.43f)
            quadraticTo(cx + w * 0.21f, h * 0.49f, cx + w * 0.25f, h * 0.56f)
            lineTo(cx - w * 0.25f, h * 0.56f)
            quadraticTo(cx - w * 0.21f, h * 0.49f, cx - w * 0.23f, h * 0.43f)
            close()
        }
        drawPath(path = torsoPath, brush = silhouetteBrush)

        // Left & Right Arms
        drawRoundRect(
            brush = silhouetteBrush,
            topLeft = Offset(cx - w * 0.37f, h * 0.245f),
            size = Size(w * 0.11f, h * 0.30f),
            cornerRadius = CornerRadius(w * 0.055f, w * 0.055f)
        )
        drawRoundRect(
            brush = silhouetteBrush,
            topLeft = Offset(cx + w * 0.26f, h * 0.245f),
            size = Size(w * 0.11f, h * 0.30f),
            cornerRadius = CornerRadius(w * 0.055f, w * 0.055f)
        )

        // Left & Right Legs
        drawRoundRect(
            brush = silhouetteBrush,
            topLeft = Offset(cx - w * 0.22f, h * 0.54f),
            size = Size(w * 0.18f, h * 0.41f),
            cornerRadius = CornerRadius(w * 0.09f, w * 0.09f)
        )
        drawRoundRect(
            brush = silhouetteBrush,
            topLeft = Offset(cx + w * 0.04f, h * 0.54f),
            size = Size(w * 0.18f, h * 0.41f),
            cornerRadius = CornerRadius(w * 0.09f, w * 0.09f)
        )

        // Measurement guide lines
        data class Guide(val key: String, val yRatio: Float, val xStart: Float, val xEnd: Float)
        val guides = listOf(
            Guide("neck", 0.20f, cx - w * 0.09f, cx + w * 0.09f),
            Guide("shoulder", 0.255f, cx - w * 0.32f, cx + w * 0.32f),
            Guide("chest", 0.33f, cx - w * 0.26f, cx + w * 0.26f),
            Guide("arm", 0.37f, cx + w * 0.24f, cx + w * 0.39f),
            Guide("waist", 0.445f, cx - w * 0.23f, cx + w * 0.23f),
            Guide("hip", 0.535f, cx - w * 0.27f, cx + w * 0.27f),
            Guide("thigh", 0.65f, cx - w * 0.24f, cx - w * 0.02f),
            Guide("calf", 0.81f, cx + w * 0.03f, cx + w * 0.23f)
        )
        guides.forEach { g ->
            val active = g.key == selectedPartKey
            val y = h * g.yRatio
            drawLine(
                color = if (active) Color(0xFF0F172A) else Color.White.copy(alpha = 0.9f),
                start = Offset(g.xStart, y),
                end = Offset(g.xEnd, y),
                strokeWidth = if (active) 3.dp.toPx() else 1.8.dp.toPx(),
                cap = StrokeCap.Round
            )
            if (active) {
                drawCircle(
                    color = SkyAccent,
                    radius = 4.dp.toPx(),
                    center = Offset((g.xStart + g.xEnd) / 2f, y)
                )
            }
        }
    }
}

@Composable
fun SleepTwilightHeaderCard(
    score: Int,
    rating: String,
    avgDuration: String,
    bedTime: String,
    wakeTime: String,
    deepRatio: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(TwilightStart, TwilightMid, TwilightEnd)
                )
            )
    ) {
        // Subtle twilight stars & rolling horizon
        Canvas(modifier = Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            // Crescent moon
            drawCircle(
                color = Color(0xFFFEF08A).copy(alpha = 0.85f),
                radius = 18.dp.toPx(),
                center = Offset(w * 0.85f, h * 0.24f)
            )
            drawCircle(
                color = TwilightMid,
                radius = 16.dp.toPx(),
                center = Offset(w * 0.885f, h * 0.21f)
            )
            // Soft twinkling stars
            listOf(
                Offset(w * 0.14f, h * 0.20f) to 2.5f,
                Offset(w * 0.34f, h * 0.15f) to 2.0f,
                Offset(w * 0.56f, h * 0.22f) to 2.5f,
                Offset(w * 0.72f, h * 0.14f) to 1.8f,
                Offset(w * 0.24f, h * 0.32f) to 1.8f
            ).forEach { (pt, r) ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.65f),
                    radius = r.dp.toPx(),
                    center = pt
                )
            }
            // Rolling mountain wave at bottom
            val hillPath = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * 0.74f)
                quadraticTo(w * 0.28f, h * 0.58f, w * 0.54f, h * 0.76f)
                quadraticTo(w * 0.78f, h * 0.90f, w, h * 0.68f)
                lineTo(w, h)
                close()
            }
            drawPath(path = hillPath, color = Color.White.copy(alpha = 0.08f))
        }

        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "睡眠质量",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "$score",
                            style = MaterialTheme.typography.displaySmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 38.sp
                            ),
                            color = Color.White
                        )
                        Text(
                            text = " 分",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    DayOsStatusBadge(
                        text = rating,
                        textColor = Color(0xFF065F46),
                        backgroundColor = Color(0xFFA7F3D0)
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    SleepMetaRow("平均时长", avgDuration)
                    SleepMetaRow("入睡时间", bedTime)
                    SleepMetaRow("醒来时间", wakeTime)
                    SleepMetaRow("深睡占比", deepRatio)
                }
            }
        }
    }
}

@Composable
private fun SleepMetaRow(label: String, value: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.75f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
            color = Color.White
        )
    }
}
