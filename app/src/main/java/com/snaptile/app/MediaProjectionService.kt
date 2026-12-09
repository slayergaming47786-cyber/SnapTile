package com.snaptile.app

import android.app.Activity
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import android.widget.Toast
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MediaProjectionService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val captured = AtomicBoolean(false)

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            mainHandler.post { cleanupProjection() }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat()

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        val data = extractDataIntent(intent)
        val delayMs = intent?.getLongExtra(EXTRA_DELAY_MS, Prefs.DEFAULT_DELAY_MS)
            ?: Prefs.DEFAULT_DELAY_MS

        if (resultCode != Activity.RESULT_OK || data == null) {
            stopGracefully()
            return START_NOT_STICKY
        }

        // Safety timeout ensures the service never lingers in RAM if display fails to produce a frame.
        mainHandler.postDelayed({
            if (captured.compareAndSet(false, true)) {
                Toast.makeText(this, R.string.toast_failed, Toast.LENGTH_SHORT).show()
                stopGracefully()
            }
        }, 5000L)

        mainHandler.postDelayed({
            startCapture(resultCode, data)
        }, delayMs.coerceAtLeast(150L))

        return START_NOT_STICKY
    }

    private fun startForegroundCompat() {
        val notification = NotificationHelper.buildForegroundCaptureNotification(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NotificationHelper.NOTIF_ID_FOREGROUND,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NotificationHelper.NOTIF_ID_FOREGROUND, notification)
        }
    }

    private fun extractDataIntent(intent: Intent?): Intent? {
        if (intent == null) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_DATA)
        }
    }

    private fun startCapture(resultCode: Int, data: Intent) {
        try {
            val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val projection = mgr.getMediaProjection(resultCode, data)
            if (projection == null) {
                stopGracefully()
                return
            }
            mediaProjection = projection
            projection.registerCallback(projectionCallback, mainHandler)

            val (width, height, densityDpi) = getScreenMetrics()
            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            imageReader = reader

            reader.setOnImageAvailableListener({ r ->
                if (!captured.compareAndSet(false, true)) return@setOnImageAvailableListener
                val image = r.acquireLatestImage()
                if (image == null) {
                    captured.set(false)
                    return@setOnImageAvailableListener
                }

                val bitmap = try {
                    ScreenshotSaver.bitmapFromImage(image, width, height)
                } finally {
                    image.close()
                }

                cleanupProjection()

                ioExecutor.execute {
                    val uri = try {
                        ScreenshotSaver.saveBitmapToGallery(applicationContext, bitmap)
                    } finally {
                        bitmap.recycle()
                    }
                    mainHandler.post {
                        if (uri != null) {
                            NotificationHelper.showSavedNotification(applicationContext, uri)
                            Toast.makeText(
                                applicationContext,
                                R.string.toast_saved,
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            Toast.makeText(
                                applicationContext,
                                R.string.toast_failed,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        stopGracefully()
                    }
                }
            }, mainHandler)

            virtualDisplay = projection.createVirtualDisplay(
                "SnapTileCapture",
                width,
                height,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                mainHandler
            )
        } catch (_: Exception) {
            Toast.makeText(this, R.string.toast_failed, Toast.LENGTH_SHORT).show()
            stopGracefully()
        }
    }

    private fun getScreenMetrics(): Triple<Int, Int, Int> {
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val densityDpi = resources.displayMetrics.densityDpi
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            Triple(bounds.width().coerceAtLeast(1), bounds.height().coerceAtLeast(1), densityDpi)
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
            Triple(
                metrics.widthPixels.coerceAtLeast(1),
                metrics.heightPixels.coerceAtLeast(1),
                metrics.densityDpi
            )
        }
    }

    private fun cleanupProjection() {
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.setOnImageAvailableListener(null, null)
        imageReader?.close()
        imageReader = null
        mediaProjection?.unregisterCallback(projectionCallback)
        mediaProjection?.stop()
        mediaProjection = null
    }

    private fun stopGracefully() {
        mainHandler.removeCallbacksAndMessages(null)
        cleanupProjection()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        cleanupProjection()
        ioExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_RESULT_CODE = "extra_result_code"
        private const val EXTRA_DATA = "extra_data"
        private const val EXTRA_DELAY_MS = "extra_delay_ms"

        fun createIntent(
            context: Context,
            resultCode: Int,
            data: Intent,
            delayMs: Long
        ): Intent {
            return Intent(context, MediaProjectionService::class.java).apply {
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_DATA, data)
                putExtra(EXTRA_DELAY_MS, delayMs)
            }
        }
    }
}
