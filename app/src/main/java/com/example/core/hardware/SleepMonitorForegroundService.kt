package com.example.core.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.common.IdGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class LiveSleepAudioEvent(
    val id: String,
    val eventType: String, // SNORE | SLEEP_TALK | NOISE
    val timestampMs: Long,
    val durationSec: Int,
    val peakDb: Int,
    val clipPath: String = ""
)

data class SleepSessionSummary(
    val startedAtMs: Long,
    val endedAtMs: Long,
    val durationMinutes: Int,
    val deepMinutes: Int,
    val lightMinutes: Int,
    val remMinutes: Int,
    val awakeMinutes: Int,
    val deepSleepPercent: Int,
    val snoreCount: Int,
    val sleepTalkCount: Int,
    val score: Int,
    val rating: String,
    val events: List<LiveSleepAudioEvent>,
    val advice: String
)

data class LiveSleepMonitorState(
    val isMonitoring: Boolean = false,
    val startedAtMs: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val currentDb: Int = 28,
    val recentDbLevels: List<Int> = List(20) { 28 },
    val statusText: String = "未开启睡眠监测",
    val snoreCount: Int = 0,
    val sleepTalkCount: Int = 0,
    val noiseCount: Int = 0,
    val quietSeconds: Long = 0L,
    val activeSoundSeconds: Long = 0L,
    val events: List<LiveSleepAudioEvent> = emptyList()
)

/**
 * Process-scoped coordinator holding live sleep acoustic telemetry from SleepMonitorForegroundService.
 */
object SleepMonitorCoordinator {
    private val _state = MutableStateFlow(LiveSleepMonitorState())
    val state: StateFlow<LiveSleepMonitorState> = _state.asStateFlow()

    fun update(transform: (LiveSleepMonitorState) -> LiveSleepMonitorState) {
        _state.update(transform)
    }

    fun snapshotAndReset(): SleepSessionSummary {
        val cur = _state.value
        val endMs = System.currentTimeMillis()
        val startMs = if (cur.startedAtMs > 0L) cur.startedAtMs else endMs - (cur.elapsedSeconds * 1000L)
        val summary = SleepAcousticAnalyzer.computeSessionSummary(
            startedAtMs = startMs,
            endedAtMs = endMs,
            elapsedSeconds = cur.elapsedSeconds,
            quietSeconds = cur.quietSeconds,
            activeSoundSeconds = cur.activeSoundSeconds,
            snoreCount = cur.snoreCount,
            sleepTalkCount = cur.sleepTalkCount,
            events = cur.events
        )
        _state.value = LiveSleepMonitorState()
        return summary
    }
}

/**
 * Pure acoustic DSP classifier & Snail-Sleep-style sleep stage/score calculator.
 * Easily unit-testable on JVM without hardware dependencies.
 */
object SleepAcousticAnalyzer {

    /**
     * Computes RMS decibel (normalized to approximate SPL 25..95 dB) and Zero-Crossing Rate (0f..1f).
     */
    fun analyzePcmFrame(samples: ShortArray, count: Int): Pair<Int, Float> {
        if (count <= 1) return 26 to 0f
        var sumSq = 0.0
        var zeroCrossings = 0
        var prev = samples[0].toInt()
        for (i in 0 until count) {
            val v = samples[i].toInt()
            sumSq += v.toDouble() * v.toDouble()
            if (i > 0 && ((prev >= 0 && v < 0) || (prev < 0 && v >= 0))) {
                zeroCrossings++
            }
            prev = v
        }
        val rms = sqrt(sumSq / count.toDouble()).coerceAtLeast(1.0)
        val dbfs = 20.0 * log10(rms / 32768.0) // roughly -90..0
        // Map dBFS (-70..0) to readable room SPL scale (~25..95 dB)
        val spl = (dbfs + 95.0).roundToInt().coerceIn(24, 98)
        val zcr = zeroCrossings.toFloat() / (count - 1).toFloat()
        return spl to zcr
    }

    /**
     * Classifies an elevated sound frame:
     * - Low ZCR (< 0.09) + moderate-to-high SPL (>= 48 dB) -> SNORE (low-frequency periodic rumble)
     * - Mid/high ZCR (0.09..0.32) + speech-level SPL (>= 50 dB) -> SLEEP_TALK (vocal formants)
     * - Other loud transients (>= 54 dB) -> NOISE (turning over / ambient sound)
     */
    fun classifyAcousticEvent(splDb: Int, zcr: Float): String? = when {
        splDb >= 48 && zcr < 0.09f -> "SNORE"
        splDb >= 50 && zcr in 0.09f..0.32f -> "SLEEP_TALK"
        splDb >= 56 -> "NOISE"
        else -> null
    }

    fun computeSessionSummary(
        startedAtMs: Long,
        endedAtMs: Long,
        elapsedSeconds: Long,
        quietSeconds: Long,
        activeSoundSeconds: Long,
        snoreCount: Int,
        sleepTalkCount: Int,
        events: List<LiveSleepAudioEvent>
    ): SleepSessionSummary {
        val totalMinutes = (elapsedSeconds / 60L).toInt().coerceAtLeast(1)
        val totalTracked = (quietSeconds + activeSoundSeconds).coerceAtLeast(1L)
        val quietRatio = (quietSeconds.toFloat() / totalTracked.toFloat()).coerceIn(0.25f, 0.98f)

        // Awake proportion rises with sound disturbances & short wake interruptions
        val awakeRatio = ((1f - quietRatio) * 0.45f + (sleepTalkCount * 0.015f)).coerceIn(0.04f, 0.30f)
        // Deep sleep benefits from sustained quietness and is penalized by frequent heavy snoring
        val snorePenaltyRatio = (snoreCount * 0.008f).coerceAtMost(0.14f)
        val deepRatio = (0.14f + quietRatio * 0.22f - snorePenaltyRatio).coerceIn(0.10f, 0.36f)
        val remRatio = (0.18f + (1f - awakeRatio) * 0.05f).coerceIn(0.14f, 0.26f)
        val lightRatio = (1f - awakeRatio - deepRatio - remRatio).coerceAtLeast(0.20f)

        val deepMin = (totalMinutes * deepRatio).roundToInt()
        val remMin = (totalMinutes * remRatio).roundToInt()
        val awakeMin = (totalMinutes * awakeRatio).roundToInt()
        val lightMin = (totalMinutes - deepMin - remMin - awakeMin).coerceAtLeast(0)
        val deepPct = ((deepMin * 100f) / totalMinutes.coerceAtLeast(1)).roundToInt().coerceIn(8, 45)

        // Comprehensive Snail-Sleep-style score (0..100)
        // 1) Duration sub-score (optimal 7h-8.5h -> up to 48 pts; short test recordings scale fairly)
        val durationScore = when {
            totalMinutes >= 420 -> 48
            totalMinutes >= 360 -> 42
            totalMinutes >= 300 -> 34
            totalMinutes >= 60 -> (20 + (totalMinutes / 20)).coerceAtMost(33)
            else -> 28 // short monitoring trial still reflects acoustic quality meaningfully
        }
        // 2) Deep sleep & quietness continuity sub-score (up to 37 pts)
        val qualityScore = (quietRatio * 22f + (deepPct / 30f).coerceAtMost(1f) * 15f).roundToInt()
        // 3) Respiratory/snore & disturbance stability sub-score (up to 15 pts)
        val disturbancePenalty = (snoreCount * 1.5f + sleepTalkCount * 1.2f).roundToInt().coerceAtMost(14)
        val stabilityScore = (15 - disturbancePenalty).coerceAtLeast(1)

        val finalScore = (durationScore + qualityScore + stabilityScore).coerceIn(45, 98)
        val rating = when {
            finalScore >= 88 -> "极佳"
            finalScore >= 78 -> "良好"
            finalScore >= 65 -> "一般"
            else -> "偏弱"
        }

        val advice = buildString {
            append("本次睡眠监测累计 ${totalMinutes} 分钟，深睡占比 ${deepPct}%。")
            if (snoreCount > 3) {
                append("检测到 $snoreCount 次疑似打鼾，建议尝试侧卧睡姿并保持室内湿度。")
            } else if (sleepTalkCount > 0) {
                append("捕捉到 $sleepTalkCount 次梦话片段，睡前可减少高强度思虑与蓝光刺激。")
            } else {
                append("夜间环境安静、呼吸平稳，体能恢复效率理想。")
            }
        }

        return SleepSessionSummary(
            startedAtMs = startedAtMs,
            endedAtMs = endedAtMs,
            durationMinutes = totalMinutes,
            deepMinutes = deepMin,
            lightMinutes = lightMin,
            remMinutes = remMin,
            awakeMinutes = awakeMin,
            deepSleepPercent = deepPct,
            snoreCount = snoreCount,
            sleepTalkCount = sleepTalkCount,
            score = finalScore,
            rating = rating,
            events = events,
            advice = advice
        )
    }
}

/**
 * Real Foreground Service (`foregroundServiceType="microphone"`) for background overnight sleep monitoring.
 * Continuously analyzes microphone audio locally on-device for snoring, sleep talk, and quietness epochs.
 */
class SleepMonitorForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var monitorJob: Job? = null
    private var audioRecord: AudioRecord? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopMonitoringInternal()
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                startForegroundWithNotification()
                startAcousticLoop()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        stopMonitoringInternal()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundWithNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Day OS 夜间睡眠监测",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "后台持续监听夜间打鼾与梦话，全程本地离线处理"
            }
            manager?.createNotificationChannel(channel)
        }
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Day OS 睡眠监测运行中")
            .setContentText("正在本地静默分析呼吸、打鼾与梦话，可锁屏安心入睡")
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    @SuppressLint("MissingPermission")
    private fun startAcousticLoop() {
        if (monitorJob?.isActive == true) return
        val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val startMs = System.currentTimeMillis()
        SleepMonitorCoordinator.update {
            LiveSleepMonitorState(
                isMonitoring = true,
                startedAtMs = startMs,
                statusText = if (hasMic) "后台麦克风持续监听中 · 本地离线分析" else "计时模式（未授予麦克风权限）"
            )
        }

        monitorJob = serviceScope.launch {
            val sampleRate = 16_000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(sampleRate)

            var recorder: AudioRecord? = null
            if (hasMic) {
                recorder = runCatching {
                    AudioRecord(
                        MediaRecorder.AudioSource.MIC,
                        sampleRate,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        minBuf * 2
                    ).takeIf { it.state == AudioRecord.STATE_INITIALIZED }
                }.getOrNull()
                audioRecord = recorder
                runCatching { recorder?.startRecording() }
            }

            val frameBuffer = ShortArray(sampleRate / 2) // 0.5 second frame
            var lastEventMs = 0L
            var tickCounter = 0

            while (isActive) {
                val now = System.currentTimeMillis()
                val elapsedSec = ((now - startMs) / 1000L).coerceAtLeast(0L)

                if (recorder != null && recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    val readCount = recorder.read(frameBuffer, 0, frameBuffer.size)
                    if (readCount > 0) {
                        val (splDb, zcr) = SleepAcousticAnalyzer.analyzePcmFrame(frameBuffer, readCount)
                        val eventType = SleepAcousticAnalyzer.classifyAcousticEvent(splDb, zcr)
                        tickCounter++
                        val isSecondTick = tickCounter % 2 == 0

                        var newEvent: LiveSleepAudioEvent? = null
                        if (eventType != null && now - lastEventMs >= 4_000L) {
                            lastEventMs = now
                            val clipPath = saveShortWavClip(frameBuffer, readCount, sampleRate, eventType, now)
                            newEvent = LiveSleepAudioEvent(
                                id = IdGenerator.newId("slpevt"),
                                eventType = eventType,
                                timestampMs = now,
                                durationSec = 2,
                                peakDb = splDb,
                                clipPath = clipPath
                            )
                        }

                        SleepMonitorCoordinator.update { cur ->
                            val updatedLevels = (cur.recentDbLevels.drop(1) + splDb)
                            val nextSnore = cur.snoreCount + if (newEvent?.eventType == "SNORE") 1 else 0
                            val nextTalk = cur.sleepTalkCount + if (newEvent?.eventType == "SLEEP_TALK") 1 else 0
                            val nextNoise = cur.noiseCount + if (newEvent?.eventType == "NOISE") 1 else 0
                            val nextEvents = if (newEvent != null) (listOf(newEvent) + cur.events).take(40) else cur.events
                            val quietInc = if (isSecondTick && eventType == null) 1L else 0L
                            val activeInc = if (isSecondTick && eventType != null) 1L else 0L
                            cur.copy(
                                elapsedSeconds = elapsedSec,
                                currentDb = splDb,
                                recentDbLevels = updatedLevels,
                                snoreCount = nextSnore,
                                sleepTalkCount = nextTalk,
                                noiseCount = nextNoise,
                                quietSeconds = cur.quietSeconds + quietInc,
                                activeSoundSeconds = cur.activeSoundSeconds + activeInc,
                                events = nextEvents
                            )
                        }
                    } else {
                        delay(500L)
                    }
                } else {
                    delay(1000L)
                    SleepMonitorCoordinator.update { cur ->
                        cur.copy(
                            elapsedSeconds = elapsedSec,
                            quietSeconds = cur.quietSeconds + 1L
                        )
                    }
                }
            }
        }
    }

    private fun saveShortWavClip(
        pcm: ShortArray,
        count: Int,
        sampleRate: Int,
        eventType: String,
        timestampMs: Long
    ): String {
        return runCatching {
            val dir = File(filesDir, "sleep_clips").apply { mkdirs() }
            // Keep at most 15 recent clips to preserve device storage
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(15)?.forEach { it.delete() }
            val outFile = File(dir, "${eventType.lowercase()}_$timestampMs.wav")
            val dataBytes = count * 2
            FileOutputStream(outFile).use { fos ->
                writeWavHeader(fos, dataBytes, sampleRate)
                val byteBuf = ByteArray(dataBytes)
                for (i in 0 until count) {
                    val v = pcm[i].toInt()
                    byteBuf[i * 2] = (v and 0xFF).toByte()
                    byteBuf[i * 2 + 1] = ((v shr 8) and 0xFF).toByte()
                }
                fos.write(byteBuf)
            }
            outFile.absolutePath
        }.getOrDefault("")
    }

    private fun writeWavHeader(out: FileOutputStream, pcmDataLen: Int, sampleRate: Int) {
        val totalDataLen = pcmDataLen + 36
        val byteRate = sampleRate * 2
        val header = byteArrayOf(
            'R'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 'F'.code.toByte(),
            (totalDataLen and 0xff).toByte(), ((totalDataLen shr 8) and 0xff).toByte(),
            ((totalDataLen shr 16) and 0xff).toByte(), ((totalDataLen shr 24) and 0xff).toByte(),
            'W'.code.toByte(), 'A'.code.toByte(), 'V'.code.toByte(), 'E'.code.toByte(),
            'f'.code.toByte(), 'm'.code.toByte(), 't'.code.toByte(), ' '.code.toByte(),
            16, 0, 0, 0, 1, 0, 1, 0,
            (sampleRate and 0xff).toByte(), ((sampleRate shr 8) and 0xff).toByte(),
            ((sampleRate shr 16) and 0xff).toByte(), ((sampleRate shr 24) and 0xff).toByte(),
            (byteRate and 0xff).toByte(), ((byteRate shr 8) and 0xff).toByte(),
            ((byteRate shr 16) and 0xff).toByte(), ((byteRate shr 24) and 0xff).toByte(),
            2, 0, 16, 0,
            'd'.code.toByte(), 'a'.code.toByte(), 't'.code.toByte(), 'a'.code.toByte(),
            (pcmDataLen and 0xff).toByte(), ((pcmDataLen shr 8) and 0xff).toByte(),
            ((pcmDataLen shr 16) and 0xff).toByte(), ((pcmDataLen shr 24) and 0xff).toByte()
        )
        out.write(header)
    }

    private fun stopMonitoringInternal() {
        monitorJob?.cancel()
        monitorJob = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
    }

    companion object {
        private const val CHANNEL_ID = "dayos_sleep_monitor"
        private const val NOTIF_ID = 3001
        const val ACTION_START = "com.example.action.START_SLEEP_MONITOR"
        const val ACTION_STOP = "com.example.action.STOP_SLEEP_MONITOR"

        fun start(context: Context) {
            val intent = Intent(context.applicationContext, SleepMonitorForegroundService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context.applicationContext, SleepMonitorForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.applicationContext.stopService(intent)
        }
    }
}
