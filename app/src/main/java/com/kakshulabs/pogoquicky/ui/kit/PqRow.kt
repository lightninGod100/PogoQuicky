package com.kakshulabs.pogoquicky.ui.kit

import android.content.Context
import android.content.res.ColorStateList
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat
import com.kakshulabs.pogoquicky.R

class PqRow @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val iconTile: FrameLayout
    private val iconView: ImageView
    private val titleView: TextView
    private val subContainer: LinearLayout
    private val statusDot: View
    private val subtitleView: TextView
    private val trailingContainer: LinearLayout
    private var readyForChildren = false

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val padH = resources.getDimensionPixelSize(R.dimen.row_pad_h)
        val padV = resources.getDimensionPixelSize(R.dimen.row_pad_v)
        setPaddingRelative(padH, padV, padH, padV)
        minimumHeight = resources.getDimensionPixelSize(R.dimen.row_min_height)

        val outValue = TypedValue()
        context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)
        setBackgroundResource(outValue.resourceId)
        isClickable = true
        isFocusable = true

        LayoutInflater.from(context).inflate(R.layout.view_pq_row, this, true)
        iconTile = findViewById(R.id.pqRowIconTile)
        iconView = findViewById(R.id.pqRowIcon)
        titleView = findViewById(R.id.pqRowTitle)
        subContainer = findViewById(R.id.pqRowSubContainer)
        statusDot = findViewById(R.id.pqRowStatusDot)
        subtitleView = findViewById(R.id.pqRowSubtitle)
        trailingContainer = findViewById(R.id.pqRowTrailing)
        readyForChildren = true

        if (attrs != null) {
            val ta = context.obtainStyledAttributes(attrs, R.styleable.PqRow)
            try {
                val iconRes = ta.getResourceId(R.styleable.PqRow_pqIcon, 0)
                if (iconRes != 0) iconView.setImageResource(iconRes)

                titleView.text = ta.getString(R.styleable.PqRow_pqTitle).orEmpty()

                val subtitle = ta.getString(R.styleable.PqRow_pqSubtitle)
                setSubtitle(subtitle)

                val destructive = ta.getBoolean(R.styleable.PqRow_pqDestructive, false)
                if (destructive) {
                    iconTile.setBackgroundResource(R.drawable.bg_icon_tile_danger)
                    val danger = ContextCompat.getColor(context, R.color.danger)
                    iconView.imageTintList = ColorStateList.valueOf(danger)
                    titleView.setTextColor(danger)
                }
            } finally {
                ta.recycle()
            }
        }
    }

    override fun addView(child: View?, index: Int, params: ViewGroup.LayoutParams?) {
        if (readyForChildren && child != null) {
            trailingContainer.addView(child, params)
            if (child is SwitchCompat) {
                setOnClickListener {
                    child.toggle()
                }
            }
        } else {
            super.addView(child, index, params)
        }
    }

    fun setSubtitle(text: String?) {
        if (text.isNullOrBlank()) {
            subContainer.visibility = View.GONE
            minimumHeight = resources.getDimensionPixelSize(R.dimen.row_min_height_single)
        } else {
            subtitleView.text = text
            subContainer.visibility = View.VISIBLE
            minimumHeight = resources.getDimensionPixelSize(R.dimen.row_min_height)
        }
    }

    fun setStatusDot(@ColorRes colorRes: Int?) {
        if (colorRes == null) {
            statusDot.visibility = View.GONE
        } else {
            statusDot.visibility = View.VISIBLE
            statusDot.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(context, colorRes))
        }
    }

    fun flashRippleTwice() {
        isPressed = true
        postDelayed({
            isPressed = false
            postDelayed({
                isPressed = true
                postDelayed({ isPressed = false }, 180L)
            }, 140L)
        }, 180L)
    }
}
