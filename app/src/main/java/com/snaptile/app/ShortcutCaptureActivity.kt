package com.snaptile.app

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle

class ShortcutCaptureActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (intent?.action == Intent.ACTION_CREATE_SHORTCUT) {
            val launchIntent = Intent(this, ShortcutCaptureActivity::class.java).apply {
                action = ACTION_CAPTURE
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            @Suppress("DEPRECATION")
            val result = Intent().apply {
                putExtra(Intent.EXTRA_SHORTCUT_INTENT, launchIntent)
                putExtra(Intent.EXTRA_SHORTCUT_NAME, getString(R.string.shortcut_label))
                putExtra(
                    Intent.EXTRA_SHORTCUT_ICON_RESOURCE,
                    Intent.ShortcutIconResource.fromContext(this@ShortcutCaptureActivity, R.mipmap.ic_launcher)
                )
            }
            setResult(RESULT_OK, result)
            finishSilently()
            return
        }

        CaptureProxyActivity.launch(this, fromShade = false)
        finishSilently()
    }

    private fun finishSilently() {
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        const val ACTION_CAPTURE = "com.snaptile.app.ACTION_CAPTURE"
    }
}
