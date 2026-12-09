package com.kakshulabs.pogoquicky.ui.kit

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.TextView

object Motion {
    const val FAST = 120L
    const val BASE = 220L
    const val SLOW = 320L

    val STANDARD = PathInterpolator(0.2f, 0f, 0f, 1f)
    val DECELERATE = PathInterpolator(0.22f, 1f, 0.36f, 1f)
    val ACCELERATE = PathInterpolator(0.55f, 0f, 1f, 0.45f)
    val OVERSHOOT = OvershootInterpolator(1.4f)

    fun animatorsEnabled(): Boolean = ValueAnimator.areAnimatorsEnabled()
}

@SuppressLint("ClickableViewAccessibility")
fun View.attachPressScale(scaleTo: Float = 0.97f) {
    setOnTouchListener { v, event ->
        if (!Motion.animatorsEnabled()) return@setOnTouchListener false
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                v.animate().cancel()
                v.animate()
                    .scaleX(scaleTo)
                    .scaleY(scaleTo)
                    .setDuration(100L)
                    .setInterpolator(Motion.STANDARD)
                    .start()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                v.animate().cancel()
                v.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(240L)
                    .setInterpolator(Motion.OVERSHOOT)
                    .start()
            }
        }
        false
    }
}

fun View.shakeHorizontal(distanceDp: Float = 4f) {
    if (!Motion.animatorsEnabled()) return
    val d = distanceDp * resources.displayMetrics.density
    ObjectAnimator.ofFloat(this, View.TRANSLATION_X, 0f, -d, d, -d * 0.6f, d * 0.6f, 0f).apply {
        duration = 240L
        start()
    }
}

fun TextView.slideNumericText(newText: String, goingUp: Boolean) {
    if (text?.toString() == newText) return
    if (!Motion.animatorsEnabled()) {
        text = newText
        return
    }
    val dy = 8f * resources.displayMetrics.density * if (goingUp) -1f else 1f
    animate().cancel()
    animate()
        .alpha(0f)
        .translationY(dy)
        .setDuration(90L)
        .setInterpolator(Motion.ACCELERATE)
        .withEndAction {
            text = newText
            translationY = -dy
            animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(130L)
                .setInterpolator(Motion.DECELERATE)
                .start()
        }
        .start()
}
