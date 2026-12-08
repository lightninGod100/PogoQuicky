package com.kakshulabs.pogoquicky.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import com.kakshulabs.pogoquicky.data.QuickyPrefs
import kotlin.math.hypot

/**
 * Full-screen visual calibration overlay with 4 draggable precision reticles:
 *  - BALL ICON (bottom-right ball tray button)
 *  - POKE BALL (bottom-center Poké Ball resting spot for presets)
 *  - DISMISS   (empty spot tapped after throw to close the ball tray)
 *  - RUN ICON  (top-left walk/run icon)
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
        TargetPoint("ball_icon", "BALL ICON", Color.parseColor("#F43F5E"), prefs.ballIconX * screenWidth, prefs.ballIconY * screenHeight),
        TargetPoint("ball_start", "POKE BALL", Color.parseColor("#10B981"), prefs.ballStartX * screenWidth, prefs.ballStartY * screenHeight),
        TargetPoint("dismiss", "DISMISS", Color.parseColor("#F59E0B"), prefs.dismissX * screenWidth, prefs.dismissY * screenHeight),
        TargetPoint("run_icon", "RUN ICON", Color.parseColor("#22D3EE"), prefs.runIconX * screenWidth, prefs.runIconY * screenHeight)
    )

    private var activeTarget: TargetPoint? = null
    private val saveRect = RectF()
    private val cancelRect = RectF()
    private val locOnScreen = IntArray(2)

    private val scrimPaint = Paint().apply {
        color = Color.parseColor("#7A080C14")
    }
    private val panelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E6111827")
    }
    private val panelStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Color.parseColor("#384C6E")
    }
    private val circleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val circleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 34f
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val labelTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 26f
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val btnBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        getLocationOnScreen(locOnScreen)
        val offsetX = locOnScreen[0].toFloat()
        val offsetY = locOnScreen[1].toFloat()

        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrimPaint)

        // Centered frosted toolbar card (placed safely below the top-left Run icon so it doesn't overlap)
        val cardW = (width * 0.78f).coerceAtMost(760f)
        val cardLeft = (width - cardW) / 2f
        val cardTop = 210f
        val cardRect = RectF(cardLeft, cardTop, cardLeft + cardW, cardTop + 190f)
        canvas.drawRoundRect(cardRect, 28f, 28f, panelBgPaint)
        canvas.drawRoundRect(cardRect, 28f, 28f, panelStrokePaint)

        textPaint.textSize = 34f
        textPaint.color = Color.parseColor("#F8FAFC")
        canvas.drawText("Drag targets onto Pokémon GO icons", width / 2f, cardTop + 56f, textPaint)

        val btnW = (cardW - 72f) / 2f
        val btnH = 78f
        val btnTop = cardTop + 86f
        cancelRect.set(cardLeft + 24f, btnTop, cardLeft + 24f + btnW, btnTop + btnH)
        saveRect.set(cancelRect.right + 24f, btnTop, cancelRect.right + 24f + btnW, btnTop + btnH)

        btnBgPaint.color = Color.parseColor("#1B263B")
        canvas.drawRoundRect(cancelRect, 20f, 20f, btnBgPaint)
        btnBgPaint.color = Color.parseColor("#22D3EE")
        canvas.drawRoundRect(saveRect, 20f, 20f, btnBgPaint)

        textPaint.textSize = 32f
        textPaint.color = Color.parseColor("#F8FAFC")
        canvas.drawText("Cancel", cancelRect.centerX(), cancelRect.centerY() + 11f, textPaint)
        textPaint.color = Color.parseColor("#080C14")
        canvas.drawText("Save", saveRect.centerX(), saveRect.centerY() + 11f, textPaint)

        // Draw each draggable precision reticle
        val radius = 56f
        for (t in targets) {
            val lx = t.rawX - offsetX
            val ly = t.rawY - offsetY
            val isDragging = activeTarget === t

            circleFillPaint.color = (t.color and 0x00FFFFFF) or (if (isDragging) 0x55000000 else 0x33000000)
            circleStrokePaint.color = t.color
            circleStrokePaint.strokeWidth = if (isDragging) 6f else 4.5f

            // Outer ring + inner ring
            canvas.drawCircle(lx, ly, radius, circleFillPaint)
            canvas.drawCircle(lx, ly, radius, circleStrokePaint)
            canvas.drawCircle(lx, ly, 16f, circleStrokePaint)

            // Precision crosshair ticks
            canvas.drawLine(lx - radius - 16f, ly, lx - 22f, ly, circleStrokePaint)
            canvas.drawLine(lx + 22f, ly, lx + radius + 16f, ly, circleStrokePaint)
            canvas.drawLine(lx, ly - radius - 16f, lx, ly - 22f, circleStrokePaint)
            canvas.drawLine(lx, ly + 22f, lx, ly + radius + 16f, circleStrokePaint)

            // Center dot
            circleFillPaint.color = t.color
            canvas.drawCircle(lx, ly, 6f, circleFillPaint)

            // Crisp pill label (placed below if near top edge, otherwise above)
            val labelW = labelTextPaint.measureText(t.label) + 32f
            val labelYCenter = if (ly < 180f) ly + radius + 36f else ly - radius - 34f
            val pillRect = RectF(
                (lx - labelW / 2f).coerceIn(12f, width - labelW - 12f),
                labelYCenter - 22f,
                (lx + labelW / 2f).coerceIn(labelW + 12f, width - 12f),
                labelYCenter + 22f
            )
            canvas.drawRoundRect(pillRect, 22f, 22f, panelBgPaint)
            labelTextPaint.color = t.color
            canvas.drawText(t.label, pillRect.centerX(), labelYCenter + 9f, labelTextPaint)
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
                invalidate()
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
                invalidate()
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
