package me.anasrizz.youz

import android.content.Context
import android.os.Bundle
import android.widget.*
import androidx.activity.ComponentActivity

/** The person's own look and dock. Kept apart from the page settings sent to YouTube. */
object Config {
    val ITEMS = listOf("Home", "Subs", "You", "History", "Offline", "Share", "Reload", "YouZ")
    private const val DEFAULT = "Home,Subs,You,Offline,YouZ"
    val THEMES = listOf("Wallpaper", "Lavender", "Blue", "Coral")
    val STARTS = listOf("Home" to "https://m.youtube.com",
        "Subscriptions" to "https://m.youtube.com/feed/subscriptions", "You" to "https://m.youtube.com/feed/library")
    val SIZES = listOf(90, 100, 115, 130)

    fun prefs(context: Context) = context.getSharedPreferences("ui", Context.MODE_PRIVATE)
    fun dock(context: Context): List<String> {
        val saved = prefs(context).getString("dock", DEFAULT)!!.split(",").filter { it in ITEMS }
        // YouZ always stays, so settings can't be lost.
        return if ("YouZ" in saved) saved else saved + "YouZ"
    }
    fun labels(context: Context) = prefs(context).getBoolean("labels", true)
    fun theme(context: Context) = prefs(context).getString("theme", "Wallpaper")!!
    fun start(context: Context) = STARTS.firstOrNull { it.first == prefs(context).getString("start", "Home") } ?: STARTS[0]
    fun size(context: Context) = prefs(context).getInt("size", 100)
    fun stamp(context: Context) = "${dock(context)} ${labels(context)} ${theme(context)}"
}

class CustomizeActivity : ComponentActivity() {
    private lateinit var scroll: ScrollView
    private val prefs by lazy { Config.prefs(this) }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        scroll = ScrollView(this)
        show()
    }

    private fun show() {
        Ui.load(this)
        val position = scroll.scrollY
        (scroll.parent as? android.view.ViewGroup)?.removeView(scroll)
        scroll.removeAllViews()
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 48, 48, 48) }
        fun title(t: String) = box.addView(TextView(this).apply { text = t; textSize = 14f; setTextColor(Ui.ACCENT); setPadding(24, 48, 0, 16) })
        fun row(t: String, run: () -> Unit) = box.addView(Ui.row(this, t, run))
        fun <T> next(list: List<T>, current: T) = list[(list.indexOf(current) + 1) % list.size]

        title("Appearance (tap to change)")
        row("Colours: ${Config.theme(this)}") { prefs.edit().putString("theme", next(Config.THEMES, Config.theme(this))).apply(); show() }
        row("Start page: ${Config.start(this).first}") {
            prefs.edit().putString("start", next(Config.STARTS, Config.start(this)).first).apply(); show()
        }
        row("Page text size: ${Config.size(this)}%") { prefs.edit().putInt("size", next(Config.SIZES, Config.size(this))).apply(); show() }
        row("Dock labels: ${if (Config.labels(this)) "On" else "Off"}") {
            prefs.edit().putBoolean("labels", !Config.labels(this)).apply(); show()
        }

        val dock = Config.dock(this)
        fun save(list: List<String>) { prefs.edit().putString("dock", list.joinToString(",")).apply(); show() }
        title("In the dock (tap to edit)")
        dock.forEachIndexed { index, item ->
            row("${index + 1}.  $item") {
                val sheet = Sheet(this, item, "Change its place in the dock.")
                if (index > 0) sheet.button("Move left") { save(dock.toMutableList().apply { add(index - 1, removeAt(index)) }) }
                if (index < dock.size - 1) sheet.button("Move right") { save(dock.toMutableList().apply { add(index + 1, removeAt(index)) }) }
                if (item != "YouZ") sheet.button("Remove") { save(dock - item) }
                sheet.button("Close").show()
            }
        }
        val spare = Config.ITEMS - dock.toSet()
        if (spare.isNotEmpty()) {
            title("Add to the dock (up to 6)")
            spare.forEach { item ->
                row("+  $item") {
                    if (dock.size < 6) save(dock + item)
                    else Sheet(this, "Dock is full", "Remove an item first.").button("OK").show()
                }
            }
        }
        title("Reset")
        row("Restore defaults") { prefs.edit().clear().apply(); show() }
        Ui.group(box)
        scroll.addView(box)
        setContentView(Ui.withDock(this, "YouZ", scroll))
        scroll.post { scroll.scrollTo(0, position) }
    }
}
