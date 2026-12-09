package com.snaptile.app

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

object NotificationHelper {
    const val CHANNEL_TRIGGER = "snaptile_trigger"
    const val CHANNEL_CAPTURE = "snaptile_capture"

    const val NOTIF_ID_TRIGGER = 1001
    const val NOTIF_ID_FOREGROUND = 1002
    const val NOTIF_ID_SAVED = 1003

    private fun manager(context: Context): NotificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = manager(context)
        if (nm.getNotificationChannel(CHANNEL_TRIGGER) == null) {
            val triggerChannel = NotificationChannel(
                CHANNEL_TRIGGER,
                context.getString(R.string.channel_trigger_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.channel_trigger_desc)
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
            nm.createNotificationChannel(triggerChannel)
        }
        if (nm.getNotificationChannel(CHANNEL_CAPTURE) == null) {
            val captureChannel = NotificationChannel(
                CHANNEL_CAPTURE,
                context.getString(R.string.channel_capture_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.channel_capture_desc)
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
            }
            nm.createNotificationChannel(captureChannel)
        }
    }

    fun showTriggerNotification(context: Context) {
        ensureChannels(context)
        val captureIntent = CaptureProxyActivity.createIntent(context, fromShade = true)
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIF_ID_TRIGGER,
            captureIntent,
            immutableFlags(PendingIntent.FLAG_UPDATE_CURRENT)
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_TRIGGER)
            .setSmallIcon(R.drawable.ic_tile_screenshot)
            .setContentTitle(context.getString(R.string.notif_trigger_title))
            .setContentText(context.getString(R.string.notif_trigger_text))
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                R.drawable.ic_tile_screenshot,
                context.getString(R.string.notif_trigger_action),
                pendingIntent
            )
            .build()

        if (canPostNotifications(context)) {
            manager(context).notify(NOTIF_ID_TRIGGER, notification)
        }
    }

    fun hideTriggerNotification(context: Context) {
        manager(context).cancel(NOTIF_ID_TRIGGER)
    }

    fun buildForegroundCaptureNotification(context: Context): Notification {
        ensureChannels(context)
        return NotificationCompat.Builder(context, CHANNEL_CAPTURE)
            .setSmallIcon(R.drawable.ic_tile_screenshot)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(context.getString(R.string.notif_capturing))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun showSavedNotification(context: Context, imageUri: Uri, mimeType: String = "image/png") {
        ensureChannels(context)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(imageUri, mimeType)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val viewPendingIntent = PendingIntent.getActivity(
            context,
            NOTIF_ID_SAVED,
            viewIntent,
            immutableFlags(PendingIntent.FLAG_UPDATE_CURRENT)
        )

        val shareBase = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, imageUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val shareIntent = Intent.createChooser(shareBase, context.getString(R.string.notif_action_share)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val sharePendingIntent = PendingIntent.getActivity(
            context,
            NOTIF_ID_SAVED + 1,
            shareIntent,
            immutableFlags(PendingIntent.FLAG_UPDATE_CURRENT)
        )

        val deleteIntent = Intent(context, ScreenshotActionReceiver::class.java).apply {
            action = ScreenshotActionReceiver.ACTION_DELETE
            putExtra(ScreenshotActionReceiver.EXTRA_URI, imageUri)
        }
        val deletePendingIntent = PendingIntent.getBroadcast(
            context,
            NOTIF_ID_SAVED + 2,
            deleteIntent,
            immutableFlags(PendingIntent.FLAG_UPDATE_CURRENT)
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_CAPTURE)
            .setSmallIcon(R.drawable.ic_tile_screenshot)
            .setContentTitle(context.getString(R.string.notif_saved_title))
            .setContentText(context.getString(R.string.notif_saved_text))
            .setContentIntent(viewPendingIntent)
            .setAutoCancel(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, context.getString(R.string.notif_action_share), sharePendingIntent)
            .addAction(0, context.getString(R.string.notif_action_delete), deletePendingIntent)
            .build()

        if (canPostNotifications(context)) {
            manager(context).notify(NOTIF_ID_SAVED, notification)
        }
    }

    private fun canPostNotifications(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun immutableFlags(baseFlags: Int): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            baseFlags or PendingIntent.FLAG_IMMUTABLE
        } else {
            baseFlags
        }
    }
}
