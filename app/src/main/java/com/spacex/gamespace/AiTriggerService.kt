package com.spacex.gamespace

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.objects.ObjectDetection
import com.google.mlkit.vision.objects.defaults.ObjectDetectorOptions
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/** Live on-device visual object trigger. Reports detections; never injects game input. */
class AiTriggerService : Service() {
    companion object {
        const val ACTION_START = "com.spacex.gamespace.AI_START"
        const val ACTION_RESULT = "com.spacex.gamespace.AI_RESULT"
        const val ACTION_STOP = "com.spacex.gamespace.AI_STOP"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_DATA = "projection_data"
        const val EXTRA_MESSAGE = "message"
        const val EXTRA_ACTIVE = "active"
        private const val CHANNEL = "spacex_ai_trigger"
        private const val NOTIFICATION_ID = 4412
    }

    private val executor = Executors.newSingleThreadExecutor()
    private val processing = AtomicBoolean(false)
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: android.hardware.display.VirtualDisplay? = null
    private val detector by lazy {
        val options = ObjectDetectorOptions.Builder()
            .setDetectorMode(ObjectDetectorOptions.STREAM_MODE)
            .enableMultipleObjects()
            .enableClassification()
            .build()
        ObjectDetection.getClient(options)
    }
    private var lastReportMs = 0L
    private var screenWidth = 0
    private var screenHeight = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action != ACTION_START) return START_NOT_STICKY
        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else startForeground(NOTIFICATION_ID, notification)
        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val data = projectionData(intent)
        if (data == null || resultCode == 0) {
            report("Screen capture permission data missing.", false)
            stopSelf()
            return START_NOT_STICKY
        }
        try { startCapture(resultCode, data) }
        catch (t: Throwable) {
            report("AI Trigger start failed: ${t.javaClass.simpleName}: ${t.message}", false)
            stopSelf()
        }
        return START_NOT_STICKY
    }


    @Suppress("DEPRECATION")
    private fun projectionData(intent: Intent): Intent? = if (Build.VERSION.SDK_INT >= 33) {
        intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
    } else {
        intent.getParcelableExtra(EXTRA_DATA)
    }

    private fun startCapture(resultCode: Int, data: Intent) {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(metrics)
        screenWidth = metrics.widthPixels
        screenHeight = metrics.heightPixels
        val density = metrics.densityDpi
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = manager.getMediaProjection(resultCode, data)
        reader = ImageReader.newInstance(screenWidth, screenHeight, PixelFormat.RGBA_8888, 3)
        reader?.setOnImageAvailableListener({ source ->
            val image = try { source.acquireLatestImage() } catch (_: Throwable) { null } ?: return@setOnImageAvailableListener
            if (!processing.compareAndSet(false, true)) { image.close(); return@setOnImageAvailableListener }
            val bitmap = try { imageToBitmap(image) } catch (_: Throwable) { null } finally { image.close() }
            if (bitmap == null) { processing.set(false); return@setOnImageAvailableListener }
            val input = InputImage.fromBitmap(bitmap, 0)
            detector.process(input)
                .addOnSuccessListener { objects ->
                    val now = System.currentTimeMillis()
                    if (objects.isNotEmpty() && now - lastReportMs >= 1200L) {
                        lastReportMs = now
                        val summary = objects.take(5).mapIndexed { index, obj ->
                            val label = obj.labels.firstOrNull()?.let { "${it.text} ${(it.confidence * 100).toInt()}%" } ?: "Object"
                            "${index + 1}. $label"
                        }.joinToString("\n")
                        report("Detected ${objects.size} object(s):\n$summary", true)
                    } else if (now - lastReportMs >= 5000L) {
                        lastReportMs = now
                        report("AI Trigger aktif · belum ada objek terdeteksi pada frame terbaru.", true)
                    }
                }
                .addOnFailureListener { error -> report("Detection error: ${error.message ?: "unknown"}", true) }
                .addOnCompleteListener { bitmap.recycle(); processing.set(false) }
        }, android.os.Handler(android.os.Looper.getMainLooper()))
        projection?.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { report("Screen capture stopped.", false); stopSelf() }
        }, null)
        display = projection?.createVirtualDisplay(
            "SpaceX-AI-Trigger", screenWidth, screenHeight, density,
            android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader?.surface, null, android.os.Handler(android.os.Looper.getMainLooper())
        )
        report("AI Trigger active · ${screenWidth}x${screenHeight} · ML Kit object detection ready.", true)
    }

    private fun imageToBitmap(image: Image): Bitmap {
        val plane = image.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * image.width
        val paddedWidth = image.width + rowPadding / pixelStride
        val padded = Bitmap.createBitmap(paddedWidth, image.height, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(buffer)
        val cropped = Bitmap.createBitmap(padded, 0, 0, image.width, image.height)
        if (cropped !== padded) padded.recycle()
        return cropped
    }

    private fun report(message: String, active: Boolean) {
        sendBroadcast(Intent(ACTION_RESULT).setPackage(packageName).putExtra(EXTRA_MESSAGE, message).putExtra(EXTRA_ACTIVE, active))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(CHANNEL, "SpaceX AI Trigger", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL) else Notification.Builder(this)
        return builder.setContentTitle("SpaceX AI Trigger")
            .setContentText("Live visual object detection is running")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        try { display?.release() } catch (_: Throwable) {}
        try { reader?.close() } catch (_: Throwable) {}
        try { projection?.stop() } catch (_: Throwable) {}
        try { detector.close() } catch (_: Throwable) {}
        executor.shutdown()
        report("AI Trigger stopped.", false)
        super.onDestroy()
    }
}
