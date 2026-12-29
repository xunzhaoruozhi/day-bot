package com.example.core.hardware

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class GpsPoint(
    val latitude: Double,
    val longitude: Double,
    val speedMps: Float,
    val accuracyMeters: Float,
    val timestampMs: Long
)

enum class MotionState(val label: String) {
    IDLE("静止"),
    WALKING("步行中"),
    RUNNING("跑步中"),
    CYCLING("骑行中")
}

data class LiveWorkoutTelemetry(
    val isTracking: Boolean = false,
    val isPaused: Boolean = false,
    val activityType: String = "户外健走",
    val motionState: MotionState = MotionState.IDLE,
    val gpsStatusText: String = "等待开启 GPS 定位",
    val gpsAccuracyMeters: Float? = null,
    val elapsedSeconds: Long = 0L,
    val distanceMeters: Double = 0.0,
    val currentSpeedKmh: Float = 0f,
    val steps: Int = 0,
    val estimatedKcal: Int = 0,
    val routePoints: List<GpsPoint> = emptyList()
) {
    val distanceKm: Double get() = distanceMeters / 1000.0
    val paceMinutesPerKm: String
        get() {
            if (distanceMeters < 30.0 || elapsedSeconds < 5L) return "--'--\""
            val secPerKm = (elapsedSeconds / (distanceMeters / 1000.0)).roundToInt()
            val min = (secPerKm / 60).coerceAtMost(59)
            val sec = secPerKm % 60
            return String.format("%d'%02d\"", min, sec)
        }
}

/**
 * Real foreground Android GPS & step-sensor workout tracker.
 * Uses built-in LocationManager (GPS + Network) and SensorManager (TYPE_STEP_COUNTER / ACCELEROMETER)
 * with zero background location privileges and zero simulated fake GPS points.
 */
class GpsWorkoutTracker(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val locationManager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    private val sensorManager = appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val _telemetry = MutableStateFlow(LiveWorkoutTelemetry())
    val telemetry: StateFlow<LiveWorkoutTelemetry> = _telemetry.asStateFlow()

    private var timerJob: Job? = null
    private var initialStepCounterBaseline: Float? = null
    private var lastAccelPeakMs: Long = 0L
    private var lastValidLocation: Location? = null

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            val state = _telemetry.value
            if (!state.isTracking || state.isPaused) return

            // Filter very noisy fixes > 65m when we already have a lock
            if (lastValidLocation != null && location.hasAccuracy() && location.accuracy > 65f) {
                _telemetry.update { it.copy(gpsAccuracyMeters = location.accuracy, gpsStatusText = "GPS 信号较弱 (±${location.accuracy.roundToInt()}m)") }
                return
            }

            val prev = lastValidLocation
            val segmentMeters = if (prev != null) {
                haversineMeters(prev.latitude, prev.longitude, location.latitude, location.longitude)
            } else 0.0

            // Ignore micro jitter < 2.5m while stationary
            val acceptedDelta = if (prev != null && segmentMeters < 2.5) 0.0 else segmentMeters
            val nextDistance = state.distanceMeters + acceptedDelta

            val speedMps = if (location.hasSpeed() && location.speed >= 0f) {
                location.speed
            } else if (prev != null && location.time > prev.time) {
                (acceptedDelta / ((location.time - prev.time) / 1000.0)).toFloat().coerceAtLeast(0f)
            } else 0f
            val speedKmh = speedMps * 3.6f

            val inferredMotion = inferMotionState(speedKmh, state.steps)
            val point = GpsPoint(
                latitude = location.latitude,
                longitude = location.longitude,
                speedMps = speedMps,
                accuracyMeters = if (location.hasAccuracy()) location.accuracy else 15f,
                timestampMs = System.currentTimeMillis()
            )
            val updatedRoute = if (prev == null || acceptedDelta >= 2.5) {
                state.routePoints + point
            } else {
                state.routePoints
            }
            lastValidLocation = location

            val kcal = computeCalories(nextDistance, state.elapsedSeconds, state.steps)
            _telemetry.update {
                it.copy(
                    motionState = inferredMotion,
                    gpsAccuracyMeters = point.accuracyMeters,
                    gpsStatusText = "GPS 已锁定 · 精度 ±${point.accuracyMeters.roundToInt()}m",
                    distanceMeters = nextDistance,
                    currentSpeedKmh = speedKmh,
                    estimatedKcal = kcal,
                    routePoints = updatedRoute
                )
            }
        }

        override fun onProviderDisabled(provider: String) {
            _telemetry.update { it.copy(gpsStatusText = "定位服务未开启，请在系统设置中打开 GPS") }
        }
    }

    private val stepListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val state = _telemetry.value
            if (!state.isTracking || state.isPaused) return
            when (event.sensor.type) {
                Sensor.TYPE_STEP_COUNTER -> {
                    val total = event.values.firstOrNull() ?: return
                    val base = initialStepCounterBaseline ?: total.also { initialStepCounterBaseline = it }
                    val deltaSteps = (total - base).roundToInt().coerceAtLeast(0)
                    _telemetry.update {
                        it.copy(
                            steps = deltaSteps,
                            estimatedKcal = computeCalories(it.distanceMeters, it.elapsedSeconds, deltaSteps),
                            motionState = if (it.motionState == MotionState.IDLE && deltaSteps > it.steps) MotionState.WALKING else it.motionState
                        )
                    }
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    // Fallback cadence detector when hardware step counter isn't present
                    val x = event.values[0]
                    val y = event.values[1]
                    val z = event.values[2]
                    val magnitude = sqrt((x * x + y * y + z * z).toDouble())
                    val now = System.currentTimeMillis()
                    if (magnitude > 12.2 && now - lastAccelPeakMs > 380L) {
                        lastAccelPeakMs = now
                        val nextSteps = state.steps + 1
                        _telemetry.update {
                            it.copy(
                                steps = nextSteps,
                                estimatedKcal = computeCalories(it.distanceMeters, it.elapsedSeconds, nextSteps),
                                motionState = if (it.motionState == MotionState.IDLE) MotionState.WALKING else it.motionState
                            )
                        }
                    }
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun selectActivityType(type: String) {
        _telemetry.update { it.copy(activityType = type) }
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun startTracking() {
        if (!hasLocationPermission()) {
            _telemetry.update { it.copy(gpsStatusText = "请先授予前台定位权限以记录 GPS 路线与距离") }
            return
        }
        lastValidLocation = null
        initialStepCounterBaseline = null
        _telemetry.update {
            LiveWorkoutTelemetry(
                isTracking = true,
                isPaused = false,
                activityType = it.activityType,
                motionState = MotionState.IDLE,
                gpsStatusText = "正在搜索 GPS 卫星定位信号..."
            )
        }

        registerLocationUpdates()
        registerStepSensors()
        startClock()
    }

    fun togglePause() {
        val state = _telemetry.value
        if (!state.isTracking) return
        val nextPaused = !state.isPaused
        _telemetry.update {
            it.copy(
                isPaused = nextPaused,
                gpsStatusText = if (nextPaused) "运动已暂停" else "GPS 记录已恢复"
            )
        }
    }

    fun stopAndReset(): LiveWorkoutTelemetry {
        val snapshot = _telemetry.value
        unregisterHardware()
        timerJob?.cancel()
        timerJob = null
        lastValidLocation = null
        initialStepCounterBaseline = null
        _telemetry.value = LiveWorkoutTelemetry(activityType = snapshot.activityType)
        return snapshot
    }

    @SuppressLint("MissingPermission")
    private fun registerLocationUpdates() {
        val lm = locationManager ?: return
        try {
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            var attached = false
            providers.forEach { provider ->
                if (lm.isProviderEnabled(provider)) {
                    lm.requestLocationUpdates(provider, 2_000L, 2f, locationListener, Looper.getMainLooper())
                    attached = true
                    lm.getLastKnownLocation(provider)?.let { last ->
                        if (System.currentTimeMillis() - last.time < 60_000L) {
                            locationListener.onLocationChanged(last)
                        }
                    }
                }
            }
            if (!attached) {
                _telemetry.update { it.copy(gpsStatusText = "设备未开启定位开关，仍可计时与计步") }
            }
        } catch (_: SecurityException) {
            _telemetry.update { it.copy(gpsStatusText = "未获得定位权限") }
        } catch (_: Exception) {
            _telemetry.update { it.copy(gpsStatusText = "定位服务暂不可用，继续计步模式") }
        }
    }

    private fun registerStepSensors() {
        val sm = sensorManager ?: return
        val hasActivityPerm = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED
        val stepCounter = if (hasActivityPerm) sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) else null
        if (stepCounter != null) {
            sm.registerListener(stepListener, stepCounter, SensorManager.SENSOR_DELAY_UI)
        } else {
            val accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            if (accel != null) {
                sm.registerListener(stepListener, accel, SensorManager.SENSOR_DELAY_GAME)
            }
        }
    }

    private fun unregisterHardware() {
        try {
            locationManager?.removeUpdates(locationListener)
        } catch (_: Exception) {
        }
        try {
            sensorManager?.unregisterListener(stepListener)
        } catch (_: Exception) {
        }
    }

    private fun startClock() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive) {
                delay(1_000L)
                _telemetry.update { cur ->
                    if (cur.isTracking && !cur.isPaused) {
                        val nextSec = cur.elapsedSeconds + 1L
                        cur.copy(
                            elapsedSeconds = nextSec,
                            estimatedKcal = computeCalories(cur.distanceMeters, nextSec, cur.steps)
                        )
                    } else cur
                }
            }
        }
    }

    companion object {
        fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val r = 6_371_000.0
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2) * sin(dLon / 2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return r * c
        }

        fun inferMotionState(speedKmh: Float, steps: Int): MotionState = when {
            speedKmh >= 13.5f -> MotionState.CYCLING
            speedKmh >= 6.5f -> MotionState.RUNNING
            speedKmh >= 1.2f || steps > 0 -> MotionState.WALKING
            else -> MotionState.IDLE
        }

        fun computeCalories(distanceMeters: Double, elapsedSeconds: Long, steps: Int): Int {
            val byDistance = (distanceMeters / 1000.0) * 62.0
            val bySteps = steps * 0.04
            val byTime = (elapsedSeconds / 60.0) * 3.5
            return maxOf(byDistance, bySteps, if (elapsedSeconds > 15) byTime * 0.4 else 0.0).roundToInt()
        }

        fun encodeRoutePoints(points: List<GpsPoint>): String {
            return points.joinToString(";") { "${it.latitude},${it.longitude}" }
        }

        fun decodeRoutePoints(raw: String): List<Pair<Double, Double>> {
            if (raw.isBlank()) return emptyList()
            return raw.split(";").mapNotNull { seg ->
                val parts = seg.split(",")
                if (parts.size == 2) {
                    val lat = parts[0].toDoubleOrNull()
                    val lng = parts[1].toDoubleOrNull()
                    if (lat != null && lng != null) lat to lng else null
                } else null
            }
        }
    }
}

/**
 * Local Android Notification helper for hydration and sedentary stand-up reminders.
 */
class HealthNotificationHelper(context: Context) {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    init {
        ensureChannel()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Day OS 健康与久坐提醒",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "用于本地喝水提醒与久坐起身提醒"
            }
            manager?.createNotificationChannel(channel)
        }
    }

    fun canPostNotifications(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    fun sendReminder(id: Int, title: String, content: String): Boolean {
        if (!canPostNotifications()) return false
        return try {
            val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(content)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()
            manager?.notify(id, notification)
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val CHANNEL_ID = "dayos_health_reminders"
        const val NOTIF_ID_WATER = 2001
        const val NOTIF_ID_SEDENTARY = 2002
    }
}
