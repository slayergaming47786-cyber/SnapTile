package com.snaptile.app

import android.Manifest
import android.app.Activity
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

class MainActivity : Activity() {

    private lateinit var tvStatusBadge: TextView
    private lateinit var btnAddTile: Button
    private lateinit var tvQsManualHint: TextView
    private lateinit var btnEnableAccessibility: Button
    private lateinit var btnAppInfo: Button
    private lateinit var tvRestrictedHint: TextView
    private lateinit var switchRootMode: Switch
    private lateinit var layoutRootMethods: LinearLayout
    private lateinit var rgRootMethod: RadioGroup
    private lateinit var rbRootKeyevent: RadioButton
    private lateinit var rbRootScreencap: RadioButton
    private lateinit var switchProtectRecording: Switch
    private lateinit var switchHaptic: Switch
    private lateinit var switchSilentCapture: Switch
    private lateinit var rgFormat: RadioGroup
    private lateinit var rbFormatPng: RadioButton
    private lateinit var rbFormatJpeg: RadioButton
    private lateinit var rbFormatWebp: RadioButton
    private lateinit var switchNotifTrigger: Switch
    private lateinit var btnAddShortcut: Button
    private lateinit var btnTestCapture: Button
    private lateinit var rgDelay: RadioGroup
    private lateinit var rbDelayFast: RadioButton
    private lateinit var rbDelayNormal: RadioButton
    private lateinit var rbDelaySlow: RadioButton
    private var syncingSwitch = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvStatusBadge = findViewById(R.id.tv_status_badge)
        btnAddTile = findViewById(R.id.btn_add_tile)
        tvQsManualHint = findViewById(R.id.tv_qs_manual_hint)
        btnEnableAccessibility = findViewById(R.id.btn_enable_accessibility)
        btnAppInfo = findViewById(R.id.btn_app_info)
        tvRestrictedHint = findViewById(R.id.tv_restricted_hint)
        switchRootMode = findViewById(R.id.switch_root_mode)
        layoutRootMethods = findViewById(R.id.layout_root_methods)
        rgRootMethod = findViewById(R.id.rg_root_method)
        rbRootKeyevent = findViewById(R.id.rb_root_keyevent)
        rbRootScreencap = findViewById(R.id.rb_root_screencap)
        switchProtectRecording = findViewById(R.id.switch_protect_recording)
        switchHaptic = findViewById(R.id.switch_haptic)
        switchSilentCapture = findViewById(R.id.switch_silent_capture)
        rgFormat = findViewById(R.id.rg_format)
        rbFormatPng = findViewById(R.id.rb_format_png)
        rbFormatJpeg = findViewById(R.id.rb_format_jpeg)
        rbFormatWebp = findViewById(R.id.rb_format_webp)
        switchNotifTrigger = findViewById(R.id.switch_notif_trigger)
        btnAddShortcut = findViewById(R.id.btn_add_shortcut)
        btnTestCapture = findViewById(R.id.btn_test_capture)
        rgDelay = findViewById(R.id.rg_delay)
        rbDelayFast = findViewById(R.id.rb_delay_fast)
        rbDelayNormal = findViewById(R.id.rb_delay_normal)
        rbDelaySlow = findViewById(R.id.rb_delay_slow)

        setupListeners()
        bindSelections()
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun setupListeners() {
        btnAddTile.setOnClickListener { requestAddQuickSettingsTile() }

        btnEnableAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        btnAppInfo.setOnClickListener {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
            startActivity(intent)
        }

        switchRootMode.setOnCheckedChangeListener { _, isChecked ->
            if (syncingSwitch) return@setOnCheckedChangeListener
            if (isChecked) {
                switchRootMode.isEnabled = false
                RootHelper.requestRootAccess { granted ->
                    switchRootMode.isEnabled = true
                    if (granted) {
                        Prefs.setRootEnabled(this, true)
                        Toast.makeText(this, R.string.toast_root_granted, Toast.LENGTH_SHORT).show()
                        if (Prefs.getRootMethod(this) == Prefs.ROOT_METHOD_SCREENCAP) {
                            ensureLegacyStoragePermission()
                        }
                    } else {
                        Prefs.setRootEnabled(this, false)
                        syncSwitch(switchRootMode, false)
                        Toast.makeText(this, R.string.toast_root_denied, Toast.LENGTH_SHORT).show()
                    }
                    refreshUi()
                }
            } else {
                Prefs.setRootEnabled(this, false)
                refreshUi()
            }
        }

        rgRootMethod.setOnCheckedChangeListener { _, checkedId ->
            if (syncingSwitch) return@setOnCheckedChangeListener
            val method = if (checkedId == R.id.rb_root_screencap) {
                Prefs.ROOT_METHOD_SCREENCAP
            } else {
                Prefs.ROOT_METHOD_KEYEVENT
            }
            Prefs.setRootMethod(this, method)
            if (method == Prefs.ROOT_METHOD_SCREENCAP) {
                ensureLegacyStoragePermission()
            }
        }

        switchProtectRecording.setOnCheckedChangeListener { _, isChecked ->
            if (syncingSwitch) return@setOnCheckedChangeListener
            Prefs.setProtectRecordingEnabled(this, isChecked)
        }

        switchHaptic.setOnCheckedChangeListener { _, isChecked ->
            if (syncingSwitch) return@setOnCheckedChangeListener
            Prefs.setHapticEnabled(this, isChecked)
        }

        switchSilentCapture.setOnCheckedChangeListener { _, isChecked ->
            if (syncingSwitch) return@setOnCheckedChangeListener
            Prefs.setSilentCaptureEnabled(this, isChecked)
        }

        rgFormat.setOnCheckedChangeListener { _, checkedId ->
            if (syncingSwitch) return@setOnCheckedChangeListener
            val format = when (checkedId) {
                R.id.rb_format_jpeg -> Prefs.FORMAT_JPEG
                R.id.rb_format_webp -> Prefs.FORMAT_WEBP
                else -> Prefs.FORMAT_PNG
            }
            Prefs.setImageFormat(this, format)
        }

        switchNotifTrigger.setOnCheckedChangeListener { _, isChecked ->
            if (syncingSwitch) return@setOnCheckedChangeListener
            Prefs.setNotifTriggerEnabled(this, isChecked)
            if (isChecked) {
                ensureNotificationPermissionAndShow()
            } else {
                NotificationHelper.hideTriggerNotification(this)
            }
        }

        btnAddShortcut.setOnClickListener { requestHomeShortcut() }

        btnTestCapture.setOnClickListener {
            CaptureProxyActivity.launch(this, fromShade = false)
        }

        rgDelay.setOnCheckedChangeListener { _, checkedId ->
            if (syncingSwitch) return@setOnCheckedChangeListener
            val delay = when (checkedId) {
                R.id.rb_delay_fast -> 200L
                R.id.rb_delay_slow -> 550L
                else -> 350L
            }
            Prefs.setShadeDelayMs(this, delay)
        }
    }

    private fun bindSelections() {
        syncingSwitch = true
        when (Prefs.getShadeDelayMs(this)) {
            200L -> rbDelayFast.isChecked = true
            550L -> rbDelaySlow.isChecked = true
            else -> rbDelayNormal.isChecked = true
        }
        if (Prefs.getRootMethod(this) == Prefs.ROOT_METHOD_SCREENCAP) {
            rbRootScreencap.isChecked = true
        } else {
            rbRootKeyevent.isChecked = true
        }
        when (Prefs.getImageFormat(this)) {
            Prefs.FORMAT_JPEG -> rbFormatJpeg.isChecked = true
            Prefs.FORMAT_WEBP -> rbFormatWebp.isChecked = true
            else -> rbFormatPng.isChecked = true
        }
        syncingSwitch = false
    }

    private fun refreshUi() {
        val sdk = Build.VERSION.SDK_INT
        val rootEnabled = Prefs.isRootEnabled(this)

        if (sdk >= Build.VERSION_CODES.N) {
            btnAddTile.visibility = View.VISIBLE
            tvQsManualHint.visibility =
                if (sdk < Build.VERSION_CODES.TIRAMISU) View.VISIBLE else View.GONE
        } else {
            btnAddTile.visibility = View.GONE
            tvQsManualHint.visibility = View.GONE
        }

        syncSwitch(switchRootMode, rootEnabled)
        layoutRootMethods.visibility = if (rootEnabled) View.VISIBLE else View.GONE

        syncSwitch(switchProtectRecording, Prefs.isProtectRecordingEnabled(this))
        syncSwitch(switchHaptic, Prefs.isHapticEnabled(this))
        syncSwitch(switchSilentCapture, Prefs.isSilentCaptureEnabled(this))

        if (rootEnabled) {
            tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_ok)
            tvStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.snaptile_badge_ok_fg))
            tvStatusBadge.setText(R.string.status_root_on)
            btnEnableAccessibility.visibility = View.GONE
            btnAppInfo.visibility = View.GONE
            tvRestrictedHint.visibility = View.GONE
        } else if (sdk >= Build.VERSION_CODES.P) {
            val a11yActive =
                SnapAccessibilityService.isRunning() || SnapAccessibilityService.isEnabledInSettings(this)
            if (a11yActive) {
                tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_ok)
                tvStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.snaptile_badge_ok_fg))
                tvStatusBadge.setText(R.string.status_native_on)
                btnEnableAccessibility.visibility = View.GONE
                btnAppInfo.visibility = View.GONE
                tvRestrictedHint.visibility = View.GONE
            } else {
                tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_warn)
                tvStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.snaptile_badge_warn_fg))
                tvStatusBadge.setText(R.string.status_native_off)
                btnEnableAccessibility.visibility = View.VISIBLE
                val showRestrictedHelp = sdk >= Build.VERSION_CODES.TIRAMISU
                btnAppInfo.visibility = if (showRestrictedHelp) View.VISIBLE else View.GONE
                tvRestrictedHint.visibility = if (showRestrictedHelp) View.VISIBLE else View.GONE
            }
        } else {
            tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_ok)
            tvStatusBadge.setTextColor(ContextCompat.getColor(this, R.color.snaptile_badge_ok_fg))
            tvStatusBadge.text = getString(R.string.status_legacy, Build.VERSION.RELEASE)
            btnEnableAccessibility.visibility = View.GONE
            btnAppInfo.visibility = View.GONE
            tvRestrictedHint.visibility = View.GONE
        }

        val notifEnabled = Prefs.isNotifTriggerEnabled(this)
        syncSwitch(switchNotifTrigger, notifEnabled)
        if (notifEnabled) {
            NotificationHelper.showTriggerNotification(this)
        }
    }

    private fun syncSwitch(target: Switch, checked: Boolean) {
        if (target.isChecked != checked) {
            syncingSwitch = true
            target.isChecked = checked
            syncingSwitch = false
        }
    }

    private fun requestAddQuickSettingsTile() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sbm = getSystemService(StatusBarManager::class.java)
            if (sbm != null) {
                sbm.requestAddTileService(
                    ComponentName(this, SnapTileService::class.java),
                    getString(R.string.tile_label),
                    Icon.createWithResource(this, R.drawable.ic_tile_screenshot),
                    mainExecutor
                ) { resultCode ->
                    val msg = when (resultCode) {
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED ->
                            R.string.toast_tile_added
                        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED ->
                            R.string.toast_tile_already_added
                        else -> 0
                    }
                    if (msg != 0) {
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                    }
                }
                return
            }
        }
        tvQsManualHint.visibility = View.VISIBLE
        Toast.makeText(this, R.string.qs_manual_hint, Toast.LENGTH_LONG).show()
    }

    private fun ensureLegacyStoragePermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                REQ_STORAGE
            )
        }
    }

    private fun ensureNotificationPermissionAndShow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                REQ_NOTIFICATIONS
            )
            return
        }
        NotificationHelper.showTriggerNotification(this)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_NOTIFICATIONS) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                NotificationHelper.showTriggerNotification(this)
            } else {
                Prefs.setNotifTriggerEnabled(this, false)
                syncSwitch(switchNotifTrigger, false)
            }
        } else if (requestCode == REQ_STORAGE) {
            if (grantResults.isEmpty() || grantResults[0] != PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, R.string.toast_storage_denied, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun requestHomeShortcut() {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
            Toast.makeText(this, R.string.toast_shortcut_unsupported, Toast.LENGTH_LONG).show()
            return
        }

        val captureIntent = Intent(this, ShortcutCaptureActivity::class.java).apply {
            action = ShortcutCaptureActivity.ACTION_CAPTURE
        }

        val shortcut = ShortcutInfoCompat.Builder(this, "snaptile_capture")
            .setShortLabel(getString(R.string.shortcut_label))
            .setLongLabel(getString(R.string.shortcut_label))
            .setIcon(IconCompat.createWithResource(this, R.mipmap.ic_launcher))
            .setIntent(captureIntent)
            .build()

        val requested = ShortcutManagerCompat.requestPinShortcut(this, shortcut, null)
        if (requested) {
            Toast.makeText(this, R.string.toast_shortcut_requested, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, R.string.toast_shortcut_unsupported, Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        private const val REQ_NOTIFICATIONS = 3001
        private const val REQ_STORAGE = 3002
    }
}
