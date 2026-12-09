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
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.material.switchmaterial.SwitchMaterial
import com.kakshulabs.pogoquicky.R
import com.kakshulabs.pogoquicky.data.QuickyPrefs
import com.kakshulabs.pogoquicky.service.QuickCatchAccessibilityService

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: QuickyPrefs

    private lateinit var contentContainer: LinearLayout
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
    private lateinit var btnThemeLight: TextView
    private lateinit var btnThemeDark: TextView
    private lateinit var layoutSideloadTip: LinearLayout

    private lateinit var swOnlyInPogo: SwitchMaterial
    private lateinit var swAutoDismiss: SwitchMaterial
    private lateinit var swAutoRun: SwitchMaterial
    private lateinit var swContinuousAim: SwitchMaterial
    private lateinit var swHumanize: SwitchMaterial
    private lateinit var swClockwiseSpin: SwitchMaterial

    override fun onCreate(savedInstanceState: Bundle?) {
        prefs = QuickyPrefs(this)
        val targetMode = if (prefs.darkMode) {
            AppCompatDelegate.MODE_NIGHT_YES
        } else {
            AppCompatDelegate.MODE_NIGHT_NO
        }
        if (AppCompatDelegate.getDefaultNightMode() != targetMode) {
            AppCompatDelegate.setDefaultNightMode(targetMode)
        }

        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)

        configureSystemBars()
        bindViews()
        applyWindowInsets()
        bindListeners()
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    private fun configureSystemBars() {
        val isLight = !prefs.darkMode
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = isLight
        controller.isAppearanceLightNavigationBars = isLight
    }

    private fun applyWindowInsets() {
        val baseLeft = contentContainer.paddingLeft
        val baseTop = contentContainer.paddingTop
        val baseRight = contentContainer.paddingRight
        val baseBottom = contentContainer.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(contentContainer) { v, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(
                baseLeft + insets.left,
                baseTop + insets.top,
                baseRight + insets.right,
                baseBottom + insets.bottom
            )
            windowInsets
        }
        ViewCompat.requestApplyInsets(contentContainer)
    }

    private fun bindViews() {
        contentContainer = findViewById(R.id.contentContainer)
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
        btnThemeLight = findViewById(R.id.btnThemeLight)
        btnThemeDark = findViewById(R.id.btnThemeDark)
        layoutSideloadTip = findViewById(R.id.layoutSideloadTip)

        swOnlyInPogo = findViewById(R.id.swOnlyInPogo)
        swAutoDismiss = findViewById(R.id.swAutoDismiss)
        swAutoRun = findViewById(R.id.swAutoRun)
        swContinuousAim = findViewById(R.id.swContinuousAim)
        swHumanize = findViewById(R.id.swHumanize)
        swClockwiseSpin = findViewById(R.id.swClockwiseSpin)
    }

    private fun bindListeners() {
        btnThemeLight.setOnClickListener {
            if (prefs.darkMode) {
                prefs.darkMode = false
                QuickCatchAccessibilityService.instance?.refreshDockTheme()
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            }
        }

        btnThemeDark.setOnClickListener {
            if (!prefs.darkMode) {
                prefs.darkMode = true
                QuickCatchAccessibilityService.instance?.refreshDockTheme()
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            }
        }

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

        refreshThemeSelector()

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

    private fun refreshThemeSelector() {
        val isDark = prefs.darkMode
        if (isDark) {
            btnThemeDark.setBackgroundResource(R.drawable.bg_segment_selected)
            btnThemeDark.setTextColor(ContextCompat.getColor(this, R.color.on_accent_primary))
            btnThemeLight.background = null
            btnThemeLight.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        } else {
            btnThemeLight.setBackgroundResource(R.drawable.bg_segment_selected)
            btnThemeLight.setTextColor(ContextCompat.getColor(this, R.color.on_accent_primary))
            btnThemeDark.background = null
            btnThemeDark.setTextColor(ContextCompat.getColor(this, R.color.text_secondary))
        }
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
            btnToggleDock.setTextColor(ContextCompat.getColor(this, R.color.on_accent_primary))
            tvDockStateSubtitle.text = if (allReady) {
                "Ready to launch over Pokémon GO"
            } else {
                "Complete permissions below to start"
            }
        }
    }
}
