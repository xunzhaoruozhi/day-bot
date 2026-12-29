package com.example.core.device

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicReference

data class ScreenShareState(
    val isActive: Boolean = false,
    val width: Int = 0,
    val height: Int = 0,
    val lastCapturedAtMs: Long = 0L,
    val lastSavedFilePath: String = "",
    val statusMessage: String = "未开启屏幕共享"
)

/**
 * Coordinates real Android MediaProjection screen capture for both
 * MOSS-Live visual screen sharing and AI Cabin / Agent screen reading tools.
 */
object ScreenCaptureCoordinator {
    private val _state = MutableStateFlow(ScreenShareState())
    val state: StateFlow<ScreenShareState> = _state.asStateFlow()

    private val latestBitmapRef = AtomicReference<Bitmap?>(null)

    internal fun updateState(transform: (ScreenShareState) -> ScreenShareState) {
        _state.value = transform(_state.value)
    }

    internal fun storeLatestBitmap(bitmap: Bitmap) {
        val old = latestBitmapRef.getAndSet(bitmap)
        if (old != null && old !== bitmap && !old.isRecycled) {
            try {
                old.recycle()
            } catch (_: Throwable) {
            }
        }
        _state.value = _state.value.copy(lastCapturedAtMs = System.currentTimeMillis())
    }

    internal fun clearLatestBitmap() {
        val old = latestBitmapRef.getAndSet(null)
        if (old != null && !old.isRecycled) {
            try {
                old.recycle()
            } catch (_: Throwable) {
            }
        }
    }

    fun startSession(context: Context, resultCode: Int, data: Intent) {
        if (resultCode != Activity.RESULT_OK) {
            _state.value = _state.value.copy(
                isActive = false,
                statusMessage = "用户取消了屏幕共享授权"
            )
            return
        }
        val serviceIntent = Intent(context, ScreenCaptureForegroundService::class.java).apply {
            action = ScreenCaptureForegroundService.ACTION_START
            putExtra(ScreenCaptureForegroundService.EXTRA_RESULT_CODE, resultCode)
            putExtra(ScreenCaptureForegroundService.EXTRA_DATA, data)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    }

    fun stopSession(context: Context) {
        val serviceIntent = Intent(context, ScreenCaptureForegroundService::class.java).apply {
            action = ScreenCaptureForegroundService.ACTION_STOP
        }
        context.startService(serviceIntent)
    }

    fun captureLatestFrameJpeg(maxWidth: Int = 720, quality: Int = 76): ByteArray? {
        val source = latestBitmapRef.get() ?: return null
        if (source.isRecycled) return null
        return runCatching {
            val copy = source.copy(Bitmap.Config.ARGB_8888, false) ?: return null
            val scaled = if (copy.width > maxWidth && maxWidth > 0) {
                val targetHeight = ((copy.height.toFloat() / copy.width.toFloat()) * maxWidth).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(copy, maxWidth, targetHeight, true).also {
                    if (it !== copy) copy.recycle()
                }
            } else {
                copy
            }
            val stream = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(40, 95), stream)
            scaled.recycle()
            stream.toByteArray()
        }.getOrNull()
    }

    fun captureAndSaveToCache(context: Context, maxWidth: Int = 1080): File? {
        val bytes = captureLatestFrameJpeg(maxWidth = maxWidth, quality = 82) ?: return null
        return runCatching {
            val dir = File(context.cacheDir, "screen_captures").apply { mkdirs() }
            val file = File(dir, "screen_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { it.write(bytes) }
            _state.value = _state.value.copy(
                lastSavedFilePath = file.absolutePath,
                lastCapturedAtMs = System.currentTimeMillis()
            )
            file
        }.getOrNull()
    }
}

class ScreenCaptureForegroundService : Service() {

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureThread: HandlerThread? = null
    private var captureHandler: Handler? = null

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            releaseResources("屏幕共享已结束")
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                releaseResources("屏幕共享已手动停止")
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(EXTRA_DATA)
                }
                if (resultCode != Activity.RESULT_OK || data == null) {
                    ScreenCaptureCoordinator.updateState {
                        it.copy(isActive = false, statusMessage = "屏幕共享授权参数无效")
                    }
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundWithProjectionType()
                startProjection(resultCode, data)
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundWithProjectionType() {
        createNotificationChannel()
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Day OS 屏幕共享与识屏运行中")
            .setContentText("正在为 AI 小屋 / MOSS-Live 提供实时屏幕画面，随时可在应用内停止")
            .setSmallIcon(android.R.drawable.ic_menu_camera)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startProjection(resultCode: Int, data: Intent) {
        releaseResources("正在重新建立屏幕共享...")
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = runCatching { manager.getMediaProjection(resultCode, data) }.getOrNull()
        if (projection == null) {
            ScreenCaptureCoordinator.updateState {
                it.copy(isActive = false, statusMessage = "系统未返回有效的 MediaProjection 实例")
            }
            stopSelf()
            return
        }

        val metrics = DisplayMetrics()
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        // Downscale cleanly to balance clarity & memory for Vision / MOSS-Live streaming
        val scale = if (metrics.widthPixels > 1080) 1080f / metrics.widthPixels else 0.75f
        val width = (metrics.widthPixels * scale).toInt().coerceAtLeast(360)
        val height = (metrics.heightPixels * scale).toInt().coerceAtLeast(640)
        val densityDpi = metrics.densityDpi

        val thread = HandlerThread("DayOsScreenCapture").apply { start() }
        val handler = Handler(thread.looper)
        captureThread = thread
        captureHandler = handler

        val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        reader.setOnImageAvailableListener({ r ->
            val image = runCatching { r.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
            try {
                val plane = image.planes.firstOrNull() ?: return@setOnImageAvailableListener
                val buffer = plane.buffer
                val pixelStride = plane.pixelStride
                val rowStride = plane.rowStride
                val rowPadding = rowStride - pixelStride * width
                val rawBitmap = Bitmap.createBitmap(
                    width + rowPadding / pixelStride,
                    height,
                    Bitmap.Config.ARGB_8888
                )
                rawBitmap.copyPixelsFromBuffer(buffer)
                val cropped = if (rawBitmap.width > width) {
                    Bitmap.createBitmap(rawBitmap, 0, 0, width, height).also { rawBitmap.recycle() }
                } else {
                    rawBitmap
                }
                ScreenCaptureCoordinator.storeLatestBitmap(cropped)
            } catch (_: Throwable) {
            } finally {
                image.close()
            }
        }, handler)

        projection.registerCallback(projectionCallback, handler)
        val display = projection.createVirtualDisplay(
            "DayOsScreenShare",
            width,
            height,
            densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            handler
        )

        mediaProjection = projection
        imageReader = reader
        virtualDisplay = display

        ScreenCaptureCoordinator.updateState {
            it.copy(
                isActive = true,
                width = width,
                height = height,
                statusMessage = "屏幕共享已开启 (${width}x${height})"
            )
        }
    }

    private fun releaseResources(statusMsg: String) {
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.setOnImageAvailableListener(null, null) }
        runCatching { imageReader?.close() }
        imageReader = null
        runCatching { mediaProjection?.unregisterCallback(projectionCallback) }
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        runCatching { captureThread?.quitSafely() }
        captureThread = null
        captureHandler = null
        ScreenCaptureCoordinator.clearLatestBitmap()
        ScreenCaptureCoordinator.updateState {
            it.copy(isActive = false, statusMessage = statusMsg)
        }
    }

    override fun onDestroy() {
        releaseResources("屏幕共享服务已关闭")
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Day OS 屏幕共享",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "用于 AI 实时识屏与 MOSS-Live 屏幕共享"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val ACTION_START = "com.example.core.device.ACTION_START_SCREEN_CAPTURE"
        const val ACTION_STOP = "com.example.core.device.ACTION_STOP_SCREEN_CAPTURE"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_DATA = "extra_data"
        private const val CHANNEL_ID = "dayos_screen_capture_channel"
        private const val NOTIFICATION_ID = 4201
    }
}
