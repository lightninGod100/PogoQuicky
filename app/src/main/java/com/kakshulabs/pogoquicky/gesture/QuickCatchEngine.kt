package com.kakshulabs.pogoquicky.gesture

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import com.kakshulabs.pogoquicky.data.QuickyPrefs
import kotlin.random.Random

/**
 * Executes the two-finger Pokémon GO Quick Catch gesture:
 *   Stroke 1: Press bottom-right Ball icon -> drag left -> hold until throw finishes.
 *   Stroke 2: Execute recorded or preset throw path simultaneously (starts ~85ms after Stroke 1).
 *   Follow-up (optional): Quick dismiss tap ~130ms after release so the Run icon is immediately tappable.
 */
class QuickCatchEngine(
    private val service: AccessibilityService,
    private val prefs: QuickyPrefs
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    var isRunning: Boolean = false
        private set

    fun executeQuickCatch(
        throwPath: ThrowPath,
        screenWidth: Int,
        screenHeight: Int,
        onFinished: (Boolean) -> Unit
    ) {
        if (isRunning || throwPath.samples.size < 2) {
            onFinished(false)
            return
        }
        isRunning = true

        val jitterPx = if (prefs.humanize) 6f else 0f
        val jitterMs = if (prefs.humanize) 16L else 0L

        fun jPx(v: Float, max: Int): Float {
            if (jitterPx == 0f) return v.coerceIn(2f, max - 2f)
            val delta = (Random.nextFloat() * 2f - 1f) * jitterPx
            return (v + delta).coerceIn(2f, max - 2f)
        }

        val ballIconStartX = jPx(prefs.ballIconX * screenWidth, screenWidth)
        val ballIconStartY = jPx(prefs.ballIconY * screenHeight, screenHeight)
        val dragDistancePx = (screenWidth * 0.14f).coerceIn(80f, 220f)
        val ballIconHoldX = (ballIconStartX - dragDistancePx).coerceAtLeast(20f)
        val ballIconHoldY = (ballIconStartY + (if (prefs.humanize) (Random.nextFloat() * 10f - 5f) else 0f))
            .coerceIn(20f, screenHeight - 20f)

        val leadInMs = (85L + if (jitterMs > 0) Random.nextLong(-10, 15) else 0L).coerceAtLeast(60L)
        val totalThrowMs = throwPath.durationMs.coerceIn(100L, 2600L)

        // If the throw has a spin/windup phase + fast final flick (> 420ms), split into 2 chained
        // GestureDescriptions so the final release flick preserves its real fast speed.
        val flickWindowMs = 175L
        val shouldSplit = totalThrowMs > 420L && throwPath.samples.size >= 6

        if (!shouldSplit) {
            dispatchSinglePhase(
                throwPath = throwPath,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                ballStartX = ballIconStartX,
                ballStartY = ballIconStartY,
                ballHoldX = ballIconHoldX,
                ballHoldY = ballIconHoldY,
                leadInMs = leadInMs,
                throwDurationMs = totalThrowMs,
                jitterPx = jitterPx,
                onFinished = onFinished
            )
        } else {
            dispatchTwoPhase(
                throwPath = throwPath,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                ballStartX = ballIconStartX,
                ballStartY = ballIconStartY,
                ballHoldX = ballIconHoldX,
                ballHoldY = ballIconHoldY,
                leadInMs = leadInMs,
                splitTimeMs = (totalThrowMs - flickWindowMs).coerceAtLeast(150L),
                totalThrowMs = totalThrowMs,
                jitterPx = jitterPx,
                onFinished = onFinished
            )
        }
    }

    private fun dispatchSinglePhase(
        throwPath: ThrowPath,
        screenWidth: Int,
        screenHeight: Int,
        ballStartX: Float,
        ballStartY: Float,
        ballHoldX: Float,
        ballHoldY: Float,
        leadInMs: Long,
        throwDurationMs: Long,
        jitterPx: Float,
        onFinished: (Boolean) -> Unit
    ) {
        val holdTotalMs = leadInMs + throwDurationMs + 45L

        val ballPath = Path().apply {
            moveTo(ballStartX, ballStartY)
            // Drag left quickly, then hold nearly stationary until throw completes
            lineTo(ballHoldX, ballHoldY)
            lineTo(ballHoldX - 1f, ballHoldY)
        }

        val throwAndroidPath = buildAndroidPath(throwPath.samples, screenWidth, screenHeight, jitterPx)

        val stroke1 = GestureDescription.StrokeDescription(ballPath, 0L, holdTotalMs)
        val stroke2 = GestureDescription.StrokeDescription(throwAndroidPath, leadInMs, throwDurationMs)

        val gesture = GestureDescription.Builder()
            .addStroke(stroke1)
            .addStroke(stroke2)
            .build()

        val dispatched = service.dispatchGesture(
            gesture,
            object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    handlePostThrow(screenWidth, screenHeight, onFinished)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    isRunning = false
                    onFinished(false)
                }
            },
            null
        )

        if (!dispatched) {
            isRunning = false
            onFinished(false)
        }
    }

    private fun dispatchTwoPhase(
        throwPath: ThrowPath,
        screenWidth: Int,
        screenHeight: Int,
        ballStartX: Float,
        ballStartY: Float,
        ballHoldX: Float,
        ballHoldY: Float,
        leadInMs: Long,
        splitTimeMs: Long,
        totalThrowMs: Long,
        jitterPx: Float,
        onFinished: (Boolean) -> Unit
    ) {
        val t0 = throwPath.samples.first().timeMs
        val splitIdx = throwPath.samples.indexOfFirst { (it.timeMs - t0) >= splitTimeMs }
            .takeIf { it in 2 until throwPath.samples.lastIndex }
            ?: (throwPath.samples.size * 2 / 3)

        val phase1Samples = throwPath.samples.subList(0, splitIdx + 1)
        val phase2Samples = throwPath.samples.subList(splitIdx, throwPath.samples.size)

        val phase1ThrowMs = (phase1Samples.last().timeMs - phase1Samples.first().timeMs).coerceIn(100L, 2200L)
        val phase2ThrowMs = (phase2Samples.last().timeMs - phase2Samples.first().timeMs).coerceIn(70L, 240L)

        // Use ONE shared jitter offset across Phase 1 and Phase 2 so continueStroke() start == Phase 1 end!
        val sharedOffsetX = if (jitterPx > 0f) (Random.nextFloat() * 2f - 1f) * jitterPx else 0f
        val sharedOffsetY = if (jitterPx > 0f) (Random.nextFloat() * 2f - 1f) * jitterPx else 0f

        // Phase 1: Ball icon drags left & stays held (willContinue=true), Throw winds up (willContinue=true)
        val ballPhase1Path = Path().apply {
            moveTo(ballStartX, ballStartY)
            lineTo(ballHoldX, ballHoldY)
        }
        val throwPhase1Path = buildAndroidPathWithOffset(phase1Samples, screenWidth, screenHeight, sharedOffsetX, sharedOffsetY)

        val phase1TotalMs = leadInMs + phase1ThrowMs
        val ballStroke1 = GestureDescription.StrokeDescription(ballPhase1Path, 0L, phase1TotalMs, true)
        val throwStroke1 = GestureDescription.StrokeDescription(throwPhase1Path, leadInMs, phase1ThrowMs, true)

        val gesture1 = GestureDescription.Builder()
            .addStroke(ballStroke1)
            .addStroke(throwStroke1)
            .build()

        val dispatched1 = service.dispatchGesture(
            gesture1,
            object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    // Phase 2: Continue holding Ball icon slightly past release + fast flick release
                    val ballPhase2Path = Path().apply {
                        moveTo(ballHoldX, ballHoldY)
                        lineTo(ballHoldX - 1f, ballHoldY)
                    }
                    val throwPhase2Path = buildAndroidPathWithOffset(phase2Samples, screenWidth, screenHeight, sharedOffsetX, sharedOffsetY)

                    val ballStroke2 = ballStroke1.continueStroke(ballPhase2Path, 0L, phase2ThrowMs + 40L, false)
                    val throwStroke2 = throwStroke1.continueStroke(throwPhase2Path, 0L, phase2ThrowMs, false)

                    val gesture2 = GestureDescription.Builder()
                        .addStroke(ballStroke2)
                        .addStroke(throwStroke2)
                        .build()

                    val dispatched2 = service.dispatchGesture(
                        gesture2,
                        object : AccessibilityService.GestureResultCallback() {
                            override fun onCompleted(gd: GestureDescription?) {
                                handlePostThrow(screenWidth, screenHeight, onFinished)
                            }

                            override fun onCancelled(gd: GestureDescription?) {
                                isRunning = false
                                onFinished(false)
                            }
                        },
                        null
                    )
                    if (!dispatched2) {
                        isRunning = false
                        onFinished(false)
                    }
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    isRunning = false
                    onFinished(false)
                }
            },
            null
        )

        if (!dispatched1) {
            isRunning = false
            onFinished(false)
        }
    }

    fun tapRunIcon(
        screenWidth: Int,
        screenHeight: Int,
        onFinished: (Boolean) -> Unit = {}
    ) {
        val rx = (prefs.runIconX * screenWidth + if (prefs.humanize) (Random.nextFloat() * 10f - 5f) else 0f)
            .coerceIn(10f, screenWidth - 10f)
        val ry = (prefs.runIconY * screenHeight + if (prefs.humanize) (Random.nextFloat() * 10f - 5f) else 0f)
            .coerceIn(10f, screenHeight - 10f)

        dispatchSingleTap(rx, ry, onFinished)
    }

    private fun handlePostThrow(
        screenWidth: Int,
        screenHeight: Int,
        onFinished: (Boolean) -> Unit
    ) {
        if (!prefs.autoDismissTray && !prefs.autoRunAfterThrow) {
            isRunning = false
            onFinished(true)
            return
        }

        // Wait ~360ms for the Poké Ball tray slide-up animation to finish, then tap empty space to close it.
        val dismissDelayMs = 360L + if (prefs.humanize) Random.nextLong(-15, 30) else 0L
        mainHandler.postDelayed({
            val afterDismiss: () -> Unit = {
                if (prefs.autoRunAfterThrow) {
                    // Wait ~950ms more (~1.35s after release) so the Pokémon is inside the ball, then tap Run icon.
                    val runDelayMs = 950L + if (prefs.humanize) Random.nextLong(-30, 50) else 0L
                    mainHandler.postDelayed({
                        tapRunIcon(screenWidth, screenHeight) {
                            isRunning = false
                            onFinished(true)
                        }
                    }, runDelayMs)
                } else {
                    isRunning = false
                    onFinished(true)
                }
            }

            if (prefs.autoDismissTray) {
                val dx = (prefs.dismissX * screenWidth + if (prefs.humanize) (Random.nextFloat() * 14f - 7f) else 0f)
                    .coerceIn(10f, screenWidth - 10f)
                val dy = (prefs.dismissY * screenHeight + if (prefs.humanize) (Random.nextFloat() * 14f - 7f) else 0f)
                    .coerceIn(10f, screenHeight - 10f)
                dispatchSingleTap(dx, dy) { afterDismiss() }
            } else {
                afterDismiss()
            }
        }, dismissDelayMs)
    }

    private fun dispatchSingleTap(
        x: Float,
        y: Float,
        onFinished: (Boolean) -> Unit
    ) {
        val tapPath = Path().apply {
            moveTo(x, y)
            lineTo(x + 1f, y + 1f)
        }
        val tapGesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(tapPath, 0L, 45L))
            .build()

        val dispatched = service.dispatchGesture(
            tapGesture,
            object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    onFinished(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    onFinished(false)
                }
            },
            null
        )
        if (!dispatched) {
            onFinished(false)
        }
    }

    private fun buildAndroidPath(
        samples: List<TouchSample>,
        screenWidth: Int,
        screenHeight: Int,
        jitterPx: Float
    ): Path {
        val offsetX = if (jitterPx > 0f) (Random.nextFloat() * 2f - 1f) * jitterPx else 0f
        val offsetY = if (jitterPx > 0f) (Random.nextFloat() * 2f - 1f) * jitterPx else 0f
        return buildAndroidPathWithOffset(samples, screenWidth, screenHeight, offsetX, offsetY)
    }

    private fun buildAndroidPathWithOffset(
        samples: List<TouchSample>,
        screenWidth: Int,
        screenHeight: Int,
        offsetX: Float,
        offsetY: Float
    ): Path {
        val path = Path()
        val first = samples.first()
        path.moveTo(
            (first.xRatio * screenWidth + offsetX).coerceIn(2f, screenWidth - 2f),
            (first.yRatio * screenHeight + offsetY).coerceIn(2f, screenHeight - 2f)
        )
        for (i in 1 until samples.size) {
            val s = samples[i]
            path.lineTo(
                (s.xRatio * screenWidth + offsetX).coerceIn(2f, screenWidth - 2f),
                (s.yRatio * screenHeight + offsetY).coerceIn(2f, screenHeight - 2f)
            )
        }
        return path
    }
}
