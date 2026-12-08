package com.kakshulabs.pogoquicky.overlay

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
import com.kakshulabs.pogoquicky.gesture.ThrowPath
import com.kakshulabs.pogoquicky.gesture.ThrowPreset
import com.kakshulabs.pogoquicky.gesture.TouchSample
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
            resetTargetForPreset(value)
            updateColors()
            invalidate()
        }

    // Draggable & resizable target catch ring (local canvas coordinates)
    private var targetX: Float = screenWidth * 0.50f
    private var targetY: Float = screenHeight * 0.48f - topOffsetPx
    private var outerRadius: Float = screenWidth * 0.115f
    private var isDraggingTarget: Boolean = false
    private val minusRect = RectF()
    private val plusRect = RectF()

    private fun resetTargetForPreset(preset: ThrowPreset?) {
        val (yRatio, rRatio) = if (preset == null) {
            0.48f to 0.115f
        } else {
            val frac = ((preset.index - 1).toFloat() / (ThrowPreset.MAX_SLOTS - 1).toFloat()).coerceIn(0f, 1f)
            val y = 0.55f - 0.18f * frac // 0.55 (close) -> 0.37 (very far)
            val r = 0.14f - 0.055f * frac // 0.14 (large) -> 0.085 (small)
            y to r
        }
        targetX = screenWidth * 0.50f
        targetY = screenHeight * yRatio - topOffsetPx
        outerRadius = screenWidth * rRatio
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
            "● REC ${it.displayName.uppercase()}  ·  Drag ring, then flick"
        } ?: "● AIM READY  ·  Drag ring or flick to throw"

        val textWidth = bannerTextPaint.measureText(label)
        val cx = width / 2f
        val pillTop = 18f
        val pillRect = RectF(cx - textWidth / 2f - 32f, pillTop, cx + textWidth / 2f + 32f, pillTop + 62f)
        canvas.drawRoundRect(pillRect, 31f, 31f, bannerBgPaint)
        canvas.drawRoundRect(pillRect, 31f, 31f, bannerStrokePaint)
        canvas.drawText(label, cx, pillTop + 42f, bannerTextPaint)

        // Draw draggable & resizable Pokémon catch-ring target guide
        drawTargetRings(canvas)

        // Dual-layer glowing finger trail
        if (!drawPath.isEmpty) {
            canvas.drawPath(drawPath, trailGlowPaint)
            canvas.drawPath(drawPath, trailCorePaint)
        }
    }

    private fun drawTargetRings(canvas: Canvas) {
        val isRec = recordingPreset != null
        val outerR = outerRadius

        // Highlight ring brighter when actively dragging or recording
        ringOuterPaint.alpha = when {
            isDraggingTarget -> 255
            isRec -> 205
            else -> 125
        }
        ringGreatPaint.alpha = if (isRec || isDraggingTarget) 185 else 95
        ringExcellentPaint.alpha = if (isRec || isDraggingTarget) 220 else 105
        ringCrossPaint.alpha = if (isRec || isDraggingTarget) 140 else 70

        // Outer white ring, Great (~55%) ring, Excellent (~28%) bullseye
        canvas.drawCircle(targetX, targetY, outerR, ringOuterPaint)
        canvas.drawCircle(targetX, targetY, outerR * 0.55f, ringGreatPaint)
        canvas.drawCircle(targetX, targetY, outerR * 0.28f, ringExcellentPaint)

        // Subtle center crosshair ticks
        canvas.drawLine(targetX - 18f, targetY, targetX + 18f, targetY, ringCrossPaint)
        canvas.drawLine(targetX, targetY - 18f, targetX, targetY + 18f, ringCrossPaint)

        // Compact resize chips ( −  TARGET  + ) above the ring
        val chipY = (targetY - outerR - 34f).coerceAtLeast(108f)
        val chipSize = 44f
        minusRect.set(targetX - 108f, chipY - chipSize / 2f, targetX - 108f + chipSize, chipY + chipSize / 2f)
        plusRect.set(targetX + 108f - chipSize, chipY - chipSize / 2f, targetX + 108f, chipY + chipSize / 2f)

        canvas.drawRoundRect(minusRect, 14f, 14f, bannerBgPaint)
        canvas.drawRoundRect(plusRect, 14f, 14f, bannerBgPaint)
        hintTextPaint.color = Color.parseColor("#EEFFFFFF")
        hintTextPaint.textSize = 30f
        canvas.drawText("−", minusRect.centerX(), minusRect.centerY() + 10f, hintTextPaint)
        canvas.drawText("+", plusRect.centerX(), plusRect.centerY() + 10f, hintTextPaint)

        hintTextPaint.textSize = 22f
        hintTextPaint.color = if (isDraggingTarget) Color.parseColor("#FF22D3EE") else Color.parseColor("#DDFFFFFF")
        canvas.drawText("DRAG", targetX, chipY + 8f, hintTextPaint)

        // Subtle Poké Ball start-position ring so user knows where to place their thumb
        val startX = screenWidth * ballStartXRatio
        val startY = screenHeight * ballStartYRatio - topOffsetPx
        val startR = screenWidth * 0.085f
        startBallPaint.color = if (isRec) Color.parseColor("#99F59E0B") else Color.parseColor("#6622D3EE")
        canvas.drawCircle(startX, startY, startR, startBallPaint)
        if (isRec) {
            hintTextPaint.textSize = 22f
            hintTextPaint.color = Color.parseColor("#DDF59E0B")
            canvas.drawText("START HERE", startX, startY + startR + 28f, hintTextPaint)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                // Check resize buttons first
                if (minusRect.contains(event.x, event.y)) {
                    outerRadius = (outerRadius - screenWidth * 0.015f).coerceAtLeast(screenWidth * 0.055f)
                    invalidate()
                    return true
                }
                if (plusRect.contains(event.x, event.y)) {
                    outerRadius = (outerRadius + screenWidth * 0.015f).coerceAtMost(screenWidth * 0.24f)
                    invalidate()
                    return true
                }

                // Check if user grabbed inside the target ring to reposition it
                val distToTarget = hypot(event.x - targetX, event.y - targetY)
                if (distToTarget <= outerRadius + 16f) {
                    isDraggingTarget = true
                    invalidate()
                    return true
                }

                isDraggingTarget = false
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
                if (isDraggingTarget) {
                    targetX = event.x.coerceIn(outerRadius + 12f, (width - outerRadius - 12f).coerceAtLeast(outerRadius + 12f))
                    targetY = event.y.coerceIn(110f + outerRadius, (height - outerRadius - 12f).coerceAtLeast(120f))
                    invalidate()
                    return true
                }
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
                if (isDraggingTarget) {
                    isDraggingTarget = false
                    invalidate()
                    return true
                }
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
                isDraggingTarget = false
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
