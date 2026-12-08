package com.kakshulabs.pogoquicky.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.switchmaterial.SwitchMaterial
import com.kakshulabs.pogoquicky.R
import com.kakshulabs.pogoquicky.data.QuickyPrefs
import com.kakshulabs.pogoquicky.service.QuickCatchAccessibilityService

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: QuickyPrefs

    private lateinit var tvOverallBadge: TextView
    private lateinit var tvDockStateSubtitle: TextView
    private lateinit var tvOverlayStatus: TextView
    private lateinit var tvAccessibilityStatus: TextView
    private lateinit var btnGrantOverlay: TextView
    private lateinit var btnGrantAccessibility: TextView
    private lateinit var btnAppInfo: TextView
    private lateinit var btnToggleDock: TextView
    private lateinit var btnResetCalibration: TextView
    private lateinit var btnPresetMinus: TextView
    private lateinit var btnPresetPlus: TextView
    private lateinit var tvPresetCount: TextView
    private lateinit var layoutSideloadTip: LinearLayout

    private lateinit var swOnlyInPogo: SwitchMaterial
    private lateinit var swAutoDismiss: SwitchMaterial
    private lateinit var swAutoRun: SwitchMaterial
    private lateinit var swContinuousAim: SwitchMaterial
    private lateinit var swHumanize: SwitchMaterial
    private lateinit var swClockwiseSpin: SwitchMaterial

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = QuickyPrefs(this)
        bindViews()
        bindListeners()
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun bindViews() {
        tvOverallBadge = findViewById(R.id.tvOverallBadge)
        tvDockStateSubtitle = findViewById(R.id.tvDockStateSubtitle)
        tvOverlayStatus = findViewById(R.id.tvOverlayStatus)
        tvAccessibilityStatus = findViewById(R.id.tvAccessibilityStatus)
        btnGrantOverlay = findViewById(R.id.btnGrantOverlay)
        btnGrantAccessibility = findViewById(R.id.btnGrantAccessibility)
        btnAppInfo = findViewById(R.id.btnAppInfo)
        btnToggleDock = findViewById(R.id.btnToggleDock)
        btnResetCalibration = findViewById(R.id.btnResetCalibration)
        btnPresetMinus = findViewById(R.id.btnPresetMinus)
        btnPresetPlus = findViewById(R.id.btnPresetPlus)
        tvPresetCount = findViewById(R.id.tvPresetCount)
        layoutSideloadTip = findViewById(R.id.layoutSideloadTip)

        swOnlyInPogo = findViewById(R.id.swOnlyInPogo)
        swAutoDismiss = findViewById(R.id.swAutoDismiss)
        swAutoRun = findViewById(R.id.swAutoRun)
        swContinuousAim = findViewById(R.id.swContinuousAim)
        swHumanize = findViewById(R.id.swHumanize)
        swClockwiseSpin = findViewById(R.id.swClockwiseSpin)
    }

    private fun bindListeners() {
        btnGrantOverlay.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        btnGrantAccessibility.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        btnAppInfo.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        btnToggleDock.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Grant 'Display Over Apps' first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val service = QuickCatchAccessibilityService.instance
            if (service == null) {
                Toast.makeText(this, "Enable PogoQuicky Accessibility Engine first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            prefs.dockEnabled = !prefs.dockEnabled
            service.syncDockVisibility()
            refreshUi()

            if (prefs.dockEnabled && prefs.onlyInPogo) {
                Toast.makeText(this, "Dock armed — appears automatically in Pokémon GO", Toast.LENGTH_SHORT).show()
            }
        }

        swOnlyInPogo.setOnCheckedChangeListener { _, isChecked ->
            prefs.onlyInPogo = isChecked
            QuickCatchAccessibilityService.instance?.syncDockVisibility()
            refreshDockBanner()
        }

        swAutoDismiss.setOnCheckedChangeListener { _, isChecked ->
            prefs.autoDismissTray = isChecked
        }

        swAutoRun.setOnCheckedChangeListener { _, isChecked ->
            prefs.autoRunAfterThrow = isChecked
        }

        swContinuousAim.setOnCheckedChangeListener { _, isChecked ->
            prefs.continuousAim = isChecked
        }

        swHumanize.setOnCheckedChangeListener { _, isChecked ->
            prefs.humanize = isChecked
        }

        swClockwiseSpin.setOnCheckedChangeListener { _, isChecked ->
            prefs.clockwiseSpin = isChecked
        }

        btnResetCalibration.setOnClickListener {
            prefs.resetCalibrationAndPresets()
            QuickCatchAccessibilityService.instance?.refreshDockPresets()
            Toast.makeText(this, "Calibration & custom presets reset", Toast.LENGTH_SHORT).show()
        }

        btnPresetMinus.setOnClickListener {
            if (prefs.presetCount > com.kakshulabs.pogoquicky.gesture.ThrowPreset.MIN_SLOTS) {
                prefs.presetCount = prefs.presetCount - 1
                tvPresetCount.text = prefs.presetCount.toString()
                QuickCatchAccessibilityService.instance?.refreshDockPresets()
            }
        }

        btnPresetPlus.setOnClickListener {
            if (prefs.presetCount < com.kakshulabs.pogoquicky.gesture.ThrowPreset.MAX_SLOTS) {
                prefs.presetCount = prefs.presetCount + 1
                tvPresetCount.text = prefs.presetCount.toString()
                QuickCatchAccessibilityService.instance?.refreshDockPresets()
            }
        }
    }

    private fun refreshUi() {
        val overlayGranted = Settings.canDrawOverlays(this)
        val serviceRunning = QuickCatchAccessibilityService.instance != null
        val allReady = overlayGranted && serviceRunning

        // Overall status badge
        if (allReady) {
            tvOverallBadge.text = if (prefs.dockEnabled) "● ACTIVE" else "● READY"
            tvOverallBadge.setTextColor(ContextCompat.getColor(this, R.color.accent_green))
            tvOverallBadge.setBackgroundResource(R.drawable.bg_badge_green)
        } else {
            tvOverallBadge.text = "● SETUP"
            tvOverallBadge.setTextColor(ContextCompat.getColor(this, R.color.accent_amber))
            tvOverallBadge.setBackgroundResource(R.drawable.bg_badge_amber)
        }

        // Overlay permission row
        tvOverlayStatus.text = if (overlayGranted) "Granted ✓" else "Permission required"
        tvOverlayStatus.setTextColor(
            ContextCompat.getColor(this, if (overlayGranted) R.color.accent_green else R.color.accent_amber)
        )
        btnGrantOverlay.text = if (overlayGranted) "Done" else "Grant"
        btnGrantOverlay.setTextColor(
            ContextCompat.getColor(this, if (overlayGranted) R.color.accent_green else R.color.text_primary)
        )

        // Accessibility permission row
        tvAccessibilityStatus.text = if (serviceRunning) "Active ✓" else "Not enabled"
        tvAccessibilityStatus.setTextColor(
            ContextCompat.getColor(this, if (serviceRunning) R.color.accent_green else R.color.accent_amber)
        )
        btnGrantAccessibility.text = if (serviceRunning) "Settings" else "Enable"
        btnGrantAccessibility.setTextColor(
            ContextCompat.getColor(this, if (serviceRunning) R.color.accent_green else R.color.text_primary)
        )

        // Hide Android 13-15 sideload hint once Accessibility is already active
        layoutSideloadTip.visibility = if (serviceRunning) View.GONE else View.VISIBLE

        tvPresetCount.text = prefs.presetCount.toString()
        swOnlyInPogo.isChecked = prefs.onlyInPogo
        swAutoDismiss.isChecked = prefs.autoDismissTray
        swAutoRun.isChecked = prefs.autoRunAfterThrow
        swContinuousAim.isChecked = prefs.continuousAim
        swHumanize.isChecked = prefs.humanize
        swClockwiseSpin.isChecked = prefs.clockwiseSpin

        refreshDockBanner()
    }

    private fun refreshDockBanner() {
        val overlayGranted = Settings.canDrawOverlays(this)
        val serviceRunning = QuickCatchAccessibilityService.instance != null
        val allReady = overlayGranted && serviceRunning

        if (prefs.dockEnabled && allReady) {
            btnToggleDock.text = "Stop Floating Dock"
            btnToggleDock.setBackgroundResource(R.drawable.bg_cta_stop)
            btnToggleDock.setTextColor(ContextCompat.getColor(this, R.color.accent_red))
            tvDockStateSubtitle.text = if (prefs.onlyInPogo) {
                "Armed — auto-shows inside Pokémon GO"
            } else {
                "Floating dock is live on screen"
            }
        } else {
            btnToggleDock.text = "Launch Floating Dock"
            btnToggleDock.setBackgroundResource(R.drawable.bg_btn_accent)
            btnToggleDock.setTextColor(ContextCompat.getColor(this, R.color.bg_dark))
            tvDockStateSubtitle.text = if (allReady) {
                "Ready to launch over Pokémon GO"
            } else {
                "Complete permissions below to start"
            }
        }
    }
}
