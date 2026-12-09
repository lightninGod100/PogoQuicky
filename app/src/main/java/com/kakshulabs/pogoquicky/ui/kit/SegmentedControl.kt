package com.kakshulabs.pogoquicky.ui.kit

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.widget.TextViewCompat
import com.kakshulabs.pogoquicky.R

class SegmentedControl @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    data class Option(val id: String, val label: String, @DrawableRes val iconRes: Int)

    private val trackPad = dp(3)
    private val thumbView: View
    private val rowContainer: LinearLayout
    private var options: List<Option> = emptyList()
    private val segmentViews = mutableListOf<Pair<ImageView, TextView>>()
    private var selectedIndex: Int = 0
    private var listener: ((Int, Option) -> Unit)? = null

    init {
        setBackgroundResource(R.drawable.bg_segment_track)
        setPadding(trackPad, trackPad, trackPad, trackPad)
        minimumHeight = dp(38)

        thumbView = View(context).apply {
            setBackgroundResource(R.drawable.bg_segment_thumb)
            elevation = resources.getDimension(R.dimen.segment_thumb_elevation)
            layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT)
        }
        addView(thumbView)

        rowContainer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }
        addView(rowContainer)
    }

    fun setOptions(items: List<Option>, initialIndex: Int = 0, onSelect: (Int, Option) -> Unit) {
        options = items
        selectedIndex = initialIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        listener = onSelect
        rowContainer.removeAllViews()
        segmentViews.clear()

        items.forEachIndexed { idx, opt ->
            val seg = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                isClickable = true
                isFocusable = true
                layoutParams = LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener {
                    if (selectedIndex != idx) {
                        Haptics.tick(this)
                        setSelectedIndex(idx, animate = true)
                        listener?.invoke(idx, opt)
                    }
                }
            }

            val iv = ImageView(context).apply {
                setImageResource(opt.iconRes)
                layoutParams = LinearLayout.LayoutParams(dp(16), dp(16))
            }
            val tv = TextView(context).apply {
                text = opt.label
                TextViewCompat.setTextAppearance(this, R.style.TextAppearance_PQ_Subhead)
                layoutParams = LinearLayout.LayoutParams(
                    LayoutParams.WRAP_CONTENT,
                    LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(6) }
            }
            seg.addView(iv)
            seg.addView(tv)
            rowContainer.addView(seg)
            segmentViews.add(iv to tv)
        }

        applySelectionVisuals(animate = false)
        post { positionThumb(animate = false) }
    }

    fun setSelectedIndex(index: Int, animate: Boolean) {
        if (options.isEmpty()) return
        val clamped = index.coerceIn(0, options.lastIndex)
        if (selectedIndex == clamped && animate) return
        selectedIndex = clamped
        applySelectionVisuals(animate)
        positionThumb(animate)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        positionThumb(animate = false)
    }

    private fun positionThumb(animate: Boolean) {
        if (options.isEmpty() || width <= 0) return
        val usableW = (width - trackPad * 2).coerceAtLeast(0)
        val segW = usableW / options.size
        val lp = thumbView.layoutParams as LayoutParams
        if (lp.width != segW) {
            lp.width = segW
            thumbView.layoutParams = lp
        }
        val targetX = (selectedIndex * segW).toFloat()
        if (animate && Motion.animatorsEnabled()) {
            thumbView.animate().cancel()
            thumbView.animate()
                .translationX(targetX)
                .setDuration(260L)
                .setInterpolator(Motion.DECELERATE)
                .start()
        } else {
            thumbView.translationX = targetX
        }
    }

    private fun applySelectionVisuals(animate: Boolean) {
        val activeColor = ContextCompat.getColor(context, R.color.text_primary)
        val inactiveColor = ContextCompat.getColor(context, R.color.text_secondary)

        segmentViews.forEachIndexed { idx, (iv, tv) ->
            val target = if (idx == selectedIndex) activeColor else inactiveColor
            if (animate && Motion.animatorsEnabled()) {
                val start = tv.currentTextColor
                ValueAnimator.ofObject(ArgbEvaluator(), start, target).apply {
                    duration = 180L
                    addUpdateListener { anim ->
                        val c = anim.animatedValue as Int
                        tv.setTextColor(c)
                        iv.imageTintList = ColorStateList.valueOf(c)
                    }
                    start()
                }
            } else {
                tv.setTextColor(target)
                iv.imageTintList = ColorStateList.valueOf(target)
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
