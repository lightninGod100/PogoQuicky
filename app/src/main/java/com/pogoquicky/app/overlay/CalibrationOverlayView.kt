package com.pogoquicky.app.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import com.pogoquicky.app.data.QuickyPrefs
import kotlin.math.hypot

/**
 * Full-screen visual calibration overlay with 3 draggable crosshairs:
 *  - BALL ICON (bottom-right ball tray button)
 *  - START     (bottom-center Poké Ball resting spot for presets)
 *  - DISMISS   (empty spot tapped after throw to close the ball tray)
 */
class CalibrationOverlayView(
    context: Context,
    private val prefs: QuickyPrefs,
    private val screenWidth: Int,
    private val screenHeight: Int,
    private val onSaved: () -> Unit,
    private val onCancel: () -> Unit
) : View(context) {

    private data class TargetPoint(
        val id: String,
        val label: String,
        val color: Int,
        var rawX: Float,
        var rawY: Float
    )

    private val targets = listOf(
        TargetPoint("ball_icon", "BALL ICON", Color.parseColor("#EF4444"), prefs.ballIconX * screenWidth, prefs.ballIconY * screenHeight),
        TargetPoint("ball_start", "POKE BALL", Color.parseColor("#22C55E"), prefs.ballStartX * screenWidth, prefs.ballStartY * screenHeight),
        TargetPoint("dismiss", "DISMISS", Color.parseColor("#F59E0B"), prefs.dismissX * screenWidth, prefs.dismissY * screenHeight),
        TargetPoint("run_icon", "RUN ICON", Color.parseColor("#22D3EE"), prefs.runIconX * screenWidth, prefs.runIconY * screenHeight)
    )

    private var activeTarget: TargetPoint? = null
    private val saveRect = RectF()
    private val cancelRect = RectF()
    private val locOnScreen = IntArray(2)

    private val scrimPaint = Paint().apply {
        color = Color.parseColor("#66000000")
    }
    private val circleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val circleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 32f
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val subTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2E8F0")
        textSize = 30f
        textAlign = Paint.Align.CENTER
    }
    private val btnBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        getLocationOnScreen(locOnScreen)
        val offsetX = locOnScreen[0].toFloat()
        val offsetY = locOnScreen[1].toFloat()

        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)

        // Header instruction & Save / Cancel buttons
        val topY = 120f
        textPaint.textSize = 38f
        canvas.drawText("Drag targets onto Pokémon GO icons", width / 2f, topY, textPaint)

        val btnW = 240f
        val btnH = 88f
        val btnTop = topY + 28f
        cancelRect.set(width / 2f - btnW - 20f, btnTop, width / 2f - 20f, btnTop + btnH)
        saveRect.set(width / 2f + 20f, btnTop, width / 2f + btnW + 20f, btnTop + btnH)

        btnBgPaint.color = Color.parseColor("#334155")
        canvas.drawRoundRect(cancelRect, 20f, 20f, btnBgPaint)
        btnBgPaint.color = Color.parseColor("#22D3EE")
        canvas.drawRoundRect(saveRect, 20f, 20f, btnBgPaint)

        textPaint.textSize = 34f
        textPaint.color = Color.WHITE
        canvas.drawText("Cancel", cancelRect.centerX(), cancelRect.centerY() + 12f, textPaint)
        textPaint.color = Color.parseColor("#0F141E")
        canvas.drawText("Save", saveRect.centerX(), saveRect.centerY() + 12f, textPaint)
        textPaint.color = Color.WHITE

        // Draw each draggable crosshair
        val radius = 58f
        for (t in targets) {
            val lx = t.rawX - offsetX
            val ly = t.rawY - offsetY

            circleFillPaint.color = (t.color and 0x00FFFFFF) or 0x44000000
            circleStrokePaint.color = t.color

            canvas.drawCircle(lx, ly, radius, circleFillPaint)
            canvas.drawCircle(lx, ly, radius, circleStrokePaint)
            // Crosshair lines
            canvas.drawLine(lx - radius - 14f, ly, lx + radius + 14f, ly, circleStrokePaint)
            canvas.drawLine(lx, ly - radius - 14f, lx, ly + radius + 14f, circleStrokePaint)
            // Center dot
            circleFillPaint.color = t.color
            canvas.drawCircle(lx, ly, 8f, circleFillPaint)

            subTextPaint.color = Color.WHITE
            canvas.drawText(t.label, lx, ly - radius - 22f, subTextPaint)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (saveRect.contains(event.x, event.y)) {
                    saveAndFinish()
                    return true
                }
                if (cancelRect.contains(event.x, event.y)) {
                    onCancel()
                    return true
                }
                activeTarget = targets.minByOrNull { hypot(it.rawX - event.rawX, it.rawY - event.rawY) }
                    ?.takeIf { hypot(it.rawX - event.rawX, it.rawY - event.rawY) <= 130f }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                activeTarget?.let {
                    it.rawX = event.rawX.coerceIn(20f, screenWidth - 20f)
                    it.rawY = event.rawY.coerceIn(20f, screenHeight - 20f)
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                activeTarget = null
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun saveAndFinish() {
        val ballIcon = targets.first { it.id == "ball_icon" }
        val ballStart = targets.first { it.id == "ball_start" }
        val dismiss = targets.first { it.id == "dismiss" }
        val runIcon = targets.first { it.id == "run_icon" }

        prefs.ballIconX = ballIcon.rawX / screenWidth
        prefs.ballIconY = ballIcon.rawY / screenHeight
        prefs.ballStartX = ballStart.rawX / screenWidth
        prefs.ballStartY = ballStart.rawY / screenHeight
        prefs.dismissX = dismiss.rawX / screenWidth
        prefs.dismissY = dismiss.rawY / screenHeight
        prefs.runIconX = runIcon.rawX / screenWidth
        prefs.runIconY = runIcon.rawY / screenHeight
        onSaved()
    }
}
