package com.pogoquicky.app.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import com.pogoquicky.app.gesture.ThrowPath
import com.pogoquicky.app.gesture.ThrowPreset
import com.pogoquicky.app.gesture.TouchSample
import kotlin.math.hypot

/**
 * Transparent touch-capture pad for Manual-Aim Replay and Custom Preset Recording.
 * Always records display-absolute coordinates (event.rawX, event.rawY) so replay aligns
 * identically regardless of status bar / cutout / top offset.
 */
class ThrowCaptureView(
    context: Context,
    private val screenWidth: Int,
    private val screenHeight: Int,
    private val onThrowCaptured: (ThrowPath) -> Unit,
    private val onCancelledTap: () -> Unit
) : View(context) {

    var recordingPreset: ThrowPreset? = null
        set(value) {
            field = value
            updateColors()
            invalidate()
        }

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = Color.parseColor("#8822D3EE")
    }

    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 12f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#CC22D3EE")
    }

    private val bannerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#CC0F141E")
    }

    private val bannerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#22D3EE")
        textSize = 36f
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    private val drawPath = Path()
    private val samples = ArrayList<TouchSample>()
    private var totalDistancePx = 0f
    private var lastRawX = 0f
    private var lastRawY = 0f

    private fun updateColors() {
        val isRec = recordingPreset != null
        val accent = if (isRec) Color.parseColor("#F59E0B") else Color.parseColor("#22D3EE")
        borderPaint.color = (accent and 0x00FFFFFF) or 0x88000000.toInt()
        trailPaint.color = (accent and 0x00FFFFFF) or 0xCC000000.toInt()
        bannerTextPaint.color = accent
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // Subtle border around capture area
        canvas.drawRect(3f, 3f, width - 3f, height - 3f, borderPaint)

        // Banner pill at top of capture area
        val label = recordingPreset?.let {
            "REC [${it.displayName}] — Flick to save preset"
        } ?: "AIM READY — Flick to Quick Catch"

        val textWidth = bannerTextPaint.measureText(label)
        val cx = width / 2f
        val pillTop = 18f
        val pillRect = RectF(cx - textWidth / 2f - 28f, pillTop, cx + textWidth / 2f + 28f, pillTop + 62f)
        canvas.drawRoundRect(pillRect, 31f, 31f, bannerBgPaint)
        canvas.drawText(label, cx, pillTop + 43f, bannerTextPaint)

        // Live finger trail
        if (!drawPath.isEmpty) {
            canvas.drawPath(drawPath, trailPaint)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                samples.clear()
                drawPath.reset()
                totalDistancePx = 0f
                lastRawX = event.rawX
                lastRawY = event.rawY
                drawPath.moveTo(event.x, event.y)
                recordSample(event.rawX, event.rawY, SystemClock.uptimeMillis())
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                // Include batched historical events for smooth fast-flick capture
                for (h in 0 until event.historySize) {
                    val hx = event.getHistoricalX(h)
                    val hy = event.getHistoricalY(h)
                    // Offset local->raw using current delta
                    val dx = event.rawX - event.x
                    val dy = event.rawY - event.y
                    val hRawX = hx + dx
                    val hRawY = hy + dy
                    val dist = hypot(hRawX - lastRawX, hRawY - lastRawY)
                    if (dist >= 4f) {
                        totalDistancePx += dist
                        lastRawX = hRawX
                        lastRawY = hRawY
                        drawPath.lineTo(hx, hy)
                        recordSample(hRawX, hRawY, event.getHistoricalEventTime(h))
                    }
                }
                val dist = hypot(event.rawX - lastRawX, event.rawY - lastRawY)
                if (dist >= 4f) {
                    totalDistancePx += dist
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    drawPath.lineTo(event.x, event.y)
                    recordSample(event.rawX, event.rawY, SystemClock.uptimeMillis())
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP -> {
                recordSample(event.rawX, event.rawY, SystemClock.uptimeMillis())
                drawPath.reset()
                invalidate()

                if (totalDistancePx < 45f || samples.size < 2) {
                    samples.clear()
                    onCancelledTap()
                    return true
                }

                val normalized = ThrowPath.normalizeRecorded(samples)
                samples.clear()
                if (normalized != null) {
                    onThrowCaptured(normalized)
                } else {
                    onCancelledTap()
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                samples.clear()
                drawPath.reset()
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun recordSample(rawX: Float, rawY: Float, timeMs: Long) {
        if (screenWidth <= 0 || screenHeight <= 0) return
        samples.add(
            TouchSample(
                xRatio = (rawX / screenWidth).coerceIn(0.01f, 0.99f),
                yRatio = (rawY / screenHeight).coerceIn(0.01f, 0.99f),
                timeMs = timeMs
            )
        )
    }
}
