package com.pogoquicky.app.ui

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.widget.NestedScrollView
import com.google.android.material.button.MaterialButton
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.pogoquicky.app.R
import com.pogoquicky.app.data.QuickyPrefs
import com.pogoquicky.app.gesture.ThrowPreset
import com.pogoquicky.app.service.QuickCatchAccessibilityService
import com.pogoquicky.app.ui.kit.Haptics
import com.pogoquicky.app.ui.kit.Motion
import com.pogoquicky.app.ui.kit.PqRow
import com.pogoquicky.app.ui.kit.SegmentedControl
import com.pogoquicky.app.ui.kit.attachPressScale
import com.pogoquicky.app.ui.kit.shakeHorizontal
import com.pogoquicky.app.ui.kit.slideNumericText

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: QuickyPrefs
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var rootScroll: NestedScrollView
    private lateinit var contentContainer: LinearLayout
    private lateinit var compactBar: LinearLayout

    private lateinit var vStatusDot: View
    private lateinit var vCompactStatusDot: View
    private lateinit var tvOverallBadge: TextView

    private lateinit var tvHeroTitle: TextView
    private lateinit var tvDockStateSubtitle: TextView
    private lateinit var chipContainer: LinearLayout
    private lateinit var btnToggleDock: MaterialButton

    private lateinit var tvPermCount: TextView
    private lateinit var rowOverlay: PqRow
    private lateinit var rowAccessibility: PqRow
    private lateinit var btnGrantOverlay: MaterialButton
    private lateinit var btnGrantAccessibility: MaterialButton
    private lateinit var overlayGrantedTrail: LinearLayout
    private lateinit var accessibilityGrantedTrail: LinearLayout

    private lateinit var layoutSideloadTip: LinearLayout
    private lateinit var btnToggleSideloadTip: LinearLayout
    private lateinit var ivSideloadChevron: ImageView
    private lateinit var sideloadStepsBody: LinearLayout
    private lateinit var btnAppInfo: LinearLayout
    private lateinit var tvPermissionTrustNote: TextView

    private lateinit var stepperContainer: LinearLayout
    private lateinit var btnPresetMinus: View
    private lateinit var btnPresetPlus: View
    private lateinit var ivPresetMinus: ImageView
    private lateinit var ivPresetPlus: ImageView
    private lateinit var tvPresetCount: TextView

    private lateinit var swOnlyInPogo: SwitchCompat
    private lateinit var swAutoDismiss: SwitchCompat
    private lateinit var swAutoRun: SwitchCompat
    private lateinit var swContinuousAim: SwitchCompat
    private lateinit var swHumanize: SwitchCompat
    private lateinit var swClockwiseSpin: SwitchCompat

    private lateinit var themeSegment: SegmentedControl
    private lateinit var rowGuideToggle: PqRow
    private lateinit var ivGuideChevron: ImageView
    private lateinit var guideBody: LinearLayout
    private lateinit var btnResetCalibration: PqRow
    private lateinit var rowReportBug: PqRow
    private lateinit var rowCheckUpdates: PqRow
    private lateinit var tvFooterVersion: TextView

    private var statusPulseAnimator: ObjectAnimator? = null
    private var openedAccessibilitySettings = false
    private var sideloadExpanded = false
    private var guideExpanded = true
    private var isBindingSwitches = false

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
        setupThemeSegment()
        setupGuideInitialState()
        setupFooterVersion()
        bindListeners()

        if (savedInstanceState == null) {
            runColdEntranceStagger()
            maybeShowFirstLaunchDialog()
        }
    }

    override fun onResume() {
        super.onResume()
        if (openedAccessibilitySettings && QuickCatchAccessibilityService.instance == null && !sideloadExpanded) {
            setSideloadExpanded(true, animate = true)
        }
        openedAccessibilitySettings = false
        refreshUi()
    }

    override fun onPause() {
        super.onPause()
        stopStatusPulse()
    }

    override fun onDestroy() {
        stopStatusPulse()
        mainHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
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
            compactBar.setPadding(insets.left, insets.top, insets.right, 0)
            windowInsets
        }
        ViewCompat.requestApplyInsets(contentContainer)
    }

    private fun bindViews() {
        rootScroll = findViewById(R.id.rootScroll)
        contentContainer = findViewById(R.id.contentContainer)
        compactBar = findViewById(R.id.compactBar)

        vStatusDot = findViewById(R.id.vStatusDot)
        vCompactStatusDot = findViewById(R.id.vCompactStatusDot)
        tvOverallBadge = findViewById(R.id.tvOverallBadge)

        tvHeroTitle = findViewById(R.id.tvHeroTitle)
        tvDockStateSubtitle = findViewById(R.id.tvDockStateSubtitle)
        chipContainer = findViewById(R.id.chipContainer)
        btnToggleDock = findViewById(R.id.btnToggleDock)

        tvPermCount = findViewById(R.id.tvPermCount)
        rowOverlay = findViewById(R.id.rowOverlay)
        rowAccessibility = findViewById(R.id.rowAccessibility)
        btnGrantOverlay = findViewById(R.id.btnGrantOverlay)
        btnGrantAccessibility = findViewById(R.id.btnGrantAccessibility)
        overlayGrantedTrail = findViewById(R.id.overlayGrantedTrail)
        accessibilityGrantedTrail = findViewById(R.id.accessibilityGrantedTrail)

        layoutSideloadTip = findViewById(R.id.layoutSideloadTip)
        btnToggleSideloadTip = findViewById(R.id.btnToggleSideloadTip)
        ivSideloadChevron = findViewById(R.id.ivSideloadChevron)
        sideloadStepsBody = findViewById(R.id.sideloadStepsBody)
        btnAppInfo = findViewById(R.id.btnAppInfo)
        tvPermissionTrustNote = findViewById(R.id.tvPermissionTrustNote)

        stepperContainer = findViewById(R.id.stepperContainer)
        btnPresetMinus = findViewById(R.id.btnPresetMinus)
        btnPresetPlus = findViewById(R.id.btnPresetPlus)
        ivPresetMinus = findViewById(R.id.ivPresetMinus)
        ivPresetPlus = findViewById(R.id.ivPresetPlus)
        tvPresetCount = findViewById(R.id.tvPresetCount)

        swOnlyInPogo = findViewById(R.id.swOnlyInPogo)
        swAutoDismiss = findViewById(R.id.swAutoDismiss)
        swAutoRun = findViewById(R.id.swAutoRun)
        swContinuousAim = findViewById(R.id.swContinuousAim)
        swHumanize = findViewById(R.id.swHumanize)
        swClockwiseSpin = findViewById(R.id.swClockwiseSpin)

        themeSegment = findViewById(R.id.themeSegment)
        rowGuideToggle = findViewById(R.id.rowGuideToggle)
        ivGuideChevron = findViewById(R.id.ivGuideChevron)
        guideBody = findViewById(R.id.guideBody)
        btnResetCalibration = findViewById(R.id.btnResetCalibration)
        rowReportBug = findViewById(R.id.rowReportBug)
        rowCheckUpdates = findViewById(R.id.rowCheckUpdates)
        tvFooterVersion = findViewById(R.id.tvFooterVersion)

        // Tactile press-scale on buttons & stepper
        btnToggleDock.attachPressScale(0.97f)
        btnGrantOverlay.attachPressScale(0.95f)
        btnGrantAccessibility.attachPressScale(0.95f)
        btnPresetMinus.attachPressScale(0.92f)
        btnPresetPlus.attachPressScale(0.92f)
    }

    private fun setupThemeSegment() {
        themeSegment.setOptions(
            items = listOf(
                SegmentedControl.Option("light", "Light", R.drawable.ic_sun),
                SegmentedControl.Option("dark", "Dark", R.drawable.ic_moon)
            ),
            initialIndex = if (prefs.darkMode) 1 else 0
        ) { idx, _ ->
            val wantDark = idx == 1
            if (prefs.darkMode != wantDark) {
                prefs.darkMode = wantDark
                QuickCatchAccessibilityService.instance?.refreshDockTheme()
                // Let the sliding thumb finish before recreating Activity
                mainHandler.postDelayed({
                    AppCompatDelegate.setDefaultNightMode(
                        if (wantDark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
                    )
                }, 240L)
            }
        }
    }

    private fun setupGuideInitialState() {
        guideExpanded = prefs.guideExpanded ?: false
        setGuideExpanded(guideExpanded, animate = false)
    }

    private fun setupFooterVersion() {
        val versionName = runCatching {
            packageManager.getPackageInfo(packageName, 0).versionName
        }.getOrNull() ?: "1.3.0"
        tvFooterVersion.text = "v$versionName · 100% Offline"
    }

    private fun bindListeners() {
        val density = resources.displayMetrics.density
        val startThresholdPx = 24f * density
        val fadeRangePx = 40f * density
        rootScroll.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            val a = ((scrollY - startThresholdPx) / fadeRangePx).coerceIn(0f, 1f)
            compactBar.alpha = a
        }

        val openOverlaySettings = {
            Haptics.tick(rowOverlay)
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        }
        rowOverlay.setOnClickListener { openOverlaySettings() }
        btnGrantOverlay.setOnClickListener { openOverlaySettings() }

        val openAccessibilitySettings = {
            Haptics.tick(rowAccessibility)
            openedAccessibilitySettings = true
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        rowAccessibility.setOnClickListener { openAccessibilitySettings() }
        btnGrantAccessibility.setOnClickListener { openAccessibilitySettings() }

        btnToggleSideloadTip.setOnClickListener {
            Haptics.tick(it)
            setSideloadExpanded(!sideloadExpanded, animate = true)
        }

        btnAppInfo.setOnClickListener {
            Haptics.tick(it)
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            )
        }

        btnToggleDock.setOnClickListener {
            val overlayGranted = Settings.canDrawOverlays(this)
            val service = QuickCatchAccessibilityService.instance
            if (!overlayGranted || service == null) {
                Haptics.reject(it)
                val targetRow = if (!overlayGranted) rowOverlay else rowAccessibility
                scrollToAndFlash(targetRow)
                return@setOnClickListener
            }

            Haptics.confirm(it)
            prefs.dockEnabled = !prefs.dockEnabled
            if (prefs.dockEnabled && !prefs.guideSeen) {
                prefs.guideSeen = true
            }
            service.syncDockVisibility()
            refreshUi()

            if (prefs.dockEnabled && prefs.onlyInPogo) {
                Toast.makeText(this, "Dock armed — appears automatically in Pokémon GO", Toast.LENGTH_SHORT).show()
            }
        }

        btnPresetMinus.setOnClickListener {
            val current = prefs.presetCount
            if (current > ThrowPreset.MIN_SLOTS) {
                Haptics.tick(it)
                val next = current - 1
                prefs.presetCount = next
                tvPresetCount.slideNumericText(next.toString(), goingUp = false)
                updateStepperLimits()
                refreshMetaChips()
                QuickCatchAccessibilityService.instance?.refreshDockPresets()
            } else {
                Haptics.reject(it)
                stepperContainer.shakeHorizontal()
            }
        }

        btnPresetPlus.setOnClickListener {
            val current = prefs.presetCount
            if (current < ThrowPreset.MAX_SLOTS) {
                Haptics.tick(it)
                val next = current + 1
                prefs.presetCount = next
                tvPresetCount.slideNumericText(next.toString(), goingUp = true)
                updateStepperLimits()
                refreshMetaChips()
                QuickCatchAccessibilityService.instance?.refreshDockPresets()
            } else {
                Haptics.reject(it)
                stepperContainer.shakeHorizontal()
            }
        }

        swOnlyInPogo.setOnCheckedChangeListener { v, isChecked ->
            if (isBindingSwitches) return@setOnCheckedChangeListener
            Haptics.toggle(v, isChecked)
            prefs.onlyInPogo = isChecked
            QuickCatchAccessibilityService.instance?.syncDockVisibility()
            refreshHeroAndChips()
        }

        swAutoDismiss.setOnCheckedChangeListener { v, isChecked ->
            if (isBindingSwitches) return@setOnCheckedChangeListener
            Haptics.toggle(v, isChecked)
            prefs.autoDismissTray = isChecked
        }

        swAutoRun.setOnCheckedChangeListener { v, isChecked ->
            if (isBindingSwitches) return@setOnCheckedChangeListener
            Haptics.toggle(v, isChecked)
            prefs.autoRunAfterThrow = isChecked
            refreshMetaChips()
        }

        swContinuousAim.setOnCheckedChangeListener { v, isChecked ->
            if (isBindingSwitches) return@setOnCheckedChangeListener
            Haptics.toggle(v, isChecked)
            prefs.continuousAim = isChecked
        }

        swHumanize.setOnCheckedChangeListener { v, isChecked ->
            if (isBindingSwitches) return@setOnCheckedChangeListener
            Haptics.toggle(v, isChecked)
            prefs.humanize = isChecked
            refreshMetaChips()
        }

        swClockwiseSpin.setOnCheckedChangeListener { v, isChecked ->
            if (isBindingSwitches) return@setOnCheckedChangeListener
            Haptics.toggle(v, isChecked)
            prefs.clockwiseSpin = isChecked
            refreshMetaChips()
        }

        rowGuideToggle.setOnClickListener {
            Haptics.tick(it)
            guideExpanded = !guideExpanded
            prefs.guideExpanded = guideExpanded
            setGuideExpanded(guideExpanded, animate = true)
        }

        btnResetCalibration.setOnClickListener {
            Haptics.tick(it)
            showResetConfirmationDialog()
        }

        rowReportBug.setOnClickListener {
            Haptics.tick(it)
            openExternalUrl("https://github.com/lightninGod100/PogoQuicky/issues/new/choose")
        }

        rowCheckUpdates.setOnClickListener {
            Haptics.tick(it)
            openExternalUrl("https://github.com/lightninGod100/PogoQuicky/releases/latest")
        }
    }

    private fun openExternalUrl(url: String) {
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            Toast.makeText(this, "No browser found to open link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun maybeShowFirstLaunchDialog() {
        if (prefs.onboardingSeen) return
        val overlayGranted = Settings.canDrawOverlays(this)
        val serviceRunning = QuickCatchAccessibilityService.instance != null
        if (overlayGranted && serviceRunning) {
            prefs.onboardingSeen = true
            return
        }

        val dialogView = layoutInflater.inflate(R.layout.dialog_first_launch, null)
        val dialog = MaterialAlertDialogBuilder(this)
            .setView(dialogView)
            .setCancelable(true)
            .create()

        dialog.setOnDismissListener {
            prefs.onboardingSeen = true
        }

        dialogView.findViewById<View>(R.id.btnCloseOnboarding).setOnClickListener {
            Haptics.tick(it)
            dialog.dismiss()
        }
        val btnGotIt = dialogView.findViewById<MaterialButton>(R.id.btnGotItOnboarding)
        btnGotIt.attachPressScale(0.97f)
        btnGotIt.setOnClickListener {
            Haptics.confirm(it)
            dialog.dismiss()
        }

        dialog.show()
    }

    private fun showResetConfirmationDialog() {
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Reset calibration?")
            .setMessage("Crosshair alignment and all recorded throws will be cleared.")
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Reset") { _, _ ->
                Haptics.confirm(btnResetCalibration)
                prefs.resetCalibrationAndPresets()
                QuickCatchAccessibilityService.instance?.refreshDockPresets()
                Toast.makeText(this, "Calibration & recorded throws reset", Toast.LENGTH_SHORT).show()
            }
            .show()

        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE)
            ?.setTextColor(ContextCompat.getColor(this, R.color.danger))
        dialog.getButton(android.content.DialogInterface.BUTTON_NEGATIVE)
            ?.setTextColor(ContextCompat.getColor(this, R.color.text_primary))
    }

    private fun refreshUi() {
        val overlayGranted = Settings.canDrawOverlays(this)
        val serviceRunning = QuickCatchAccessibilityService.instance != null
        val allReady = overlayGranted && serviceRunning

        // Status Pill + Compact Bar dot
        val (dotColorRes, statusText, shouldPulse) = when {
            allReady && prefs.dockEnabled -> Triple(R.color.success, "Active", true)
            allReady -> Triple(R.color.success, "Ready", false)
            else -> Triple(R.color.warning, "Setup", false)
        }
        val dotTint = ColorStateList.valueOf(ContextCompat.getColor(this, dotColorRes))
        vStatusDot.backgroundTintList = dotTint
        vCompactStatusDot.backgroundTintList = dotTint
        tvOverallBadge.text = statusText
        if (shouldPulse) startStatusPulse() else stopStatusPulse()

        // Permissions section
        val grantedCount = (if (overlayGranted) 1 else 0) + (if (serviceRunning) 1 else 0)
        tvPermCount.text = "$grantedCount of 2"

        rowOverlay.setSubtitle(if (overlayGranted) "Granted" else "Required")
        rowOverlay.setStatusDot(if (overlayGranted) R.color.success else R.color.warning)
        btnGrantOverlay.visibility = if (overlayGranted) View.GONE else View.VISIBLE
        overlayGrantedTrail.visibility = if (overlayGranted) View.VISIBLE else View.GONE

        rowAccessibility.setSubtitle(if (serviceRunning) "Running" else "Required")
        rowAccessibility.setStatusDot(if (serviceRunning) R.color.success else R.color.warning)
        btnGrantAccessibility.visibility = if (serviceRunning) View.GONE else View.VISIBLE
        accessibilityGrantedTrail.visibility = if (serviceRunning) View.VISIBLE else View.GONE

        layoutSideloadTip.visibility = if (serviceRunning) View.GONE else View.VISIBLE
        tvPermissionTrustNote.visibility = if (allReady) View.GONE else View.VISIBLE

        // Stepper & switches
        tvPresetCount.text = prefs.presetCount.toString()
        updateStepperLimits()

        isBindingSwitches = true
        swOnlyInPogo.isChecked = prefs.onlyInPogo
        swAutoDismiss.isChecked = prefs.autoDismissTray
        swAutoRun.isChecked = prefs.autoRunAfterThrow
        swContinuousAim.isChecked = prefs.continuousAim
        swHumanize.isChecked = prefs.humanize
        swClockwiseSpin.isChecked = prefs.clockwiseSpin
        isBindingSwitches = false

        themeSegment.setSelectedIndex(if (prefs.darkMode) 1 else 0, animate = false)

        refreshHeroAndChips()
    }

    private fun refreshHeroAndChips() {
        val overlayGranted = Settings.canDrawOverlays(this)
        val serviceRunning = QuickCatchAccessibilityService.instance != null
        val allReady = overlayGranted && serviceRunning
        val missingCount = (if (!overlayGranted) 1 else 0) + (if (!serviceRunning) 1 else 0)

        when {
            !allReady -> {
                tvHeroTitle.text = "Finish setup"
                tvDockStateSubtitle.text = if (missingCount == 1) {
                    "1 permission needed below"
                } else {
                    "2 permissions needed below"
                }
                btnToggleDock.text = "Grant permissions to launch"
                btnToggleDock.setIconResource(R.drawable.ic_lock)
                btnToggleDock.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.fill_strong))
                btnToggleDock.strokeWidth = 0
                val fg = ContextCompat.getColor(this, R.color.text_secondary)
                btnToggleDock.setTextColor(fg)
                btnToggleDock.iconTint = ColorStateList.valueOf(fg)
            }
            prefs.dockEnabled -> {
                tvHeroTitle.text = "Dock is live"
                tvDockStateSubtitle.text = if (prefs.onlyInPogo) {
                    "Armed — appears inside Pokémon GO"
                } else {
                    "Floating dock is live on screen"
                }
                btnToggleDock.text = "Stop Floating Dock"
                btnToggleDock.setIconResource(R.drawable.ic_stop)
                btnToggleDock.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.danger_soft))
                btnToggleDock.strokeWidth = dp(1)
                btnToggleDock.strokeColor = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.danger_border))
                val danger = ContextCompat.getColor(this, R.color.danger)
                btnToggleDock.setTextColor(danger)
                btnToggleDock.iconTint = ColorStateList.valueOf(danger)
            }
            else -> {
                tvHeroTitle.text = "Ready to launch"
                tvDockStateSubtitle.text = if (prefs.onlyInPogo) {
                    "Shows automatically in Pokémon GO"
                } else {
                    "Stays on screen everywhere"
                }
                btnToggleDock.text = "Launch Floating Dock"
                btnToggleDock.setIconResource(R.drawable.ic_play)
                btnToggleDock.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.primary))
                btnToggleDock.strokeWidth = 0
                val onPrimary = ContextCompat.getColor(this, R.color.on_primary)
                btnToggleDock.setTextColor(onPrimary)
                btnToggleDock.iconTint = ColorStateList.valueOf(onPrimary)
            }
        }

        refreshMetaChips()
    }

    private fun refreshMetaChips() {
        chipContainer.removeAllViews()
        val chips = buildList {
            val n = prefs.presetCount
            add(if (n == 1) "1 SLOT" else "$n SLOTS")
            add(if (prefs.clockwiseSpin) "CW SPIN" else "CCW SPIN")
            if (prefs.humanize) add("HUMANIZED")
            if (prefs.autoRunAfterThrow) add("AUTO-RUN")
            if (!prefs.onlyInPogo) add("ALWAYS ON")
        }

        chips.forEachIndexed { idx, label ->
            val tv = TextView(this, null, 0, R.style.Widget_PQ_Chip_Meta).apply {
                text = label
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(20)
                ).apply {
                    if (idx > 0) marginStart = dp(6)
                }
            }
            chipContainer.addView(tv)
        }
    }

    private fun updateStepperLimits() {
        val count = prefs.presetCount
        ivPresetMinus.alpha = if (count <= ThrowPreset.MIN_SLOTS) 0.3f else 1f
        ivPresetPlus.alpha = if (count >= ThrowPreset.MAX_SLOTS) 0.3f else 1f
    }

    private fun setSideloadExpanded(expanded: Boolean, animate: Boolean) {
        sideloadExpanded = expanded
        if (animate && Motion.animatorsEnabled()) {
            TransitionManager.beginDelayedTransition(contentContainer, AutoTransition().setDuration(Motion.BASE))
        }
        sideloadStepsBody.visibility = if (expanded) View.VISIBLE else View.GONE
        val targetRot = if (expanded) 180f else 0f
        if (animate && Motion.animatorsEnabled()) {
            ivSideloadChevron.animate().rotation(targetRot).setDuration(Motion.BASE).setInterpolator(Motion.DECELERATE).start()
        } else {
            ivSideloadChevron.rotation = targetRot
        }
    }

    private fun setGuideExpanded(expanded: Boolean, animate: Boolean) {
        if (animate && Motion.animatorsEnabled()) {
            TransitionManager.beginDelayedTransition(contentContainer, AutoTransition().setDuration(Motion.BASE))
        }
        guideBody.visibility = if (expanded) View.VISIBLE else View.GONE
        val targetRot = if (expanded) 180f else 0f
        if (animate && Motion.animatorsEnabled()) {
            ivGuideChevron.animate().rotation(targetRot).setDuration(Motion.BASE).setInterpolator(Motion.DECELERATE).start()
        } else {
            ivGuideChevron.rotation = targetRot
        }
    }

    private fun scrollToAndFlash(target: PqRow) {
        rootScroll.post {
            val y = (target.parent as? View)?.let { parent ->
                val loc = IntArray(2)
                val scrollLoc = IntArray(2)
                target.getLocationInWindow(loc)
                rootScroll.getLocationInWindow(scrollLoc)
                (rootScroll.scrollY + loc[1] - scrollLoc[1] - dp(80)).coerceAtLeast(0)
            } ?: 0
            rootScroll.smoothScrollTo(0, y)
            target.postDelayed({ target.flashRippleTwice() }, 240L)
        }
    }

    private fun startStatusPulse() {
        if (!Motion.animatorsEnabled()) return
        if (statusPulseAnimator?.isRunning == true) return
        statusPulseAnimator = ObjectAnimator.ofFloat(vStatusDot, View.ALPHA, 1f, 0.35f).apply {
            duration = 1600L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }
    }

    private fun stopStatusPulse() {
        statusPulseAnimator?.cancel()
        statusPulseAnimator = null
        vStatusDot.alpha = 1f
    }

    private fun runColdEntranceStagger() {
        if (!Motion.animatorsEnabled()) return
        val dy = dp(12).toFloat()
        for (i in 0 until contentContainer.childCount) {
            val child = contentContainer.getChildAt(i)
            child.alpha = 0f
            child.translationY = dy
            child.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(i * 40L)
                .setDuration(Motion.SLOW)
                .setInterpolator(Motion.DECELERATE)
                .start()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
