package com.snaptile.app

import android.content.Context

object Prefs {
    private const val PREF_NAME = "snaptile_prefs"
    private const val KEY_DELAY_MS = "shade_delay_ms"
    private const val KEY_NOTIF_TRIGGER = "notif_trigger_enabled"
    const val DEFAULT_DELAY_MS = 350L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getShadeDelayMs(context: Context): Long =
        prefs(context).getLong(KEY_DELAY_MS, DEFAULT_DELAY_MS)

    fun setShadeDelayMs(context: Context, delayMs: Long) {
        prefs(context).edit().putLong(KEY_DELAY_MS, delayMs).apply()
    }

    fun isNotifTriggerEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_NOTIF_TRIGGER, false)

    fun setNotifTriggerEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_NOTIF_TRIGGER, enabled).apply()
    }
}
