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
 * Styled with subtle viewfinder corner brackets, frosted pill status bar, and dual-layer neon trail.
 */
class ThrowCaptureView(
    context: Context,
    private val screenWidth: Int,
    private val screenHeight: Int,
    private val topOffsetPx: Int,
    private val ballStartXRatio: Float,
    private val ballStartYRatio: Float,
    private val onThrowCaptured: (ThrowPath) -> Unit,
    private val onCancelledTap: () -> Unit
) : View(context) {

    var recordingPreset: ThrowPreset? = null
        set(value) {
            field = value
            updateColors()
            invalidate()
        }

    private val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#AA22D3EE")
    }

    private val trailGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 22f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#4422D3EE")
    }

    private val trailCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 8f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#EEECFEFF")
    }

    private val bannerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#DD0B1120")
    }

    private val bannerStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Color.parseColor("#6622D3EE")
    }

    private val bannerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#22D3EE")
        textSize = 34f
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }

    private val ringOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
        color = Color.parseColor("#AAFFFFFF")
    }

    private val ringGreatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        color = Color.parseColor("#9910B981")
    }

    private val ringExcellentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#BBF59E0B")
    }

    private val ringCrossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Color.parseColor("#66FFFFFF")
    }

    private val startBallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        color = Color.parseColor("#7722D3EE")
    }

    private val hintTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CCFFFFFF")
        textSize = 24f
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
        bracketPaint.color = (accent and 0x00FFFFFF) or 0xAA000000.toInt()
        trailGlowPaint.color = (accent and 0x00FFFFFF) or 0x44000000
        bannerStrokePaint.color = (accent and 0x00FFFFFF) or 0x66000000
        bannerTextPaint.color = accent
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // Pro camera-viewfinder corner brackets instead of a harsh full box
        val pad = 18f
        val len = 54f
        val w = width.toFloat()
        val h = height.toFloat()
        // Top-left
        canvas.drawLine(pad, pad, pad + len, pad, bracketPaint)
        canvas.drawLine(pad, pad, pad, pad + len, bracketPaint)
        // Top-right
        canvas.drawLine(w - pad, pad, w - pad - len, pad, bracketPaint)
        canvas.drawLine(w - pad, pad, w - pad, pad + len, bracketPaint)
        // Bottom-left
        canvas.drawLine(pad, h - pad, pad + len, h - pad, bracketPaint)
        canvas.drawLine(pad, h - pad, pad, h - pad - len, bracketPaint)
        // Bottom-right
        canvas.drawLine(w - pad, h - pad, w - pad - len, h - pad, bracketPaint)
        canvas.drawLine(w - pad, h - pad, w - pad, h - pad - len, bracketPaint)

        // Frosted pill banner at top of capture area
        val label = recordingPreset?.let {
            "● REC ${it.displayName.uppercase()}  ·  Aim at ring & flick"
        } ?: "● AIM READY  ·  Flick to Quick Catch"

        val textWidth = bannerTextPaint.measureText(label)
        val cx = width / 2f
        val pillTop = 18f
        val pillRect = RectF(cx - textWidth / 2f - 32f, pillTop, cx + textWidth / 2f + 32f, pillTop + 62f)
        canvas.drawRoundRect(pillRect, 31f, 31f, bannerBgPaint)
        canvas.drawRoundRect(pillRect, 31f, 31f, bannerStrokePaint)
        canvas.drawText(label, cx, pillTop + 42f, bannerTextPaint)

        // Draw Pokémon catch-ring target guide (outer white, Great green, Excellent amber)
        drawTargetRings(canvas)

        // Dual-layer glowing finger trail
        if (!drawPath.isEmpty) {
            canvas.drawPath(drawPath, trailGlowPaint)
            canvas.drawPath(drawPath, trailCorePaint)
        }
    }

    private fun drawTargetRings(canvas: Canvas) {
        val isRec = recordingPreset != null
        val (targetYRatio, outerRadiusRatio) = when (recordingPreset) {
            ThrowPreset.CLOSE -> 0.53f to 0.135f
            ThrowPreset.MID -> 0.48f to 0.115f
            ThrowPreset.FAR -> 0.42f to 0.095f
            null -> 0.48f to 0.115f
        }

        val targetX = screenWidth * 0.50f
        val targetY = screenHeight * targetYRatio - topOffsetPx
        val outerR = screenWidth * outerRadiusRatio

        // Slightly more prominent in REC mode so user can target accurately while recording
        ringOuterPaint.alpha = if (isRec) 195 else 105
        ringGreatPaint.alpha = if (isRec) 175 else 85
        ringExcellentPaint.alpha = if (isRec) 210 else 95
        ringCrossPaint.alpha = if (isRec) 120 else 60

        // Outer white ring, Great (~55%) ring, Excellent (~28%) bullseye
        canvas.drawCircle(targetX, targetY, outerR, ringOuterPaint)
        canvas.drawCircle(targetX, targetY, outerR * 0.55f, ringGreatPaint)
        canvas.drawCircle(targetX, targetY, outerR * 0.28f, ringExcellentPaint)

        // Subtle center crosshair ticks
        canvas.drawLine(targetX - 18f, targetY, targetX + 18f, targetY, ringCrossPaint)
        canvas.drawLine(targetX, targetY - 18f, targetX, targetY + 18f, ringCrossPaint)

        if (isRec) {
            hintTextPaint.color = Color.parseColor("#DDFFFFFF")
            canvas.drawText("TARGET", targetX, targetY - outerR - 14f, hintTextPaint)
        }

        // Subtle Poké Ball start-position ring so user knows where to place their thumb
        val startX = screenWidth * ballStartXRatio
        val startY = screenHeight * ballStartYRatio - topOffsetPx
        val startR = screenWidth * 0.085f
        startBallPaint.color = if (isRec) Color.parseColor("#99F59E0B") else Color.parseColor("#6622D3EE")
        canvas.drawCircle(startX, startY, startR, startBallPaint)
        if (isRec) {
            hintTextPaint.color = Color.parseColor("#DDF59E0B")
            canvas.drawText("START HERE", startX, startY + startR + 30f, hintTextPaint)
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
                for (h in 0 until event.historySize) {
                    val hx = event.getHistoricalX(h)
                    val hy = event.getHistoricalY(h)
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
