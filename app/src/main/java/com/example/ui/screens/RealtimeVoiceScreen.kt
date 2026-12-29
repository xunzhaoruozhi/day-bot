package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.media.projection.MediaProjectionManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.ScreenShare
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.StopScreenShare
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.device.ScreenCaptureCoordinator
import com.example.data.BackgroundAgentJob
import com.example.data.DayOsUiState
import com.example.ui.components.DayOsCard
import com.example.ui.components.DayOsStatusBadge
import com.example.ui.theme.CanvasWhite
import com.example.ui.theme.CardWhite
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
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors

@Composable
fun RealtimeVoiceScreen(
    state: DayOsUiState,
    viewModel: DayOsViewModel,
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val context = LocalContext.current
    val voice = state.realtimeVoice
    val screenShare by ScreenCaptureCoordinator.state.collectAsState()
    var quickUtterance by remember { mutableStateOf("") }

    val micPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.startRealtimeVoice()
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.setRealtimeCameraActive(true)
    }

    val screenProjectionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK && res.data != null) {
            viewModel.startScreenShare(res.resultCode, res.data!!)
        }
    }

    val orbScale by animateFloatAsState(
        targetValue = if (!voice.isSessionActive) 1f else 1f + (voice.micLevelRms * 0.28f),
        label = "voice_orb_scale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CanvasWhite)
    ) {
        Surface(color = CardWhite, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("realtime_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = TextPrimary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("MOSS-Live 实时语音", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextPrimary)
                        Spacer(Modifier.width(8.dp))
                        DayOsStatusBadge(
                            text = voice.connectionState,
                            textColor = if (voice.isSessionActive) MintDeep else SkyDeep,
                            backgroundColor = if (voice.isSessionActive) MintSoft else SkySoft
                        )
                    }
                    Text(
                        text = "全双工语音 · 自然打断 · Lookout 前后台并行调度",
                        fontSize = 11.sp,
                        color = TextMuted
                    )
                }
                IconButton(onClick = onOpenAiSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "配置实时模型", tint = TextSecondary)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                DayOsCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(112.dp)
                                .scale(orbScale)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = when {
                                            voice.isStandbyMode -> listOf(Color(0xFF94A3B8), Color(0xFFCBD5E1))
                                            voice.isAiSpeaking -> listOf(SkyAccent, MintPrimary)
                                            voice.isSessionActive -> listOf(MintPrimary, Color(0xFF34D399))
                                            else -> listOf(MintDeep, SkyAccent)
                                        }
                                    )
                                )
                                .clickable {
                                    if (voice.isSessionActive) viewModel.stopRealtimeVoice()
                                    else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                                .testTag("realtime_orb_toggle"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when {
                                    voice.isStandbyMode -> Icons.Default.NightsStay
                                    voice.isSessionActive -> Icons.Default.GraphicEq
                                    else -> Icons.Default.Call
                                },
                                contentDescription = "语音通话状态",
                                tint = Color.White,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = when {
                                voice.isStandbyMode -> "待机静默守候中"
                                voice.isAiSpeaking -> "MOSS-Live 正在播报（说话可自然打断）"
                                voice.isUserSpeaking -> "正在倾听你的语音..."
                                voice.isSessionActive -> "全双工在线 · 请直接开口"
                                else -> "点击光球开启全双工语音对话"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(text = voice.statusBanner, fontSize = 12.sp, color = TextSecondary)

                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            IconButton(
                                onClick = { viewModel.toggleRealtimeMute() },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (voice.isMuted) StatusDangerBg else Color(0xFFF1F5F9))
                            ) {
                                Icon(
                                    if (voice.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                                    contentDescription = "静音切换",
                                    tint = if (voice.isMuted) StatusDanger else TextPrimary
                                )
                            }
                            IconButton(
                                onClick = { viewModel.toggleRealtimeStandby() },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (voice.isStandbyMode) SkySoft else Color(0xFFF1F5F9))
                            ) {
                                Icon(
                                    Icons.Default.NightsStay,
                                    contentDescription = "待机模式",
                                    tint = if (voice.isStandbyMode) SkyDeep else TextPrimary
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (voice.cameraPerceptionActive) viewModel.setRealtimeCameraActive(false)
                                    else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (voice.cameraPerceptionActive) MintSoft else Color(0xFFF1F5F9))
                            ) {
                                Icon(
                                    Icons.Default.CameraAlt,
                                    contentDescription = "摄像头视觉感知",
                                    tint = if (voice.cameraPerceptionActive) MintDeep else TextPrimary
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (screenShare.isActive) viewModel.stopScreenShare()
                                    else {
                                        val pm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                        screenProjectionLauncher.launch(pm.createScreenCaptureIntent())
                                    }
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (screenShare.isActive) MintSoft else Color(0xFFF1F5F9))
                            ) {
                                Icon(
                                    if (screenShare.isActive) Icons.Default.StopScreenShare else Icons.Default.ScreenShare,
                                    contentDescription = "屏幕共享",
                                    tint = if (screenShare.isActive) MintDeep else TextPrimary
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (voice.isSessionActive) viewModel.stopRealtimeVoice()
                                    else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (voice.isSessionActive) StatusDanger else MintPrimary)
                            ) {
                                Icon(
                                    if (voice.isSessionActive) Icons.Default.CallEnd else Icons.Default.Call,
                                    contentDescription = if (voice.isSessionActive) "结束通话" else "开始通话",
                                    tint = Color.White
                                )
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("允许自然打断 (AEC 硬件回声消除)", fontSize = 12.sp, color = TextSecondary)
                            Switch(checked = voice.bargeInEnabled, onCheckedChange = { viewModel.toggleRealtimeBargeIn() })
                        }
                        if (voice.isAiSpeaking) {
                            OutlinedButton(
                                onClick = { viewModel.interruptRealtimeSpeech() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.VolumeOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("立即打断当前播报")
                            }
                        }
                    }
                }
            }

            if (voice.cameraPerceptionActive) {
                item {
                    DayOsCard {
                        Text("摄像头实时视觉感知 (CameraX)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                        Spacer(Modifier.height(8.dp))
                        CameraXPerceptionPreview(onFrameCaptured = { jpeg -> viewModel.pushRealtimeCameraFrame(jpeg) })
                    }
                }
            }

            item {
                DayOsCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Lookout 后台并行任务调度", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary)
                            Text("后台执行工具与设备指令时，前台语音聊天零中断", fontSize = 11.sp, color = TextMuted)
                        }
                        OutlinedButton(onClick = { viewModel.toggleLookoutPause() }) {
                            Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("暂停/恢复", fontSize = 11.sp)
                        }
                    }

                    if (state.backgroundJobs.isEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "尚无后台任务。尝试对语音助手说「打开拼多多找100元以内的蓝牙耳机」或「查一下手机电量和存储空间」。",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    } else {
                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.backgroundJobs.take(5).forEach { job ->
                                BackgroundJobRow(job = job, onTakeover = { viewModel.takeoverLookoutJob(job.id) })
                            }
                        }
                    }

                    state.pendingSensitiveAction?.let { sens ->
                        Spacer(Modifier.height(10.dp))
                        Surface(color = StatusWarnBg, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("后台任务请求确认：${sens.title}", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = StatusWarn)
                                Text(sens.detail, fontSize = 11.sp, color = TextSecondary)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { viewModel.approveSensitiveAction() },
                                        colors = ButtonDefaults.buttonColors(containerColor = MintPrimary),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("确认放行", fontSize = 12.sp) }
                                    OutlinedButton(
                                        onClick = { viewModel.rejectSensitiveAction() },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("拒绝/接管", fontSize = 12.sp) }
                                }
                            }
                        }
                    }
                }
            }

            if (voice.transcripts.isNotEmpty()) {
                item {
                    Text("实时对话与主动播报记录", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                }
                items(voice.transcripts.reversed(), key = { it.id }) { item ->
                    Surface(color = CardWhite, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = item.speaker,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = when (item.speaker) {
                                        "我" -> MintDeep
                                        "后台 Agent" -> StatusWarn
                                        else -> SkyDeep
                                    }
                                )
                                Text(item.timeLabel, fontSize = 11.sp, color = TextMuted)
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(item.text, fontSize = 13.sp, color = TextPrimary)
                        }
                    }
                }
            }
        }

        Surface(color = CardWhite, shadowElevation = 6.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = quickUtterance,
                    onValueChange = { quickUtterance = it },
                    placeholder = { Text("输入指令测试前后台并行与主动播报...", fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (quickUtterance.isNotBlank()) {
                            viewModel.sendRealtimeUtterance(quickUtterance)
                            quickUtterance = ""
                        }
                    },
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MintPrimary)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "发送语音指令", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun BackgroundJobRow(
    job: BackgroundAgentJob,
    onTakeover: () -> Unit
) {
    Surface(color = Color(0xFFF8FAFC), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(job.title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = TextPrimary, modifier = Modifier.weight(1f))
                DayOsStatusBadge(
                    text = job.status,
                    textColor = if (job.status == "COMPLETED") MintDeep else SkyDeep,
                    backgroundColor = if (job.status == "COMPLETED") MintSoft else SkySoft
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(job.latestStep, fontSize = 12.sp, color = TextSecondary)
            if (job.resultSummary.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(job.resultSummary.take(160), fontSize = 12.sp, color = TextPrimary)
            }
            if (job.status == "RUNNING" || job.status == "WAITING_CONFIRMATION") {
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = onTakeover) {
                    Icon(Icons.Default.PanTool, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("人工接管", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun CameraXPerceptionPreview(onFrameCaptured: (ByteArray) -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdown() }
    }

    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    runCatching {
                        val cameraProvider = cameraProviderFuture.get()
                        val preview = Preview.Builder().build().also { it.surfaceProvider = surfaceProvider }
                        val analysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()
                        analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                            runCatching {
                                val yBuf = imageProxy.planes[0].buffer
                                val uBuf = imageProxy.planes[1].buffer
                                val vBuf = imageProxy.planes[2].buffer
                                val ySize = yBuf.remaining()
                                val uSize = uBuf.remaining()
                                val vSize = vBuf.remaining()
                                val nv21 = ByteArray(ySize + uSize + vSize)
                                yBuf.get(nv21, 0, ySize)
                                vBuf.get(nv21, ySize, vSize)
                                uBuf.get(nv21, ySize + vSize, uSize)
                                val yuv = YuvImage(nv21, ImageFormat.NV21, imageProxy.width, imageProxy.height, null)
                                val out = ByteArrayOutputStream()
                                yuv.compressToJpeg(Rect(0, 0, imageProxy.width, imageProxy.height), 60, out)
                                onFrameCaptured(out.toByteArray())
                            }
                            imageProxy.close()
                        }
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                    }
                }, ContextCompat.getMainExecutor(ctx))
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(14.dp))
    )
}
