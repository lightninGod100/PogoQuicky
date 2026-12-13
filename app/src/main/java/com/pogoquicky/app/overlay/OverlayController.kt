package com.pogoquicky.app.overlay

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.pogoquicky.app.R
import com.pogoquicky.app.data.QuickyPrefs
import com.pogoquicky.app.gesture.QuickCatchEngine
import com.pogoquicky.app.gesture.ThrowPath
import com.pogoquicky.app.gesture.ThrowPreset
import com.pogoquicky.app.ui.kit.Haptics
import com.pogoquicky.app.ui.kit.Motion
import com.pogoquicky.app.ui.kit.attachPressScale
import kotlin.math.abs

class OverlayController(
    private val context: Context,
    private val prefs: QuickyPrefs,
    private val engine: QuickCatchEngine,
    private val onDockClosed: (() -> Unit)? = null
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var dockView: View? = null
    private var dockParams: WindowManager.LayoutParams? = null
    private var captureView: ThrowCaptureView? = null
    private var calibrationView: CalibrationOverlayView? = null
    private var ledPulseAnimator: ObjectAnimator? = null
    private var snapAnimator: ValueAnimator? = null

    private var isCollapsed = false
    private var isAimArmed = false
    private var recordingTarget: ThrowPreset? = null

    fun isDockShowing(): Boolean = dockView != null

    fun isDockVisible(): Boolean =
        dockView?.let { it.visibility == View.VISIBLE } == true

    fun showDock() {
        if (!Settings.canDrawOverlays(context)) return
        val existing = dockView
        if (existing != null) {
            existing.visibility = View.VISIBLE
            return
        }

        val (screenW, screenH) = getScreenSize()
        val uiContext = themedContext()
        val view = LayoutInflater.from(uiContext).inflate(R.layout.overlay_dock, null)

        val defaultX = screenW - dp(52)
        val defaultY = (screenH * 0.36f).toInt()
        val savedX = if (prefs.dockPosX >= 0) prefs.dockPosX.coerceIn(dp(6), screenW - dp(50)) else defaultX
        val savedY = if (prefs.dockPosY >= 0) prefs.dockPosY.coerceIn(dp(48), screenH - dp(260)) else defaultY

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = savedX
            y = savedY
        }

        bindDockControls(view, params)
        val added = runCatching { windowManager.addView(view, params) }.isSuccess
        if (!added) return
        dockView = view
        dockParams = params
        refreshDockVisuals()
    }

    fun hideDock() {
        snapAnimator?.cancel()
        snapAnimator = null
        stopLedPulse()
        disarmAimMode()
        hideCalibration()
        dockView?.let { view ->
            runCatching { windowManager.removeViewImmediate(view) }
                .onFailure { runCatching { windowManager.removeView(view) } }
        }
        dockView = null
        dockParams = null
    }

    fun showAndExpandDock() {
        showDock()
        val dv = dockView ?: return
        val params = dockParams ?: return
        setCollapsedState(dv, params, collapsed = false, animate = false)
        dv.visibility = View.VISIBLE
        refreshDockVisuals()
    }

    fun setDockVisibility(visible: Boolean) {
        if (visible) {
            if (prefs.dockEnabled) showDock()
        } else {
            stopLedPulse()
            disarmAimMode()
            hideCalibration()
            dockView?.visibility = View.GONE
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun bindDockControls(view: View, params: WindowManager.LayoutParams) {
        val handle = view.findViewById<FrameLayout>(R.id.tvHandle)
        val btnAim = view.findViewById<FrameLayout>(R.id.btnAim)
        val btnRun = view.findViewById<LinearLayout>(R.id.btnRun)
        val btnCalibrate = view.findViewById<FrameLayout>(R.id.btnCalibrate)
        val btnSettings = view.findViewById<FrameLayout>(R.id.btnSettings)
        val btnClose = view.findViewById<FrameLayout>(R.id.btnClose)

        btnAim.attachPressScale(0.92f)
        btnRun.attachPressScale(0.92f)
        btnCalibrate.attachPressScale(0.92f)
        btnSettings.attachPressScale(0.92f)
        btnClose.attachPressScale(0.92f)

        // Drag dock by handle with smooth edge-snap; short tap collapses/expands
        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var isDragging = false

        handle.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    snapAnimator = null
                    initialX = params.x
                    initialY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    isDragging = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).toInt()
                    val dy = (event.rawY - touchStartY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) isDragging = true
                    if (isDragging) {
                        val (screenW, screenH) = getScreenSize()
                        params.x = (initialX + dx).coerceIn(0, (screenW - view.width).coerceAtLeast(0))
                        params.y = (initialY + dy).coerceIn(dp(36), (screenH - view.height - dp(24)).coerceAtLeast(dp(36)))
                        runCatching { windowManager.updateViewLayout(view, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    if (isDragging) {
                        snapDockToEdge(view, params, animate = true)
                    } else {
                        Haptics.keyTap(v)
                        setCollapsedState(view, params, collapsed = !isCollapsed, animate = true)
                    }
                    true
                }

                else -> false
            }
        }

        btnAim.setOnClickListener { v ->
            if (isAimArmed && recordingTarget == null) {
                Haptics.keyTap(v)
                disarmAimMode()
            } else {
                Haptics.confirm(v)
                recordingTarget = null
                armAimMode()
            }
        }

        populatePresetButtons(view)

        btnRun.setOnClickListener { v ->
            Haptics.keyTap(v)
            val (w, h) = getScreenSize()
            engine.tapRunIcon(w, h)
        }

        btnCalibrate.setOnClickListener { v ->
            Haptics.keyTap(v)
            disarmAimMode()
            showCalibration()
        }

        btnSettings.setOnClickListener { v ->
            Haptics.keyTap(v)
            disarmAimMode()
            val intent = Intent(context, com.pogoquicky.app.ui.MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            runCatching { context.startActivity(intent) }
        }

        btnClose.setOnClickListener { v ->
            Haptics.keyTap(v)
            prefs.dockEnabled = false
            onDockClosed?.invoke()
            hideDock()
        }
    }

    private fun setCollapsedState(
        view: View,
        params: WindowManager.LayoutParams,
        collapsed: Boolean,
        animate: Boolean
    ) {
        isCollapsed = collapsed
        val handle = view.findViewById<FrameLayout>(R.id.tvHandle)
        val vDragPill = view.findViewById<View>(R.id.vDragPill)
        val ivCollapsedIcon = view.findViewById<ImageView>(R.id.ivCollapsedIcon)
        val body = view.findViewById<LinearLayout>(R.id.dockBody)

        val handleLp = handle.layoutParams as LinearLayout.LayoutParams
        if (collapsed) {
            handleLp.width = dp(32)
            handleLp.height = dp(32)
            handle.layoutParams = handleLp
            vDragPill.visibility = View.GONE
            ivCollapsedIcon.visibility = View.VISIBLE

            if (animate && Motion.animatorsEnabled()) {
                body.animate().cancel()
                body.animate()
                    .alpha(0f)
                    .translationY(-dp(6).toFloat())
                    .setDuration(Motion.FAST)
                    .setInterpolator(Motion.ACCELERATE)
                    .withEndAction {
                        body.visibility = View.GONE
                        body.alpha = 1f
                        body.translationY = 0f
                        view.post { snapDockToEdge(view, params, animate = false) }
                    }
                    .start()
            } else {
                body.visibility = View.GONE
                view.post { snapDockToEdge(view, params, animate = false) }
            }
        } else {
            handleLp.width = dp(36)
            handleLp.height = dp(18)
            handle.layoutParams = handleLp
            vDragPill.visibility = View.VISIBLE
            ivCollapsedIcon.visibility = View.GONE
            body.visibility = View.VISIBLE

            if (animate && Motion.animatorsEnabled()) {
                body.animate().cancel()
                body.alpha = 0f
                body.translationY = -dp(6).toFloat()
                body.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(160L)
                    .setInterpolator(Motion.DECELERATE)
                    .start()
            } else {
                body.alpha = 1f
                body.translationY = 0f
            }
            view.post { snapDockToEdge(view, params, animate = false) }
        }
        refreshDockVisuals()
    }

    fun rebuildPresetButtons() {
        val dv = dockView ?: return
        populatePresetButtons(dv)
        refreshDockVisuals()
    }

    fun refreshDockTheme() {
        val wasVisible = dockView?.visibility == View.VISIBLE
        if (dockView == null) return
        val savedCollapsed = isCollapsed
        hideDock()
        if (prefs.dockEnabled) {
            showDock()
            val dv = dockView
            val params = dockParams
            if (savedCollapsed && dv != null && params != null) {
                setCollapsedState(dv, params, collapsed = true, animate = false)
            }
            if (!wasVisible) {
                dockView?.visibility = View.GONE
            }
        }
    }

    private fun themedContext(): Context {
        val config = Configuration(context.resources.configuration)
        val nightMask = if (prefs.darkMode) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        config.uiMode = (config.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or nightMask
        return context.createConfigurationContext(config)
    }

    private fun populatePresetButtons(view: View) {
        val container = view.findViewById<LinearLayout>(R.id.presetContainer) ?: return
        container.removeAllViews()

        val uiContext = themedContext()
        val count = prefs.presetCount
        val presets = ThrowPreset.forCount(count)
        val btnHeightDp = if (count >= 6) 28 else 32
        val textSizeDp = if (count >= 6) 13f else 14f

        presets.forEachIndexed { idx, preset ->
            val btn = TextView(uiContext, null, 0, R.style.Widget_PQ_DockKey).apply {
                tag = preset
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(btnHeightDp)).apply {
                    if (idx > 0) topMargin = dp(3)
                }
                text = preset.shortLabel
                setTextSize(TypedValue.COMPLEX_UNIT_DIP, textSizeDp)
                attachPressScale(0.92f)
                setOnClickListener { v ->
                    disarmAimMode()
                    triggerPresetQuickCatch(v, preset)
                }
                setOnLongClickListener { v ->
                    Haptics.longPress(v)
                    recordingTarget = preset
                    armAimMode()
                    Toast.makeText(
                        context,
                        "Drag ring & flick to save [${preset.displayName}]",
                        Toast.LENGTH_SHORT
                    ).show()
                    true
                }
            }
            container.addView(btn)
        }
    }

    private fun snapDockToEdge(view: View, params: WindowManager.LayoutParams, animate: Boolean) {
        val (screenW, _) = getScreenSize()
        val margin = dp(8)
        val dockW = if (view.width > 0) view.width else dp(if (isCollapsed) 40 else 44)
        val startX = params.x
        val targetX = if (startX + dockW / 2 < screenW / 2) {
            margin
        } else {
            (screenW - dockW - margin).coerceAtLeast(margin)
        }

        snapAnimator?.cancel()
        snapAnimator = null

        if (animate && Motion.animatorsEnabled()) {
            snapAnimator = ValueAnimator.ofInt(startX, targetX).apply {
                duration = Motion.BASE
                interpolator = Motion.DECELERATE
                addUpdateListener { anim ->
                    if (dockView !== view) {
                        cancel()
                        return@addUpdateListener
                    }
                    params.x = anim.animatedValue as Int
                    runCatching { windowManager.updateViewLayout(view, params) }
                }
                addListener(object : android.animation.AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: android.animation.Animator) {
                        if (snapAnimator === animation) snapAnimator = null
                        if (dockView === view) Haptics.snapEnd(view)
                    }
                })
                start()
            }
        } else {
            params.x = targetX
            runCatching { windowManager.updateViewLayout(view, params) }
        }
        prefs.dockPosX = targetX
        prefs.dockPosY = params.y
    }

    private fun armAimMode() {
        if (!Settings.canDrawOverlays(context)) return
        if (captureView != null) {
            captureView?.recordingPreset = recordingTarget
            captureView?.visibility = View.VISIBLE
            isAimArmed = true
            refreshDockVisuals()
            return
        }

        val (screenW, screenH) = getScreenSize()
        val topMargin = (screenH * 0.13f).toInt()
        val captureH = screenH - topMargin

        val view = ThrowCaptureView(
            context = context,
            screenWidth = screenW,
            screenHeight = screenH,
            topOffsetPx = topMargin,
            ballStartXRatio = prefs.ballStartX,
            ballStartYRatio = prefs.ballStartY,
            onThrowCaptured = { path -> handleCapturedThrow(path) },
            onCancelledTap = {
                if (recordingTarget != null) {
                    recordingTarget = null
                    disarmAimMode()
                }
            }
        ).apply {
            recordingPreset = recordingTarget
        }

        val params = WindowManager.LayoutParams(
            screenW,
            captureH,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = topMargin
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        windowManager.addView(view, params)
        captureView = view
        isAimArmed = true
        bringDockToFront()
        refreshDockVisuals()
    }

    private fun disarmAimMode() {
        isAimArmed = false
        recordingTarget = null
        captureView?.let {
            runCatching { windowManager.removeView(it) }
        }
        captureView = null
        refreshDockVisuals()
    }

    private fun handleCapturedThrow(path: ThrowPath) {
        val recPreset = recordingTarget
        if (recPreset != null) {
            prefs.setCustomPreset(recPreset, path)
            recordingTarget = null
            disarmAimMode()
            Toast.makeText(context, "Saved custom [${recPreset.displayName}] preset!", Toast.LENGTH_SHORT).show()
            return
        }

        captureView?.visibility = View.GONE
        val keepArmed = prefs.continuousAim
        if (!keepArmed) {
            disarmAimMode()
        }

        mainHandler.postDelayed({
            val (w, h) = getScreenSize()
            engine.executeQuickCatch(path, w, h) {
                mainHandler.post {
                    if (keepArmed && isAimArmed) {
                        captureView?.visibility = View.VISIBLE
                    }
                }
            }
        }, 40L)
    }

    private fun triggerPresetQuickCatch(view: View, preset: ThrowPreset) {
        val path = prefs.getCustomPreset(preset)
        if (path == null) {
            Haptics.reject(view)
            Toast.makeText(
                context,
                "Preset ${preset.shortLabel} not set — long-press ${preset.shortLabel} to record",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        Haptics.keyTap(view)
        val (w, h) = getScreenSize()
        mainHandler.postDelayed({
            engine.executeQuickCatch(path, w, h) {}
        }, 30L)
    }

    private fun showCalibration() {
        if (!Settings.canDrawOverlays(context)) return
        if (calibrationView != null) return

        val (screenW, screenH) = getScreenSize()
        val view = CalibrationOverlayView(
            context = context,
            prefs = prefs,
            screenWidth = screenW,
            screenHeight = screenH,
            onSaved = {
                hideCalibration()
                Toast.makeText(context, "Calibration saved!", Toast.LENGTH_SHORT).show()
            },
            onCancel = { hideCalibration() }
        )

        val params = WindowManager.LayoutParams(
            screenW,
            screenH,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 0
            y = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        dockView?.visibility = View.GONE
        windowManager.addView(view, params)
        calibrationView = view
    }

    private fun hideCalibration() {
        calibrationView?.let {
            runCatching { windowManager.removeView(it) }
        }
        calibrationView = null
        if (prefs.dockEnabled) {
            dockView?.visibility = View.VISIBLE
        }
    }

    private fun bringDockToFront() {
        val dv = dockView ?: return
        val dpParams = dockParams ?: return
        runCatching {
            runCatching { windowManager.removeViewImmediate(dv) }
                .onFailure { windowManager.removeView(dv) }
            windowManager.addView(dv, dpParams)
        }
    }

    private fun refreshDockVisuals() {
        val dv = dockView ?: return
        val uiContext = themedContext()
        val tvAimLabel = dv.findViewById<TextView>(R.id.tvAimLabel)
        val vAimLed = dv.findViewById<View>(R.id.vAimLed)
        val vPuckLed = dv.findViewById<View>(R.id.vPuckLed)
        val presetContainer = dv.findViewById<LinearLayout>(R.id.presetContainer)

        stopLedPulse()

        when {
            recordingTarget != null -> {
                tvAimLabel.text = "REC"
                val danger = uiContext.getColor(R.color.danger)
                vAimLed.backgroundTintList = ColorStateList.valueOf(danger)
                vPuckLed.backgroundTintList = ColorStateList.valueOf(danger)
                vPuckLed.visibility = if (isCollapsed) View.VISIBLE else View.GONE
                startLedPulse(if (isCollapsed) vPuckLed else vAimLed, 800L, 0.25f)
            }
            isAimArmed -> {
                tvAimLabel.text = "ON"
                val success = uiContext.getColor(R.color.success)
                vAimLed.backgroundTintList = ColorStateList.valueOf(success)
                vPuckLed.backgroundTintList = ColorStateList.valueOf(success)
                vPuckLed.visibility = if (isCollapsed) View.VISIBLE else View.GONE
                startLedPulse(if (isCollapsed) vPuckLed else vAimLed, 1400L, 0.45f)
            }
            else -> {
                tvAimLabel.text = "AIM"
                vAimLed.backgroundTintList = ColorStateList.valueOf(uiContext.getColor(R.color.dock_led_off))
                vAimLed.alpha = 1f
                vPuckLed.visibility = View.GONE
            }
        }

        // Update preset keys: recording highlight vs custom dot vs default
        val dockText = uiContext.getColor(R.color.dock_text)
        val dangerColor = uiContext.getColor(R.color.danger)
        if (presetContainer != null) {
            for (i in 0 until presetContainer.childCount) {
                val child = presetContainer.getChildAt(i) as? TextView ?: continue
                val preset = child.tag as? ThrowPreset ?: continue
                child.text = preset.shortLabel
                when {
                    recordingTarget == preset -> {
                        child.setBackgroundResource(R.drawable.bg_dock_key_rec)
                        child.setTextColor(dangerColor)
                        child.alpha = 1f
                    }
                    prefs.hasCustomPreset(preset) -> {
                        child.setBackgroundResource(R.drawable.bg_dock_key_custom)
                        child.setTextColor(dockText)
                        child.alpha = 1f
                    }
                    else -> {
                        child.setBackgroundResource(R.drawable.ripple_dock_key)
                        child.setTextColor(dockText)
                        child.alpha = 0.55f
                    }
                }
            }
        }
    }

    private fun startLedPulse(target: View, durationMs: Long, minAlpha: Float) {
        if (!Motion.animatorsEnabled()) return
        ledPulseAnimator = ObjectAnimator.ofFloat(target, View.ALPHA, 1f, minAlpha).apply {
            duration = durationMs
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }
    }

    private fun stopLedPulse() {
        ledPulseAnimator?.cancel()
        ledPulseAnimator = null
        dockView?.findViewById<View>(R.id.vAimLed)?.alpha = 1f
        dockView?.findViewById<View>(R.id.vPuckLed)?.alpha = 1f
    }

    private fun getScreenSize(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            @Suppress("DEPRECATION")
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay.getRealMetrics(dm)
            dm.widthPixels to dm.heightPixels
        }
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
