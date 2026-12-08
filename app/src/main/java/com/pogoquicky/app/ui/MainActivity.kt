package com.pogoquicky.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.switchmaterial.SwitchMaterial
import com.pogoquicky.app.R
import com.pogoquicky.app.data.QuickyPrefs
import com.pogoquicky.app.service.QuickCatchAccessibilityService

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: QuickyPrefs

    private lateinit var tvOverlayStatus: TextView
    private lateinit var tvAccessibilityStatus: TextView
    private lateinit var btnGrantOverlay: Button
    private lateinit var btnGrantAccessibility: Button
    private lateinit var btnAppInfo: Button
    private lateinit var btnToggleDock: Button
    private lateinit var btnResetCalibration: Button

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
        tvOverlayStatus = findViewById(R.id.tvOverlayStatus)
        tvAccessibilityStatus = findViewById(R.id.tvAccessibilityStatus)
        btnGrantOverlay = findViewById(R.id.btnGrantOverlay)
        btnGrantAccessibility = findViewById(R.id.btnGrantAccessibility)
        btnAppInfo = findViewById(R.id.btnAppInfo)
        btnToggleDock = findViewById(R.id.btnToggleDock)
        btnResetCalibration = findViewById(R.id.btnResetCalibration)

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
                Toast.makeText(this, "Grant 'Display over other apps' first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val service = QuickCatchAccessibilityService.instance
            if (service == null) {
                Toast.makeText(this, "Enable PogoQuicky Accessibility Service first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            prefs.dockEnabled = !prefs.dockEnabled
            service.syncDockVisibility()
            refreshUi()

            if (prefs.dockEnabled && prefs.onlyInPogo) {
                Toast.makeText(this, "Dock armed — it will appear when you open Pokémon GO", Toast.LENGTH_SHORT).show()
            }
        }

        swOnlyInPogo.setOnCheckedChangeListener { _, isChecked ->
            prefs.onlyInPogo = isChecked
            QuickCatchAccessibilityService.instance?.syncDockVisibility()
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
            Toast.makeText(this, "Calibration & custom presets reset to defaults", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshUi() {
        val overlayGranted = Settings.canDrawOverlays(this)
        val serviceRunning = QuickCatchAccessibilityService.instance != null

        tvOverlayStatus.text = if (overlayGranted) "Granted ✓" else "Not granted"
        tvOverlayStatus.setTextColor(
            ContextCompat.getColor(this, if (overlayGranted) R.color.accent_green else R.color.accent_amber)
        )
        btnGrantOverlay.text = if (overlayGranted) "Done" else "Grant"

        tvAccessibilityStatus.text = if (serviceRunning) "Enabled ✓" else "Not enabled"
        tvAccessibilityStatus.setTextColor(
            ContextCompat.getColor(this, if (serviceRunning) R.color.accent_green else R.color.accent_amber)
        )
        btnGrantAccessibility.text = if (serviceRunning) "Settings" else "Enable"

        swOnlyInPogo.isChecked = prefs.onlyInPogo
        swAutoDismiss.isChecked = prefs.autoDismissTray
        swAutoRun.isChecked = prefs.autoRunAfterThrow
        swContinuousAim.isChecked = prefs.continuousAim
        swHumanize.isChecked = prefs.humanize
        swClockwiseSpin.isChecked = prefs.clockwiseSpin

        btnToggleDock.text = if (prefs.dockEnabled) "Hide Floating Dock" else "Show Floating Dock"
    }
}
