package com.snaptile.app

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class CaptureProxyActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var startedFlow = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) {
            finishSilently()
            return
        }
        handleTrigger(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!startedFlow) {
            handleTrigger(intent)
        }
    }

    private fun handleTrigger(triggerIntent: Intent?) {
        startedFlow = true
        val fromShade = triggerIntent?.getBooleanExtra(EXTRA_FROM_SHADE, true) ?: true
        val delayMs = if (fromShade) Prefs.getShadeDelayMs(this) else 120L

        if (Prefs.isRootEnabled(this)) {
            handler.postDelayed({
                RootHelper.captureNow(applicationContext)
                finishSilently()
            }, delayMs)
            return
        }

        val accessibility = SnapAccessibilityService.instance
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && accessibility != null) {
            accessibility.captureNativeScreenshot(
                delayMs = delayMs,
                dismissShadeFirst = fromShade
            )
            finishSilently()
            return
        }

        if (Prefs.isProtectRecordingEnabled(this)) {
            showRecordingGuardDialog(fromShade)
            return
        }

        proceedToMediaProjection(fromShade)
    }

    private fun showRecordingGuardDialog(fromShade: Boolean) {
        AlertDialog.Builder(this)
            .setTitle(R.string.guard_dialog_title)
            .setMessage(R.string.guard_dialog_message)
            .setPositiveButton(R.string.guard_dialog_continue) { _, _ ->
                proceedToMediaProjection(fromShade)
            }
            .setNeutralButton(R.string.guard_dialog_settings) { _, _ ->
                startActivity(
                    Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                finishSilently()
            }
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                finishSilently()
            }
            .setOnCancelListener { finishSilently() }
            .show()
    }

    private fun proceedToMediaProjection(fromShade: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                REQ_STORAGE
            )
            return
        }

        handler.postDelayed({ requestProjection() }, if (fromShade) 150L else 0L)
    }

    private fun requestProjection() {
        val projectionManager =
            getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        @Suppress("DEPRECATION")
        startActivityForResult(projectionManager.createScreenCaptureIntent(), REQ_MEDIA_PROJECTION)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_STORAGE) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                requestProjection()
            } else {
                Toast.makeText(this, R.string.toast_storage_denied, Toast.LENGTH_SHORT).show()
                finishSilently()
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_MEDIA_PROJECTION) {
            if (resultCode == RESULT_OK && data != null) {
                val serviceIntent = MediaProjectionService.createIntent(
                    context = this,
                    resultCode = resultCode,
                    data = data,
                    delayMs = Prefs.getShadeDelayMs(this)
                )
                ContextCompat.startForegroundService(this, serviceIntent)
            }
            finishSilently()
        }
    }

    private fun finishSilently() {
        handler.removeCallbacksAndMessages(null)
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_FROM_SHADE = "extra_from_shade"
        private const val REQ_MEDIA_PROJECTION = 2001
        private const val REQ_STORAGE = 2002

        fun createIntent(context: Context, fromShade: Boolean): Intent {
            return Intent(context, CaptureProxyActivity::class.java).apply {
                putExtra(EXTRA_FROM_SHADE, fromShade)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
                )
            }
        }

        fun launch(context: Context, fromShade: Boolean) {
            context.startActivity(createIntent(context, fromShade))
        }
    }
}
