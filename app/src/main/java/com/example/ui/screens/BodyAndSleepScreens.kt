package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.core.result.AppResult
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt
import com.example.data.BodyMeasurement
import com.example.data.DayOsUiState
import com.example.ui.components.BodySilhouetteCanvas
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsMetricMiniCard
import com.example.ui.components.DayOsPrimaryButton
import com.example.ui.components.DayOsRobotAvatar
import com.example.ui.components.DayOsSecondaryButton
import com.example.ui.components.DayOsSegmentedTabs
import com.example.ui.components.DayOsStatusBadge
import com.example.ui.components.DayOsTopBar
import com.example.ui.components.GradientBarChart
import com.example.ui.components.SleepTwilightHeaderCard
import com.example.ui.components.SmoothTrendLineChart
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
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarn
import com.example.ui.theme.StatusWarnBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.DayOsViewModel
import java.util.Locale

@Composable
fun BodyScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    initialTab: Int = 0,
    onBack: () -> Unit,
    onOpenWorkoutTrack: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    var selectedPartKey by remember { mutableStateOf("waist") }
    var editingMeasurement by remember { mutableStateOf<BodyMeasurement?>(null) }
    var editInput by remember { mutableStateOf("") }
    var showAddLogDialog by remember { mutableStateOf(false) }
    var draftLogPhotoPath by remember { mutableStateOf("") }
    var showCalorieLookupDialog by remember { mutableStateOf(false) }
    var showRecipeExplorer by remember { mutableStateOf(false) }
    var recipeInitialKeyword by remember { mutableStateOf("") }
    var zoomedMealPhoto by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showManualSleepDialog by remember { mutableStateOf(false) }
    var showCompareDialog by remember { mutableStateOf(false) }
    var showWeightDialog by remember { mutableStateOf(false) }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            scope.launch {
                draftLogPhotoPath = viewModel.saveMealPhotoBitmap(bitmap)
                showAddLogDialog = true
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                draftLogPhotoPath = viewModel.copyMealPhotoUri(uri)
                showAddLogDialog = true
            }
        }
    }

    val sleepPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        // Even if microphone is denied, SleepMonitorForegroundService degrades gracefully to timer mode
        viewModel.startSleepMonitor()
    }

    fun requestAndStartSleepMonitor() {
        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val hasNotif = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (hasMic && hasNotif) {
            viewModel.startSleepMonitor()
        } else {
            val perms = buildList {
                add(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
            sleepPermissionLauncher.launch(perms)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        DayOsTopBar(
            title = if (selectedTab == 3) "睡眠管理" else "身体档案",
            subtitle = "体型围度 · 身体成分 · 饮食运动 · 睡眠趋势",
            onBack = onBack
        )

        DayOsSegmentedTabs(
            tabs = listOf("体型围度", "身体成分", "饮食运动", "睡眠管理"),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    // Silhouette + 8 circumference items (mirrors reference bottom-left screen)
                    item {
                        DayOsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BodySilhouetteCanvas(
                                    selectedPartKey = selectedPartKey,
                                    modifier = Modifier
                                        .width(126.dp)
                                        .height(312.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    state.body.measurements.forEach { m ->
                                        val isSelected = m.key == selectedPartKey
                                        Surface(
                                            onClick = {
                                                selectedPartKey = m.key
                                                editingMeasurement = m
                                                editInput = String.format(Locale.US, "%.1f", m.valueCm)
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isSelected) MintSoft else Color(0xFFF8FBFD),
                                            border = BorderStroke(
                                                1.dp,
                                                if (isSelected) MintPrimary else CardBorder
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("measure_${m.key}")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = m.label,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (isSelected) MintDeep else TextPrimary
                                                )
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Text(
                                                        text = "${String.format(Locale.US, "%.1f", m.valueCm)} cm",
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontFamily = JetBrainsMonoFamily,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = TextPrimary
                                                    )
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                        contentDescription = "编辑${m.label}",
                                                        tint = TextMuted,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DayOsSecondaryButton(
                                    text = "历史趋势",
                                    icon = Icons.Default.History,
                                    onClick = { selectedTab = 1 },
                                    modifier = Modifier.weight(1f)
                                )
                                DayOsSecondaryButton(
                                    text = "体型对比",
                                    icon = Icons.Default.CameraAlt,
                                    onClick = { showCompareDialog = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // 30-day delta highlight card
                    item {
                        DayOsCard {
                            Text("体型变化（近 30 天）", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val highlights = listOf("chest", "waist", "hip").mapNotNull { k ->
                                    state.body.measurements.firstOrNull { it.key == k }
                                }
                                highlights.forEach { m ->
                                    DayOsMetricMiniCard(
                                        label = m.label,
                                        value = "${if (m.delta30dCm <= 0) "" else "+"}${String.format(Locale.US, "%.1f", m.delta30dCm)} cm",
                                        badge = "持续优化",
                                        badgeColor = MintDeep,
                                        badgeBg = MintSoft,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Body composition & trends
                    item {
                        DayOsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("基础身体指标", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                                    Text(
                                        "身高 ${state.profile.heightCm.toInt()} cm · 目标体重 ${state.profile.targetWeightKg} kg",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                TextButton(onClick = { showWeightDialog = true }) {
                                    Text("更新体重", color = MintDeep)
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DayOsMetricMiniCard("体重", "${state.profile.currentWeightKg}kg", "稳步下降", MintDeep, MintSoft, Modifier.weight(1f))
                                DayOsMetricMiniCard("BMI", String.format(Locale.US, "%.1f", state.profile.bmi), "正常范围", SkyDeep, SkySoft, Modifier.weight(1f))
                                DayOsMetricMiniCard("体脂率", "${state.body.bodyFatPercent}%", "良好", MintDeep, MintSoft, Modifier.weight(1f))
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DayOsMetricMiniCard("基础代谢", "${state.body.bmrKcal}", "kcal/天", TextSecondary, CanvasWhite, Modifier.weight(1f))
                                DayOsMetricMiniCard("身体评分", "${state.body.bodyScore}分", "优秀", StatusSuccess, StatusSuccessBg, Modifier.weight(1f))
                                DayOsMetricMiniCard("累计减重", "-${String.format(Locale.US, "%.1f", state.profile.weightLostKg)}kg", "第3周", MintDeep, MintSoft, Modifier.weight(1f))
                            }
                        }
                    }

                    item {
                        DayOsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("近 7 日体重趋势 (kg)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                DayOsStatusBadge("净变化 -0.9 kg", MintDeep, MintSoft)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            SmoothTrendLineChart(
                                labels = state.body.weightTrendLabels,
                                values = state.body.weightTrendValues
                            )
                        }
                    }
                }

                2 -> {
                    // Diet & Exercise
                    item {
                        DayOsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("今日热量平衡", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                DayOsStatusBadge(
                                    text = "目标 ${state.body.targetCalorieKcal} kcal",
                                    textColor = SkyDeep,
                                    backgroundColor = SkySoft
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("饮食摄入", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text(
                                        "${state.body.consumedCalorieKcal} kcal",
                                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                                        color = TextPrimary
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("运动消耗", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    Text(
                                        "${state.body.burnedCalorieKcal} kcal",
                                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFamily),
                                        color = MintDeep
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            val ratio = (state.body.consumedCalorieKcal.toFloat() / state.body.targetCalorieKcal).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = MintPrimary,
                                trackColor = Color(0xFFE5EFF5),
                                strokeCap = StrokeCap.Round
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DayOsPrimaryButton(
                                    text = "记录饮食/运动",
                                    icon = Icons.Default.Add,
                                    onClick = {
                                        draftLogPhotoPath = ""
                                        showAddLogDialog = true
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("body_add_log_button")
                                )
                                DayOsSecondaryButton(
                                    text = "查热量百科",
                                    icon = Icons.Default.Search,
                                    onClick = { showCalorieLookupDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("body_calorie_lookup_button")
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                DayOsSecondaryButton(
                                    text = "拍照记录",
                                    icon = Icons.Default.CameraAlt,
                                    onClick = { cameraPreviewLauncher.launch(null) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("body_camera_meal_button")
                                )
                                DayOsSecondaryButton(
                                    text = "相册选图",
                                    icon = Icons.Default.PhotoLibrary,
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("body_gallery_meal_button")
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            DayOsSecondaryButton(
                                text = "进入 GPS 户外运动与路线轨迹",
                                icon = Icons.Default.GpsFixed,
                                onClick = onOpenWorkoutTrack,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("body_open_gps_workout_button")
                            )
                        }
                    }

                    // Xiachufang (下厨房) Real Recipe Integration Card
                    item {
                        DayOsCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(StatusWarnBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.RestaurantMenu,
                                            contentDescription = "下厨房菜谱",
                                            tint = StatusWarn,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column {
                                        Text("下厨房菜谱联动", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                        Text(
                                            "官方 9 大分类 · 实时搜菜谱 · 食材步骤 · 一键记入饮食",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                if (state.savedRecipes.isNotEmpty()) {
                                    DayOsStatusBadge(
                                        text = "已藏 ${state.savedRecipes.size}",
                                        textColor = MintDeep,
                                        backgroundColor = MintSoft
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val quickTags = listOf("减脂鸡胸肉", "快手早餐", "低脂汤", "高蛋白晚餐", "水煮牛肉", "番茄炒蛋")
                                items(quickTags) { kw ->
                                    Surface(
                                        onClick = {
                                            recipeInitialKeyword = kw
                                            showRecipeExplorer = true
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(0xFFF6F9FC),
                                        border = BorderStroke(1.dp, CardBorder)
                                    ) {
                                        Text(
                                            text = kw,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = TextPrimary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            DayOsPrimaryButton(
                                text = "打开下厨房搜菜谱与分类库",
                                icon = Icons.Default.RestaurantMenu,
                                onClick = {
                                    recipeInitialKeyword = ""
                                    showRecipeExplorer = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("body_open_xiachufang_button")
                            )
                        }
                    }

                    // Daily Meal Photo Wall (visible when user has uploaded/photographed meals)
                    val mealPhotos = state.body.logs.filter { it.photoPath.isNotBlank() && File(it.photoPath).exists() }
                    if (mealPhotos.isNotEmpty()) {
                        item {
                            DayOsCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("每日饮食照片墙", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    DayOsStatusBadge("${mealPhotos.size} 张实拍", MintDeep, MintSoft)
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(mealPhotos, key = { "photo_${it.id}" }) { meal ->
                                        Surface(
                                            onClick = { zoomedMealPhoto = meal.photoPath to "${meal.title} · ${meal.kcal} kcal" },
                                            shape = RoundedCornerShape(14.dp),
                                            color = Color(0xFFF8FBFD),
                                            border = BorderStroke(1.dp, CardBorder),
                                            modifier = Modifier
                                                .width(136.dp)
                                                .testTag("meal_photo_card_${meal.id}")
                                        ) {
                                            Column {
                                                AsyncImage(
                                                    model = File(meal.photoPath),
                                                    contentDescription = meal.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(92.dp)
                                                )
                                                Column(modifier = Modifier.padding(8.dp)) {
                                                    Text(
                                                        text = meal.title,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${meal.time} · ${meal.kcal} kcal",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                                                        color = TextSecondary
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(state.body.logs, key = { it.id }) { log ->
                        val isDiet = log.type == "饮食"
                        val hasPhoto = log.photoPath.isNotBlank() && File(log.photoPath).exists()
                        DayOsCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (hasPhoto) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { zoomedMealPhoto = log.photoPath to "${log.title} · ${log.kcal} kcal" }
                                    ) {
                                        MealPhotoThumbnail(photoPath = log.photoPath)
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isDiet) StatusWarnBg else MintSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isDiet) Icons.Default.Restaurant else Icons.Default.DirectionsRun,
                                            contentDescription = null,
                                            tint = if (isDiet) StatusWarn else MintPrimary
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(log.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Text(
                                        "${log.time}${if (log.note.isNotBlank()) " · ${log.note}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${if (isDiet) "+" else "-"}${log.kcal} kcal",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                        color = if (isDiet) TextPrimary else MintDeep
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.deleteDietOrExerciseLog(log.id, log.type) },
                                    modifier = Modifier.testTag("delete_body_log_${log.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "删除${log.title}",
                                        tint = TextMuted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                3 -> {
                    // Snail-Sleep-Style Real Background Sleep Monitoring & Stage Analytics
                    item {
                        SleepMonitorControlCard(
                            live = state.liveSleepMonitor,
                            onStartMonitor = { requestAndStartSleepMonitor() },
                            onStopMonitor = { viewModel.stopSleepMonitorAndSave() },
                            onOpenManualDialog = { showManualSleepDialog = true }
                        )
                    }

                    item {
                        val s = state.body.sleep
                        SleepTwilightHeaderCard(
                            score = s.score,
                            rating = s.rating,
                            avgDuration = s.avgDuration,
                            bedTime = s.bedTime,
                            wakeTime = s.wakeTime,
                            deepRatio = "${s.deepSleepPercent}%"
                        )
                    }

                    item {
                        SleepStagesBreakdownCard(sleep = state.body.sleep)
                    }

                    item {
                        SleepAudioEventsCard(events = state.sleepAudioEvents)
                    }

                    item {
                        DayOsCard {
                            Text("睡眠趋势（近 7 天 · 小时）", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(14.dp))
                            GradientBarChart(
                                labels = state.body.sleep.weeklyLabels,
                                values = state.body.sleep.weeklyHours,
                                maxValue = 9f
                            )
                        }
                    }

                    item {
                        DayOsCard {
                            Text("睡眠影响分析", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Spacer(modifier = Modifier.height(10.dp))
                            SleepImpactRow("对减脂与代谢影响", state.body.sleep.impactSummary, MintDeep)
                            Spacer(modifier = Modifier.height(8.dp))
                            SleepImpactRow("体能恢复状态", state.body.sleep.recoveryStatus, SkyDeep)
                            Spacer(modifier = Modifier.height(8.dp))
                            SleepImpactRow("建议入睡时间窗口", state.body.sleep.recommendedBedTime, TextPrimary)
                        }
                    }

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
                                DayOsRobotAvatar(size = 44.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("AI 睡眠建议", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(state.body.sleep.aiAdvice, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }

    // Edit circumference dialog
    editingMeasurement?.let { m ->
        AlertDialog(
            onDismissRequest = { editingMeasurement = null },
            containerColor = CardWhite,
            title = { Text("更新${m.label}记录") },
            text = {
                OutlinedTextField(
                    value = editInput,
                    onValueChange = { editInput = it },
                    label = { Text("${m.label} (cm)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    editInput.toFloatOrNull()?.let { viewModel.updateMeasurement(m.key, it) }
                    editingMeasurement = null
                }) {
                    Text("保存", color = MintDeep)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingMeasurement = null }) {
                    Text("取消", color = TextSecondary)
                }
            }
        )
    }

    // Update Weight Dialog
    if (showWeightDialog) {
        var weightText by remember { mutableStateOf(state.profile.currentWeightKg.toString()) }
        AlertDialog(
            onDismissRequest = { showWeightDialog = false },
            containerColor = CardWhite,
            title = { Text("记录今日体重") },
            text = {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it },
                    label = { Text("体重 (kg)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    weightText.toFloatOrNull()?.let { viewModel.updateProfile(currentWeightKg = it) }
                    showWeightDialog = false
                }) {
                    Text("保存", color = MintDeep)
                }
            },
            dismissButton = {
                TextButton(onClick = { showWeightDialog = false }) {
                    Text("取消", color = TextSecondary)
                }
            }
        )
    }

    // Add Diet / Exercise Log Dialog (with optional local photo attachment + AI Vision estimation)
    if (showAddLogDialog) {
        var typeIdx by remember { mutableIntStateOf(0) }
        var title by remember { mutableStateOf("") }
        var kcal by remember { mutableStateOf("350") }
        var note by remember { mutableStateOf("") }
        var isRecognizingMeal by remember { mutableStateOf(false) }
        var visionError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = {
                showAddLogDialog = false
                draftLogPhotoPath = ""
            },
            containerColor = CardWhite,
            title = { Text("新增饮食或运动记录") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DayOsSegmentedTabs(
                        tabs = listOf("饮食摄入", "运动消耗"),
                        selectedIndex = typeIdx,
                        onSelect = { typeIdx = it }
                    )
                    if (draftLogPhotoPath.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MintSoft.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MintPrimary.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MealPhotoThumbnail(photoPath = draftLogPhotoPath)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("已附带本地实拍照片", style = MaterialTheme.typography.labelLarge, color = MintDeep)
                                        Text("可使用已配置的视觉模型一键识图估热量", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                }
                                DayOsSecondaryButton(
                                    text = if (isRecognizingMeal) "AI 正在识图估算中..." else "AI 识图估热量",
                                    icon = Icons.Default.AutoAwesome,
                                    onClick = {
                                        if (!isRecognizingMeal) {
                                            scope.launch {
                                                isRecognizingMeal = true
                                                visionError = null
                                                when (val res = viewModel.recognizeMealPhotoWithVision(draftLogPhotoPath)) {
                                                    is AppResult.Success -> {
                                                        typeIdx = 0
                                                        title = res.data.dishName
                                                        kcal = res.data.estimatedKcal.toString()
                                                        note = res.data.nutritionNote
                                                    }
                                                    is AppResult.Failure -> {
                                                        visionError = res.error.userMessage
                                                    }
                                                }
                                                isRecognizingMeal = false
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("body_ai_vision_meal_button")
                                )
                                if (isRecognizingMeal) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MintPrimary
                                        )
                                        Text("正在调用视觉模型分析菜品与热量...", style = MaterialTheme.typography.labelSmall, color = MintDeep)
                                    }
                                }
                                visionError?.let { err ->
                                    Text(err, style = MaterialTheme.typography.labelSmall, color = StatusDanger)
                                }
                            }
                        }
                    } else if (typeIdx == 0) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DayOsSecondaryButton(
                                text = "拍照上传",
                                icon = Icons.Default.CameraAlt,
                                onClick = { cameraPreviewLauncher.launch(null) },
                                modifier = Modifier.weight(1f)
                            )
                            DayOsSecondaryButton(
                                text = "相册选图",
                                icon = Icons.Default.PhotoLibrary,
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(if (typeIdx == 0) "餐食名称（如：鸡胸肉糙米饭）" else "运动项目（如：游泳 30 分钟）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = kcal,
                        onValueChange = { kcal = it },
                        label = { Text("热量 (kcal)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("备注（可选）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val t = title.ifBlank { if (typeIdx == 0) "拍照轻食餐" else "快速燃脂训练" }
                    viewModel.addDietOrExerciseLog(
                        title = t,
                        type = if (typeIdx == 0) "饮食" else "运动",
                        kcal = kcal.trim().toIntOrNull() ?: 300,
                        note = note.trim(),
                        photoPath = draftLogPhotoPath
                    )
                    draftLogPhotoPath = ""
                    showAddLogDialog = false
                }) {
                    Text("确认记录", color = MintDeep)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    draftLogPhotoPath = ""
                    showAddLogDialog = false
                }) {
                    Text("取消", color = TextSecondary)
                }
            }
        )
    }

    if (showRecipeExplorer) {
        XiachufangRecipeExplorerDialog(
            savedRecipes = state.savedRecipes,
            viewModel = viewModel,
            initialKeyword = recipeInitialKeyword,
            onLogRecipeToDiet = { recipe ->
                viewModel.addDietOrExerciseLog(
                    title = recipe.name,
                    type = "饮食",
                    kcal = recipe.estimatedKcal,
                    note = "下厨房菜谱 · ${recipe.authorName.ifBlank { "家庭厨房" }} · ${recipe.ingredients.size} 味食材"
                )
                showRecipeExplorer = false
            },
            onDismiss = { showRecipeExplorer = false }
        )
    }

    zoomedMealPhoto?.let { (photoPath, caption) ->
        Dialog(
            onDismissRequest = { zoomedMealPhoto = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { zoomedMealPhoto = null },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AsyncImage(
                        model = File(photoPath),
                        contentDescription = caption,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(420.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Text(
                        text = caption,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White
                    )
                }
                IconButton(
                    onClick = { zoomedMealPhoto = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 36.dp, end = 16.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "关闭大图预览",
                        tint = Color.White
                    )
                }
            }
        }
    }

    if (showCalorieLookupDialog) {
        CalorieLookupDialog(
            onDismiss = { showCalorieLookupDialog = false },
            onAddItem = { item, factor ->
                val totalKcal = (item.kcalPerUnit * factor).roundToInt().coerceAtLeast(1)
                val factorLabel = if (factor == 1.0f) item.unitLabel else "${factor}×${item.unitLabel}"
                viewModel.addDietOrExerciseLog(
                    title = item.name,
                    type = if (item.isExercise) "运动" else "饮食",
                    kcal = totalKcal,
                    note = "$factorLabel · ${item.macroNote}"
                )
                showCalorieLookupDialog = false
            }
        )
    }

    if (showManualSleepDialog) {
        ManualSleepLogDialog(
            defaultBedTime = state.body.sleep.bedTime,
            defaultWakeTime = state.body.sleep.wakeTime,
            onDismiss = { showManualSleepDialog = false },
            onSave = { bed, wake, note ->
                viewModel.logManualSleep(bed, wake, note)
                showManualSleepDialog = false
            }
        )
    }

    if (showCompareDialog) {
        AlertDialog(
            onDismissRequest = { showCompareDialog = false },
            containerColor = CardWhite,
            title = { Text("本地体型对比预览") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "对比照片全部存储在设备本地隐私相册沙盒中，可调用您配置的视觉模型生成体态变化报告。",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    Surface(shape = RoundedCornerShape(14.dp), color = MintSoft) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("第 1 周 (78.2 kg · 腰围 87.5 cm) → 第 3 周 (74.6 kg · 腰围 84.0 cm)", style = MaterialTheme.typography.labelMedium, color = MintDeep)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("视觉对比摘要：腰腹线条明显收紧，肩背姿态更挺拔。", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCompareDialog = false }) {
                    Text("关闭", color = MintDeep)
                }
            }
        )
    }
}

@Composable
private fun SleepImpactRow(label: String, value: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily), color = color)
    }
}
