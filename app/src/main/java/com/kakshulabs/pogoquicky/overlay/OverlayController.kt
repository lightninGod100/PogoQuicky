package com.kakshulabs.pogoquicky.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.kakshulabs.pogoquicky.R
import com.kakshulabs.pogoquicky.data.QuickyPrefs
import com.kakshulabs.pogoquicky.gesture.QuickCatchEngine
import com.kakshulabs.pogoquicky.gesture.ThrowPath
import com.kakshulabs.pogoquicky.gesture.ThrowPreset
import kotlin.math.abs

class OverlayController(
    private val context: Context,
    private val prefs: QuickyPrefs,
    private val engine: QuickCatchEngine
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private var dockView: View? = null
    private var dockParams: WindowManager.LayoutParams? = null
    private var captureView: ThrowCaptureView? = null
    private var calibrationView: CalibrationOverlayView? = null

    private var isCollapsed = false
    private var isAimArmed = false
    private var recordingTarget: ThrowPreset? = null

    fun isDockShowing(): Boolean = dockView != null

    fun showDock() {
        if (!Settings.canDrawOverlays(context)) return
        val existing = dockView
        if (existing != null) {
            if (existing.isAttachedToWindow) {
                existing.visibility = View.VISIBLE
                return
            } else {
                dockView = null
                dockParams = null
            }
        }

        val (screenW, screenH) = getScreenSize()
        val uiContext = themedContext()
        val view = LayoutInflater.from(uiContext).inflate(R.layout.overlay_dock, null)

        val defaultX = screenW - dp(64)
        val defaultY = (screenH * 0.36f).toInt()
        val savedX = if (prefs.dockPosX >= 0) prefs.dockPosX.coerceIn(dp(6), screenW - dp(62)) else defaultX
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
        windowManager.addView(view, params)
        dockView = view
        dockParams = params
        refreshDockVisuals()
    }

    fun hideDock() {
        disarmAimMode()
        hideCalibration()
        dockView?.let {
            runCatching { windowManager.removeView(it) }
        }
        dockView = null
        dockParams = null
    }

    fun showAndExpandDock() {
        showDock()
        val dv = dockView ?: return
        isCollapsed = false
        dv.findViewById<LinearLayout>(R.id.dockBody)?.visibility = View.VISIBLE
        dv.findViewById<View>(R.id.vDragPill)?.visibility = View.VISIBLE
        dv.findViewById<ImageView>(R.id.ivCollapsedIcon)?.visibility = View.GONE
        dv.visibility = View.VISIBLE
        refreshDockVisuals()
    }

    fun setDockVisibility(visible: Boolean) {
        if (visible) {
            if (prefs.dockEnabled) showDock()
        } else {
            disarmAimMode()
            hideCalibration()
            dockView?.visibility = View.GONE
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun bindDockControls(view: View, params: WindowManager.LayoutParams) {
        val handle = view.findViewById<FrameLayout>(R.id.tvHandle)
        val vDragPill = view.findViewById<View>(R.id.vDragPill)
        val ivCollapsedIcon = view.findViewById<ImageView>(R.id.ivCollapsedIcon)
        val body = view.findViewById<LinearLayout>(R.id.dockBody)
        val btnAim = view.findViewById<LinearLayout>(R.id.btnAim)
        val btnRun = view.findViewById<LinearLayout>(R.id.btnRun)
        val btnCalibrate = view.findViewById<FrameLayout>(R.id.btnCalibrate)

        // Drag dock by handle with smooth edge-snap; short tap collapses/expands
        var initialX = 0
        var initialY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var isDragging = false

        handle.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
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
                        snapDockToEdge(view, params)
                    } else {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        isCollapsed = !isCollapsed
                        body.visibility = if (isCollapsed) View.GONE else View.VISIBLE
                        vDragPill.visibility = if (isCollapsed) View.GONE else View.VISIBLE
                        ivCollapsedIcon.visibility = if (isCollapsed) View.VISIBLE else View.GONE
                    }
                    true
                }

                else -> false
            }
        }

        btnAim.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            if (isAimArmed && recordingTarget == null) {
                disarmAimMode()
            } else {
                recordingTarget = null
                armAimMode()
            }
        }

        populatePresetButtons(view)

        btnRun.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            val (w, h) = getScreenSize()
            engine.tapRunIcon(w, h)
        }

        btnCalibrate.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            disarmAimMode()
            showCalibration()
        }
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
            if (savedCollapsed) {
                val dv = dockView
                isCollapsed = true
                dv?.findViewById<LinearLayout>(R.id.dockBody)?.visibility = View.GONE
                dv?.findViewById<View>(R.id.vDragPill)?.visibility = View.GONE
                dv?.findViewById<ImageView>(R.id.ivCollapsedIcon)?.visibility = View.VISIBLE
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
        // Compact height when 6-7 slots are shown so the dock stays thumb-friendly
        val btnHeightDp = if (count >= 6) 28 else 32
        val gapDp = if (count >= 6) 4 else 5

        presets.forEachIndexed { idx, preset ->
            val btn = TextView(uiContext).apply {
                tag = preset
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(btnHeightDp)).apply {
                    if (idx > 0) topMargin = dp(gapDp)
                }
                setBackgroundResource(R.drawable.bg_btn_surface)
                gravity = Gravity.CENTER
                text = if (prefs.hasCustomPreset(preset)) "${preset.shortLabel}•" else preset.shortLabel
                setTextColor(uiContext.getColor(R.color.text_primary))
                textSize = if (count >= 6) 12f else 13f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setOnClickListener { v ->
                    v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    disarmAimMode()
                    triggerPresetQuickCatch(preset)
                }
                setOnLongClickListener { v ->
                    v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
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

    private fun snapDockToEdge(view: View, params: WindowManager.LayoutParams) {
        val (screenW, _) = getScreenSize()
        val margin = dp(8)
        val dockW = if (view.width > 0) view.width else dp(56)
        val startX = params.x
        val targetX = if (startX + dockW / 2 < screenW / 2) margin else (screenW - dockW - margin).coerceAtLeast(margin)

        ValueAnimator.ofInt(startX, targetX).apply {
            duration = 180L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                runCatching { windowManager.updateViewLayout(view, params) }
            }
            start()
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
        // Leave the top 13% open so the top-left Run icon and notification shade are ALWAYS tappable!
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

        // Hide capture overlay BEFORE dispatching so it never intercepts the injected gesture
        captureView?.visibility = View.GONE
        val keepArmed = prefs.continuousAim
        if (!keepArmed) {
            disarmAimMode()
        }

        // Wait ~40ms for WindowManager to commit overlay visibility before injecting gesture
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

    private fun triggerPresetQuickCatch(preset: ThrowPreset) {
        val (w, h) = getScreenSize()
        val path = prefs.getCustomPreset(preset)
            ?: ThrowPath.generateCurveballPreset(
                preset = preset,
                startX = prefs.ballStartX,
                startY = prefs.ballStartY,
                clockwise = prefs.clockwiseSpin,
                totalSlots = prefs.presetCount
            )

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
            windowManager.removeView(dv)
            windowManager.addView(dv, dpParams)
        }
    }

    private fun refreshDockVisuals() {
        val dv = dockView ?: return
        val btnAim = dv.findViewById<LinearLayout>(R.id.btnAim)
        val tvAimLabel = dv.findViewById<TextView>(R.id.tvAimLabel)
        val presetContainer = dv.findViewById<LinearLayout>(R.id.presetContainer)

        when {
            recordingTarget != null -> {
                btnAim.setBackgroundResource(R.drawable.bg_btn_amber)
                tvAimLabel.text = "REC"
            }
            isAimArmed -> {
                btnAim.setBackgroundResource(R.drawable.bg_btn_active)
                tvAimLabel.text = "ON"
            }
            else -> {
                btnAim.setBackgroundResource(R.drawable.bg_btn_accent)
                tvAimLabel.text = "AIM"
            }
        }

        // Update custom-recorded dot indicator for each dynamic preset button
        if (presetContainer != null) {
            for (i in 0 until presetContainer.childCount) {
                val child = presetContainer.getChildAt(i) as? TextView ?: continue
                val preset = child.tag as? ThrowPreset ?: continue
                child.text = if (prefs.hasCustomPreset(preset)) "${preset.shortLabel}•" else preset.shortLabel
            }
        }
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
