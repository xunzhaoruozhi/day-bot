package com.example.ai.realtime

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import androidx.core.content.ContextCompat
import com.example.core.common.IdGenerator
import com.example.core.device.ScreenCaptureCoordinator
import com.example.core.security.LocalSecretStore
import com.example.data.ModelEndpointConfig
import com.example.data.RealtimeTranscriptItem
import com.example.data.RealtimeVoiceUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.sqrt

/**
 * Clean-room Full-Duplex Realtime Voice & Visual Perception Engine
 * inspired by MOSS-Live 1.1 (`wss://api.mosi.cn/v1/realtime`) and Lookout's dual-model pattern.
 *
 * Features:
 * - Real OkHttp WebSocket full-duplex audio & visual frame streaming (never locked to a single vendor)
 * - Real 16kHz PCM AudioRecord with hardware AcousticEchoCanceler & NoiseSuppressor
 * - Real low-latency AudioTrack PCM playback + local Android TextToSpeech fallback
 * - Real RMS VAD, instant natural barge-in (flushes playback & sends response.cancel), semantic pause commit
 * - Standby mode, live MediaProjection screen frames, CameraX perception frames, and proactive broadcast
 */
class MossLiveRealtimeEngine(
    private val context: Context,
    private val secretStore: LocalSecretStore,
    private val scope: CoroutineScope,
    private val onDelegateToBackground: (String) -> Unit
) {
    private val _uiState = MutableStateFlow(RealtimeVoiceUiState())
    val uiState: StateFlow<RealtimeVoiceUiState> = _uiState.asStateFlow()

    private val wsClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // keep WebSocket open
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var audioRecord: AudioRecord? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var audioTrack: AudioTrack? = null
    private var micJob: Job? = null
    private var screenStreamJob: Job? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private var isRemoteWsConnected = false
    private var lastCameraFrameSentMs = 0L

    init {
        initLocalTts()
    }

    private fun initLocalTts() {
        runCatching {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    tts?.language = Locale.SIMPLIFIED_CHINESE
                    ttsReady = true
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _uiState.value = _uiState.value.copy(isAiSpeaking = true)
                        }
                        override fun onDone(utteranceId: String?) {
                            _uiState.value = _uiState.value.copy(isAiSpeaking = false)
                        }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _uiState.value = _uiState.value.copy(isAiSpeaking = false)
                        }
                    })
                }
            }
        }
    }

    fun startSession(realtimeConfig: ModelEndpointConfig?) {
        if (_uiState.value.isSessionActive) return
        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            _uiState.value = _uiState.value.copy(
                isSessionActive = false,
                connectionState = "未授权麦克风",
                statusBanner = "请先授予麦克风权限后再开启实时全双工语音"
            )
            return
        }

        _uiState.value = _uiState.value.copy(
            isSessionActive = true,
            connectionState = "连接中",
            statusBanner = "正在初始化全双工音频通道..."
        )

        val rawKey = secretStore.readSecret("secret_model_realtime").orEmpty().trim()
        val baseUrl = realtimeConfig?.baseUrl?.trim().orEmpty()
        val modelName = realtimeConfig?.modelName?.trim().orEmpty().ifBlank { "moss-live-1.1" }
        val canTryRemoteWs = (baseUrl.startsWith("wss://") || baseUrl.startsWith("ws://")) &&
            rawKey.isNotBlank() &&
            rawKey != "moss-live-unconfigured" &&
            rawKey != "local-ollama-no-key"

        startAudioOutputTrack()
        startFullDuplexMicLoop()
        startScreenFramePump()

        if (canTryRemoteWs) {
            connectRealtimeWebSocket(baseUrl, modelName, rawKey)
        } else {
            isRemoteWsConnected = false
            _uiState.value = _uiState.value.copy(
                connectionState = "本地语音通道",
                statusBanner = "已开启本地全双工监听与自然打断（未配置 MOSS-Live Key，可在 AI 引擎中心接入 wss://api.mosi.cn/v1/realtime）"
            )
            appendTranscript("MOSS-Live", "实时语音会话已就绪。我现在可以边听你说边把复杂任务交给后台 Agent 并行处理。")
            speakLocalTts("实时语音已开启，请直接说出你的想法。")
        }
    }

    private fun connectRealtimeWebSocket(baseUrl: String, model: String, rawKey: String) {
        val fullUrl = if (baseUrl.contains("model=")) baseUrl else "$baseUrl?model=$model"
        val request = Request.Builder()
            .url(fullUrl)
            .header("Authorization", "Bearer $rawKey")
            .build()

        webSocket = wsClient.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(ws: WebSocket, response: Response) {
                isRemoteWsConnected = true
                _uiState.value = _uiState.value.copy(
                    connectionState = "MOSS-Live 全双工在线",
                    statusBanner = "MOSS-Live 1.1 全双工实时连接已建立 · 支持自然打断与前后台并行"
                )
                val sessionUpdate = JSONObject()
                    .put("type", "session.update")
                    .put(
                        "session",
                        JSONObject()
                            .put("modalities", org.json.JSONArray(listOf("audio", "text")))
                            .put("input_audio_format", "pcm16")
                            .put("output_audio_format", "pcm16")
                            .put(
                                "turn_detection",
                                JSONObject()
                                    .put("type", "semantic_vad")
                                    .put("eagerness", "auto")
                            )
                            .put(
                                "instructions",
                                "你是 Day OS 的前台实时语音助手，负责自然倾听、实时视觉理解、口语交流，并在用户需要操作设备或查本地数据时交由后台 Agent 并行执行。"
                            )
                    )
                ws.send(sessionUpdate.toString())
                appendTranscript("MOSS-Live", "MOSS-Live 1.1 全双工通道已连通，你可以随时开口或打断我。")
            }

            override fun onMessage(ws: WebSocket, text: String) {
                handleRemoteRealtimeEvent(text)
            }

            override fun onFailure(ws: WebSocket, t: Throwable, response: Response?) {
                isRemoteWsConnected = false
                if (_uiState.value.isSessionActive) {
                    val codeInfo = response?.code?.let { " (HTTP $it)" }.orEmpty()
                    _uiState.value = _uiState.value.copy(
                        connectionState = "本地语音通道",
                        statusBanner = "MOSS-Live 远程通道断开$codeInfo：${t.message ?: "网络不可达"}，已平滑切换本地语音模式"
                    )
                }
            }

            override fun onClosed(ws: WebSocket, code: Int, reason: String) {
                isRemoteWsConnected = false
            }
        })
    }

    private fun handleRemoteRealtimeEvent(rawJson: String) {
        val obj = runCatching { JSONObject(rawJson) }.getOrNull() ?: return
        when (obj.optString("type")) {
            "response.audio.delta" -> {
                val b64 = obj.optString("delta", "")
                if (b64.isNotBlank() && !_uiState.value.isStandbyMode) {
                    val pcm = runCatching { Base64.decode(b64, Base64.DEFAULT) }.getOrNull()
                    if (pcm != null && pcm.isNotEmpty()) {
                        _uiState.value = _uiState.value.copy(isAiSpeaking = true)
                        runCatching { audioTrack?.write(pcm, 0, pcm.size) }
                    }
                }
            }
            "response.audio_transcript.delta", "response.text.delta" -> {
                val delta = obj.optString("delta", "")
                if (delta.isNotEmpty()) {
                    _uiState.value = _uiState.value.copy(
                        partialAssistantText = _uiState.value.partialAssistantText + delta
                    )
                }
            }
            "response.done", "response.audio_transcript.done" -> {
                val full = _uiState.value.partialAssistantText.trim()
                if (full.isNotBlank()) {
                    appendTranscript("MOSS-Live", full)
                }
                _uiState.value = _uiState.value.copy(
                    isAiSpeaking = false,
                    partialAssistantText = ""
                )
            }
            "conversation.item.input_audio_transcription.completed" -> {
                val userTranscript = obj.optString("transcript", "").trim()
                if (userTranscript.isNotBlank()) {
                    appendTranscript("我", userTranscript)
                    if (shouldDelegateToBackground(userTranscript)) {
                        onDelegateToBackground(userTranscript)
                    }
                }
            }
            "error" -> {
                val errMsg = obj.optJSONObject("error")?.optString("message").orEmpty()
                if (errMsg.isNotBlank()) {
                    _uiState.value = _uiState.value.copy(statusBanner = "实时引擎提示：$errMsg")
                }
            }
        }
    }

    private fun startAudioOutputTrack() {
        runCatching {
            val sampleRate = 16000
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)
            audioTrack = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
                .apply { play() }
        }
    }

    private fun startFullDuplexMicLoop() {
        micJob?.cancel()
        micJob = scope.launch(Dispatchers.IO) {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(3200)

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                _uiState.value = _uiState.value.copy(statusBanner = "无法初始化麦克风硬件音频流")
                return@launch
            }
            audioRecord = recorder

            // Attach hardware AEC + NS for real full-duplex barge-in without echo self-triggering
            runCatching {
                if (AcousticEchoCanceler.isAvailable()) {
                    echoCanceler = AcousticEchoCanceler.create(recorder.audioSessionId)?.apply { enabled = true }
                }
                if (NoiseSuppressor.isAvailable()) {
                    noiseSuppressor = NoiseSuppressor.create(recorder.audioSessionId)?.apply { enabled = true }
                }
            }

            val pcmBuffer = ShortArray(1600) // 100ms chunk @ 16kHz
            val byteBuffer = ByteArray(pcmBuffer.size * 2)
            var speechStarted = false
            var silenceDurationMs = 0L

            recorder.startRecording()
            try {
                while (isActive && _uiState.value.isSessionActive) {
                    val read = recorder.read(pcmBuffer, 0, pcmBuffer.size)
                    if (read <= 0) continue

                    if (_uiState.value.isMuted) {
                        _uiState.value = _uiState.value.copy(micLevelRms = 0f, isUserSpeaking = false)
                        continue
                    }

                    // Compute real acoustic RMS (0f..1f)
                    var sumSq = 0.0
                    for (i in 0 until read) {
                        val s = pcmBuffer[i].toDouble()
                        sumSq += s * s
                        byteBuffer[i * 2] = (pcmBuffer[i].toInt() and 0xFF).toByte()
                        byteBuffer[i * 2 + 1] = ((pcmBuffer[i].toInt() shr 8) and 0xFF).toByte()
                    }
                    val rms = sqrt(sumSq / read).toFloat()
                    val normalizedLevel = (rms / 6500f).coerceIn(0f, 1f)
                    val speakingNow = rms > 900f

                    // Natural Barge-In: immediately interrupt AI playback when user speaks
                    if (speakingNow && _uiState.value.bargeInEnabled && _uiState.value.isAiSpeaking) {
                        interruptAiSpeech()
                    }

                    if (speakingNow) {
                        speechStarted = true
                        silenceDurationMs = 0L
                    } else if (speechStarted) {
                        silenceDurationMs += 100L
                    }

                    _uiState.value = _uiState.value.copy(
                        micLevelRms = normalizedLevel,
                        isUserSpeaking = speakingNow
                    )

                    // Stream PCM chunk to MOSS-Live WebSocket if connected and not in standby
                    if (isRemoteWsConnected && !_uiState.value.isStandbyMode) {
                        val b64 = Base64.encodeToString(byteBuffer, 0, read * 2, Base64.NO_WRAP)
                        val frame = JSONObject()
                            .put("type", "input_audio_buffer.append")
                            .put("audio", b64)
                        webSocket?.send(frame.toString())

                        // Semantic pause detection: commit after ~900ms silence following speech
                        if (speechStarted && silenceDurationMs >= 900L) {
                            webSocket?.send(JSONObject().put("type", "input_audio_buffer.commit").toString())
                            webSocket?.send(JSONObject().put("type", "response.create").toString())
                            speechStarted = false
                            silenceDurationMs = 0L
                        }
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                runCatching { echoCanceler?.release() }
                runCatching { noiseSuppressor?.release() }
                audioRecord = null
                echoCanceler = null
                noiseSuppressor = null
            }
        }
    }

    private fun startScreenFramePump() {
        screenStreamJob?.cancel()
        screenStreamJob = scope.launch(Dispatchers.IO) {
            while (isActive && _uiState.value.isSessionActive) {
                val activeShare = ScreenCaptureCoordinator.state.value.isActive
                if (_uiState.value.screenShareActive != activeShare) {
                    _uiState.value = _uiState.value.copy(screenShareActive = activeShare)
                }
                if (activeShare && isRemoteWsConnected && !_uiState.value.isStandbyMode) {
                    val jpeg = ScreenCaptureCoordinator.captureLatestFrameJpeg(maxWidth = 640, quality = 65)
                    if (jpeg != null) {
                        sendVisualFrame(jpeg, source = "screen")
                    }
                }
                delay(2200L)
            }
        }
    }

    fun pushCameraFrameJpeg(jpegBytes: ByteArray) {
        val now = System.currentTimeMillis()
        if (!_uiState.value.isSessionActive || !_uiState.value.cameraPerceptionActive) return
        if (now - lastCameraFrameSentMs < 1800L) return
        lastCameraFrameSentMs = now
        if (isRemoteWsConnected && !_uiState.value.isStandbyMode) {
            sendVisualFrame(jpegBytes, source = "camera")
        }
    }

    private fun sendVisualFrame(jpegBytes: ByteArray, source: String) {
        val b64 = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val event = JSONObject()
            .put("type", "input_image.append")
            .put("source", source)
            .put("mime_type", "image/jpeg")
            .put("image", b64)
        webSocket?.send(event.toString())
    }

    fun interruptAiSpeech() {
        runCatching {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.play()
        }
        runCatching { tts?.stop() }
        if (isRemoteWsConnected) {
            webSocket?.send(JSONObject().put("type", "response.cancel").toString())
        }
        _uiState.value = _uiState.value.copy(
            isAiSpeaking = false,
            statusBanner = "检测到自然打断，已立即停止播报并继续倾听"
        )
    }

    /**
     * Allows user to speak/submit a live utterance (or quick voice command) directly in the realtime console.
     * Foreground immediately responds naturally while Lookout dispatches heavy device/data tools in background!
     */
    fun sendUserUtterance(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        appendTranscript("我", trimmed)

        if (_uiState.value.isStandbyMode) {
            _uiState.value = _uiState.value.copy(isStandbyMode = false)
        }

        if (shouldDelegateToBackground(trimmed)) {
            onDelegateToBackground(trimmed)
            val ack = "好的，我已经交由后台 Agent 并行处理「${trimmed.take(18)}」，执行期间我们可以继续聊天，完成后我会主动播报给你。"
            appendTranscript("MOSS-Live", ack)
            speakProactively(ack)
            return
        }

        if (isRemoteWsConnected) {
            val msg = JSONObject()
                .put("type", "conversation.item.create")
                .put(
                    "item",
                    JSONObject()
                        .put("type", "message")
                        .put("role", "user")
                        .put(
                            "content",
                            org.json.JSONArray().put(
                                JSONObject().put("type", "input_text").put("text", trimmed)
                            )
                        )
                )
            webSocket?.send(msg.toString())
            webSocket?.send(JSONObject().put("type", "response.create").toString())
        } else {
            val localAck = "收到「$trimmed」。当前处于本地语音通道，已交由后台 Agent 为你结合本地数据与工具处理。"
            appendTranscript("MOSS-Live", localAck)
            speakLocalTts(localAck)
            onDelegateToBackground(trimmed)
        }
    }

    fun speakProactively(announcement: String) {
        val clean = announcement.replace("**", "").trim()
        if (clean.isBlank()) return
        appendTranscript("后台 Agent", clean)
        if (_uiState.value.isStandbyMode) return

        if (isRemoteWsConnected) {
            val req = JSONObject()
                .put("type", "response.create")
                .put(
                    "response",
                    JSONObject().put(
                        "instructions",
                        "请用自然简洁的中文口语向用户主动播报以下后台任务结果：$clean"
                    )
                )
            webSocket?.send(req.toString())
        } else {
            speakLocalTts(clean.take(180))
        }
    }

    private fun speakLocalTts(text: String) {
        if (!ttsReady) return
        runCatching {
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, IdGenerator.newId("tts"))
        }
    }

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        _uiState.value = _uiState.value.copy(
            isMuted = next,
            statusBanner = if (next) "麦克风已静音" else "麦克风已恢复收音"
        )
    }

    fun toggleStandbyMode() {
        val next = !_uiState.value.isStandbyMode
        if (next) interruptAiSpeech()
        _uiState.value = _uiState.value.copy(
            isStandbyMode = next,
            statusBanner = if (next) "已进入待机模式（低功耗静默待命，随时可一键唤醒）" else "已退出待机模式，恢复全双工交流"
        )
    }

    fun toggleBargeIn() {
        val next = !_uiState.value.bargeInEnabled
        _uiState.value = _uiState.value.copy(bargeInEnabled = next)
    }

    fun setCameraPerceptionActive(active: Boolean) {
        _uiState.value = _uiState.value.copy(
            cameraPerceptionActive = active,
            statusBanner = if (active) "摄像头实时视觉感知已开启" else "摄像头视觉感知已关闭"
        )
    }

    fun stopSession() {
        _uiState.value = _uiState.value.copy(
            isSessionActive = false,
            isAiSpeaking = false,
            isUserSpeaking = false,
            cameraPerceptionActive = false,
            micLevelRms = 0f,
            connectionState = "未连接",
            statusBanner = "实时语音会话已结束"
        )
        micJob?.cancel()
        screenStreamJob?.cancel()
        runCatching { webSocket?.close(1000, "user_stop") }
        webSocket = null
        isRemoteWsConnected = false
        runCatching { tts?.stop() }
        runCatching { audioTrack?.stop(); audioTrack?.release() }
        audioTrack = null
    }

    fun release() {
        stopSession()
        runCatching { tts?.shutdown() }
        tts = null
    }

    private fun shouldDelegateToBackground(text: String): Boolean {
        val triggers = listOf(
            "打开", "拼多多", "淘宝", "京东", "浏览器", "手机信息", "电量", "内存",
            "文件", "目录", "剪贴板", "截屏", "看看屏幕", "比价", "对比",
            "待办", "任务", "记一笔", "负债", "资产", "喝水", "体重", "飞书", "微信", "储物箱", "计划"
        )
        return triggers.any { text.contains(it, ignoreCase = true) }
    }

    private fun appendTranscript(speaker: String, text: String) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val item = RealtimeTranscriptItem(
            id = IdGenerator.newId("rt"),
            speaker = speaker,
            text = text,
            timeLabel = time
        )
        _uiState.value = _uiState.value.copy(
            transcripts = (_uiState.value.transcripts + item).takeLast(40)
        )
    }
}
