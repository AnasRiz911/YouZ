package me.anasrizz.youz

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.widget.Button
import android.widget.LinearLayout

object Ui {
    val BG = Color.parseColor("#14121F")
    val CARD = Color.parseColor("#1F1C30")
    val ACCENT = Color.parseColor("#2EE6C5")

    fun round(color: Int, radius: Float = 72f) = GradientDrawable().apply { setColor(color); cornerRadius = radius }

    fun button(context: Context, label: String, run: () -> Unit) = Button(context).apply {
        text = label
        isAllCaps = false
        textSize = 16f
        setTextColor(BG)
        stateListAnimator = null
        setPadding(48, 24, 48, 24)
        background = RippleDrawable(ColorStateList.valueOf(Color.WHITE), round(ACCENT), null)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 8, 0, 8) }
        setOnClickListener {
            animate().scaleX(.94f).scaleY(.94f).setDuration(80)
                .withEndAction { animate().scaleX(1f).scaleY(1f).setDuration(120); run() }
        }
    }
}
