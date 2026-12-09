package com.snaptile.app

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast

class ScreenshotActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_DELETE) return
        val uri: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(EXTRA_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(EXTRA_URI)
        } ?: return

        val deleted = try {
            context.contentResolver.delete(uri, null, null) > 0
        } catch (_: Exception) {
            false
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NotificationHelper.NOTIF_ID_SAVED)

        val msg = if (deleted) R.string.toast_deleted else R.string.toast_delete_failed
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val ACTION_DELETE = "com.snaptile.app.ACTION_DELETE_SCREENSHOT"
        const val EXTRA_URI = "extra_uri"
    }
}
