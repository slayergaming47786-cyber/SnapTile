package com.snaptile.app

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast

object FeedbackHelper {

    fun vibrateOnCapture(context: Context) {
        if (!Prefs.isHapticEnabled(context)) return
        try {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(40L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(40L)
            }
        } catch (_: Exception) {
            // Ignore devices without vibrator support
        }
    }

    fun notifySaved(context: Context, uri: Uri, mimeType: String) {
        vibrateOnCapture(context)
        if (Prefs.isSilentCaptureEnabled(context)) return
        NotificationHelper.showSavedNotification(context, uri, mimeType)
        Toast.makeText(context, R.string.toast_saved, Toast.LENGTH_SHORT).show()
    }

    fun notifyFailure(context: Context, messageRes: Int = R.string.toast_failed) {
        if (Prefs.isSilentCaptureEnabled(context)) return
        Toast.makeText(context, messageRes, Toast.LENGTH_SHORT).show()
    }
}
