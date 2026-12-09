package com.snaptile.app

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi

@RequiresApi(Build.VERSION_CODES.N)
class SnapTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        val tile = qsTile ?: return
        tile.state = Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = getString(R.string.tile_subtitle)
        }
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) {
            unlockAndRun { performTileClick() }
        } else {
            performTileClick()
        }
    }

    private fun performTileClick() {
        val delayMs = Prefs.getShadeDelayMs(this)

        if (Prefs.isRootEnabled(this)) {
            RootHelper.captureFromTile(
                context = applicationContext,
                delayMs = delayMs,
                onFallbackCollapse = { collapseAndLaunchProxy(fromShade = true) }
            )
            return
        }

        val service = SnapAccessibilityService.instance

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && service != null) {
            service.captureNativeScreenshot(delayMs = delayMs, dismissShadeFirst = true)
            return
        }

        // On Android 9-11 with Accessibility, or Android 7-8 / MediaProjection fallback,
        // launching CaptureProxyActivity via startActivityAndCollapse collapses Quick Settings reliably.
        collapseAndLaunchProxy(fromShade = true)
    }

    private fun collapseAndLaunchProxy(fromShade: Boolean) {
        val intent = CaptureProxyActivity.createIntent(this, fromShade = fromShade)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                101,
                intent,
                NotificationHelper.immutableFlags(PendingIntent.FLAG_UPDATE_CURRENT)
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            startActivityAndCollapseLegacy(intent)
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun startActivityAndCollapseLegacy(intent: android.content.Intent) {
        startActivityAndCollapse(intent)
    }
}
