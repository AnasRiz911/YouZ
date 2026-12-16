package me.anasrizz.youz

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.view.Gravity
import android.widget.TextView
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

    /** Floating pill navigation shared by every screen. */
    fun dock(activity: Activity, current: String) = LinearLayout(activity).apply {
        background = round(CARD, 200f)
        elevation = 16f
        setPadding(12, 12, 12, 12)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(32, 12, 32, 24) }
        fun web(url: String?) = activity.startActivity(Intent(activity, MainActivity::class.java).putExtra("url", url))
        val items = listOf<Pair<String, () -> Unit>>(
            "Home" to { web(if (current == "Home") "https://m.youtube.com/" else null) },
            "Subs" to { web("https://m.youtube.com/feed/subscriptions") },
            "You" to { web("https://m.youtube.com/feed/library") },
            "Offline" to { activity.startActivity(Intent(activity, OfflineActivity::class.java)) },
            "YouZ" to { activity.startActivity(Intent(activity, MenuActivity::class.java)) })
        val tabs = items.map { (label, _) -> TextView(activity).apply { text = label; gravity = Gravity.CENTER; setPadding(0, 28, 0, 28) } }
        fun select(tab: TextView) = tabs.forEach {
            it.setTextColor(if (it == tab) BG else Color.WHITE)
            it.background = if (it == tab) round(ACCENT, 200f) else null
        }
        tabs.forEachIndexed { i, tab ->
            addView(tab, LinearLayout.LayoutParams(0, -2, 1f))
            if (items[i].first == current) select(tab)
            tab.setOnClickListener {
                if (current == "Home") select(tab)
                tab.scaleX = .8f
                tab.scaleY = .8f
                tab.animate().scaleX(1f).scaleY(1f).setDuration(200)
                items[i].second()
            }
        }
    }

    fun withDock(activity: Activity, current: String, content: android.view.View) = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        fitsSystemWindows = true
        setBackgroundColor(BG)
        addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        addView(dock(activity, current))
    }
}
