package com.example.core.hardware

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.core.common.TimeSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class LiveActivityStatus(
    val todaySteps: Int = 0,
    val stepGoal: Int = 8000,
    val isMovingNow: Boolean = false,
    val motionLabel: String = "静坐监测中",
    val sensorSourceLabel: String = "等待步数传感权限",
    val autoResetCountToday: Int = 0,
    val lastAutoResetLabel: String = "尚未触发自动重置",
    val hasActivityPermission: Boolean = false
) {
    val stepProgress: Float
        get() = (todaySteps.toFloat() / stepGoal.coerceAtLeast(1000)).coerceIn(0f, 1f)
}

/**
 * WeChat-Steps-style live daily step counter & real motion monitor for smart sedentary detection.
 * Uses Android TYPE_STEP_COUNTER / TYPE_STEP_DETECTOR with foreground TYPE_ACCELEROMETER fallback
 * and GPS workout sync — never fabricates random steps.
 */
class StepAndMotionMonitor(
    context: Context,
    private val onAutoMovementDetected: (stepsDelta: Int, nowEpochMs: Long) -> Unit
) {
    private val appContext = context.applicationContext
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val _status = MutableStateFlow(LiveActivityStatus())
    val status: StateFlow<LiveActivityStatus> = _status.asStateFlow()

    private var active = false
    private var dayKey: String = TimeSpec.todayIso()
    private var persistedStepsBase: Int = 0
    private var hardwareCounterAnchor: Float? = null
    private var recentBurstSteps: Int = 0
    private var lastStepTimestampMs: Long = 0L
    private var lastAutoResetMs: Long = 0L
    private var lastAccelPeakMs: Long = 0L

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val now = System.currentTimeMillis()
            ensureDayRollover(now)

            when (event.sensor.type) {
                Sensor.TYPE_STEP_COUNTER -> {
                    val rawTotal = event.values.firstOrNull() ?: return
                    val anchor = hardwareCounterAnchor ?: rawTotal.also { hardwareCounterAnchor = it }
                    val sessionSteps = (rawTotal - anchor).roundToInt().coerceAtLeast(0)
                    val newTodayTotal = (persistedStepsBase + sessionSteps).coerceAtLeast(_status.value.todaySteps)
                    val delta = (newTodayTotal - _status.value.todaySteps).coerceAtLeast(0)
                    if (delta > 0) {
                        handleStepsIncremented(newTodayTotal, delta, now, "硬件步数传感器")
                    }
                }

                Sensor.TYPE_STEP_DETECTOR -> {
                    val newTodayTotal = _status.value.todaySteps + 1
                    handleStepsIncremented(newTodayTotal, 1, now, "步态检测传感器")
                }

                Sensor.TYPE_ACCELEROMETER -> {
                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2]
                    val mag = sqrt((x * x + y * y + z * z).toDouble())
                    if (mag > 12.1 && now - lastAccelPeakMs > 380L) {
                        lastAccelPeakMs = now
                        val newTodayTotal = _status.value.todaySteps + 1
                        handleStepsIncremented(newTodayTotal, 1, now, "加速度动态计步")
                    }
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun restorePersistedTodaySteps(savedDate: String, savedSteps: Int, stepGoal: Int) {
        val today = TimeSpec.todayIso()
        dayKey = today
        persistedStepsBase = if (savedDate == today) savedSteps.coerceAtLeast(0) else 0
        hardwareCounterAnchor = null
        _status.update {
            it.copy(
                todaySteps = persistedStepsBase,
                stepGoal = stepGoal.coerceAtLeast(2000),
                hasActivityPermission = hasActivityPermission()
            )
        }
    }

    fun hasActivityPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
    }

    fun startMonitoring() {
        val sm = sensorManager ?: return
        val hasPerm = hasActivityPermission()
        if (active) stopMonitoring()

        val stepCounter = if (hasPerm) sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) else null
        val stepDetector = if (hasPerm) sm.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) else null

        val sourceLabel = when {
            stepCounter != null -> {
                sm.registerListener(sensorListener, stepCounter, SensorManager.SENSOR_DELAY_UI)
                active = true
                "硬件步数传感器已连接"
            }
            stepDetector != null -> {
                sm.registerListener(sensorListener, stepDetector, SensorManager.SENSOR_DELAY_UI)
                active = true
                "步态检测传感器已连接"
            }
            else -> {
                val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
                if (accel != null) {
                    sm.registerListener(sensorListener, accel, SensorManager.SENSOR_DELAY_NORMAL)
                    active = true
                    if (hasPerm) "加速度计动态步数监测" else "加速度计监测（授步数权限更精准）"
                } else {
                    "设备无步数传感器（支持 GPS 联动）"
                }
            }
        }

        _status.update {
            it.copy(
                hasActivityPermission = hasPerm,
                sensorSourceLabel = sourceLabel
            )
        }
    }

    fun stopMonitoring() {
        if (!active) return
        try {
            sensorManager?.unregisterListener(sensorListener)
        } catch (_: Exception) {
        }
        active = false
    }

    /**
     * Links foreground GPS workout motion directly into today's step count & sedentary auto-reset.
     */
    fun syncFromGpsWorkout(workoutStepsDelta: Int, isGpsMoving: Boolean) {
        val now = System.currentTimeMillis()
        ensureDayRollover(now)
        if (workoutStepsDelta > 0) {
            val nextTotal = _status.value.todaySteps + workoutStepsDelta
            persistedStepsBase = nextTotal
            hardwareCounterAnchor = null
            handleStepsIncremented(nextTotal, workoutStepsDelta, now, "GPS 轨迹 + 步数联动")
        } else if (isGpsMoving) {
            triggerAutoSedentaryReset(0, now, "GPS 位移检测到活动")
        }
    }

    private fun handleStepsIncremented(newTotal: Int, delta: Int, nowMs: Long, source: String) {
        if (nowMs - lastStepTimestampMs > 45_000L) {
            recentBurstSteps = 0
        }
        lastStepTimestampMs = nowMs
        recentBurstSteps += delta

        _status.update {
            it.copy(
                todaySteps = newTotal,
                isMovingNow = true,
                motionLabel = if (recentBurstSteps >= 12) "活跃步行中" else "轻微起身活动",
                sensorSourceLabel = source
            )
        }

        // Auto-reset sedentary timer when user walks a meaningful burst (>= 12 steps) with 2-min debounce
        if (recentBurstSteps >= 12 && nowMs - lastAutoResetMs >= 120_000L) {
            triggerAutoSedentaryReset(recentBurstSteps, nowMs, source)
            recentBurstSteps = 0
        }
    }

    private fun triggerAutoSedentaryReset(burstSteps: Int, nowMs: Long, source: String) {
        lastAutoResetMs = nowMs
        val timeText = TimeSpec.formatTimeOfDay(nowMs)
        _status.update {
            it.copy(
                isMovingNow = true,
                motionLabel = "检测到活动 · 已自动重置久坐",
                sensorSourceLabel = source,
                autoResetCountToday = it.autoResetCountToday + 1,
                lastAutoResetLabel = "$timeText 自动重置"
            )
        }
        onAutoMovementDetected(burstSteps, nowMs)
    }

    private fun ensureDayRollover(nowMs: Long) {
        val today = TimeSpec.todayIso(nowMs)
        if (today != dayKey) {
            dayKey = today
            persistedStepsBase = 0
            hardwareCounterAnchor = null
            recentBurstSteps = 0
            _status.update {
                it.copy(
                    todaySteps = 0,
                    autoResetCountToday = 0,
                    isMovingNow = false,
                    motionLabel = "新的一天 · 静坐监测中"
                )
            }
        }
    }
}
