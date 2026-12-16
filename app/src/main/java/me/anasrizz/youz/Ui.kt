package me.anasrizz.youz

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.view.Gravity
import android.widget.TextView
import android.widget.ImageView
import android.os.Build
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.widget.Button
import android.widget.LinearLayout

object Ui {
    var BG = Color.parseColor("#141318")
        private set
    var CARD = Color.parseColor("#211F26")
        private set
    var TONAL = Color.parseColor("#36343B")
        private set
    var ACCENT = Color.parseColor("#D0BCFF")
        private set
    var ON_ACCENT = Color.parseColor("#381E72")
        private set

    /** Android 12 and newer: take the palette from the wallpaper. */
    fun load(context: Context) {
        if (Build.VERSION.SDK_INT < 31) return
        BG = context.getColor(android.R.color.system_neutral1_900)
        CARD = context.getColor(android.R.color.system_neutral1_800)
        TONAL = context.getColor(android.R.color.system_neutral2_700)
        ACCENT = context.getColor(android.R.color.system_accent1_200)
        ON_ACCENT = context.getColor(android.R.color.system_accent1_800)
    }

    /** A settings row. Neighbouring rows are joined into one card by group(). */
    fun row(context: Context, label: String, run: () -> Unit) = button(context, label, run).apply {
        setTextColor(Color.WHITE)
        gravity = Gravity.CENTER_VERTICAL or Gravity.START
        setPadding(56, 44, 56, 44)
        tag = "row"
    }

    fun group(box: LinearLayout) {
        for (i in 0 until box.childCount) {
            val view = box.getChildAt(i)
            if (view.tag != "row") continue
            val top = if (box.getChildAt(i - 1)?.tag == "row") 12f else 64f
            val bottom = if (box.getChildAt(i + 1)?.tag == "row") 12f else 64f
            val shape = round(CARD).apply { cornerRadii = floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom) }
            view.background = RippleDrawable(ColorStateList.valueOf(TONAL), shape, null)
            view.layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 3, 0, 3) }
        }
    }

    fun round(color: Int, radius: Float = 72f) = GradientDrawable().apply { setColor(color); cornerRadius = radius }

    fun field(edit: android.widget.EditText) = edit.apply {
        background = round(TONAL, 56f)
        setPadding(48, 36, 48, 36)
        setTextColor(Color.WHITE)
        setHintTextColor(Color.LTGRAY)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 8, 0, 8) }
    }

    fun toggle(view: android.widget.Switch) = view.apply {
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        thumbTintList = ColorStateList(states, intArrayOf(ACCENT, Color.LTGRAY))
        trackTintList = ColorStateList(states, intArrayOf(ACCENT, Color.GRAY))
        setTextColor(Color.WHITE)
    }

    fun button(context: Context, label: String, run: () -> Unit) = Button(context).apply {
        val quiet = label !in listOf("Update now", "Add MP3 files", "Install", "Save", "Play")
        text = label
        isAllCaps = false
        textSize = 16f
        setTextColor(if (quiet) ACCENT else ON_ACCENT)
        stateListAnimator = null
        setPadding(48, 24, 48, 24)
        background = RippleDrawable(ColorStateList.valueOf(Color.WHITE), round(if (quiet) TONAL else ACCENT), null)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 8, 0, 8) }
        setOnClickListener {
            scaleX = .95f
            scaleY = .95f
            animate().scaleX(1f).scaleY(1f).setDuration(150)
            run()
        }
    }

    /** Floating navigation shared by every screen. */
    fun dock(activity: Activity, current: String) = LinearLayout(activity).apply {
        load(activity)
        background = round(CARD, 96f)
        setPadding(8, 20, 8, 16)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(24, 8, 24, 16) }
        fun go(target: Class<*>, url: String? = null) {
            activity.startActivity(Intent(activity, target).putExtra("url", url)
                .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_NO_ANIMATION))
        }
        fun web(url: String?) = go(MainActivity::class.java, url)
        val items = listOf<Triple<String, Int, () -> Unit>>(
            Triple("Home", R.drawable.ic_home) { web(if (current == "Home") "https://m.youtube.com/" else null) },
            Triple("Subs", R.drawable.ic_subs) { web("https://m.youtube.com/feed/subscriptions") },
            Triple("You", R.drawable.ic_you) { web("https://m.youtube.com/feed/library") },
            Triple("Offline", R.drawable.ic_note) { go(OfflineActivity::class.java) },
            Triple("YouZ", R.drawable.ic_tune) { go(MenuActivity::class.java) })
        items.forEach { (label, icon, run) ->
            addView(LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                tag = label
                contentDescription = label
                addView(ImageView(activity).apply { setImageResource(icon); setPadding(0, 12, 0, 12) },
                    LinearLayout.LayoutParams(160, 84))
                addView(TextView(activity).apply { text = label; textSize = 12f; gravity = Gravity.CENTER; setPadding(0, 8, 0, 0) })
                setOnClickListener { run() }
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        highlight(this, current)
    }

    fun highlight(dock: LinearLayout, current: String) {
        for (i in 0 until dock.childCount) (dock.getChildAt(i) as LinearLayout).run {
            val on = tag == current
            val icon = getChildAt(0) as ImageView
            icon.background = if (on) round(ACCENT, 100f) else null
            icon.setColorFilter(if (on) ON_ACCENT else Color.LTGRAY)
            (getChildAt(1) as TextView).setTextColor(if (on) ACCENT else Color.LTGRAY)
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
