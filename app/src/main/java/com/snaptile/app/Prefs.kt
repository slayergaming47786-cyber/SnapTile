package com.snaptile.app

import android.content.Context
import android.os.Build

object Prefs {
    private const val PREF_NAME = "snaptile_prefs"
    private const val KEY_DELAY_MS = "shade_delay_ms"
    private const val KEY_NOTIF_TRIGGER = "notif_trigger_enabled"
    private const val KEY_ROOT_ENABLED = "root_enabled"
    private const val KEY_ROOT_METHOD = "root_method"
    private const val KEY_IMAGE_FORMAT = "image_format"
    private const val KEY_HAPTIC_ENABLED = "haptic_enabled"
    private const val KEY_SILENT_CAPTURE = "silent_capture"
    private const val KEY_PROTECT_RECORDING = "protect_recording"

    const val DEFAULT_DELAY_MS = 350L
    const val ROOT_METHOD_KEYEVENT = "keyevent"
    const val ROOT_METHOD_SCREENCAP = "screencap"

    const val FORMAT_PNG = "png"
    const val FORMAT_JPEG = "jpeg"
    const val FORMAT_WEBP = "webp"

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

    fun isRootEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ROOT_ENABLED, false)

    fun setRootEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ROOT_ENABLED, enabled).apply()
    }

    fun getRootMethod(context: Context): String =
        prefs(context).getString(KEY_ROOT_METHOD, ROOT_METHOD_KEYEVENT) ?: ROOT_METHOD_KEYEVENT

    fun setRootMethod(context: Context, method: String) {
        prefs(context).edit().putString(KEY_ROOT_METHOD, method).apply()
    }

    fun getImageFormat(context: Context): String =
        prefs(context).getString(KEY_IMAGE_FORMAT, FORMAT_PNG) ?: FORMAT_PNG

    fun setImageFormat(context: Context, format: String) {
        prefs(context).edit().putString(KEY_IMAGE_FORMAT, format).apply()
    }

    fun isHapticEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_HAPTIC_ENABLED, true)

    fun setHapticEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_HAPTIC_ENABLED, enabled).apply()
    }

    fun isSilentCaptureEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_SILENT_CAPTURE, false)

    fun setSilentCaptureEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_SILENT_CAPTURE, enabled).apply()
    }

    fun isProtectRecordingEnabled(context: Context): Boolean {
        val defaultOn = Build.VERSION.SDK_INT < Build.VERSION_CODES.P
        return prefs(context).getBoolean(KEY_PROTECT_RECORDING, defaultOn)
    }

    fun setProtectRecordingEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PROTECT_RECORDING, enabled).apply()
    }
}
