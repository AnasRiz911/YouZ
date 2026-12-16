package me.anasrizz.youz

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.activity.ComponentActivity

class MenuActivity : ComponentActivity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val prefs = getSharedPreferences("youz", MODE_PRIVATE)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 48, 48, 48); setBackgroundColor(Ui.BG) }
        fun title(t: String) = box.addView(TextView(this).apply { text = t; textSize = 24f; setTextColor(Ui.ACCENT); setPadding(0, 40, 0, 12) })
        fun button(t: String, run: () -> Unit) = box.addView(Ui.button(this, t, run))
        fun open(url: String) { startActivity(Intent(this, MainActivity::class.java).putExtra("url", url)); finish() }

        title("Account")
        button("Sign in / switch account") { open("https://accounts.google.com/AccountChooser?continue=https%3A%2F%2Fm.youtube.com") }
        button("Sign out") { open("https://m.youtube.com/logout") }

        title("Offline")
        button("Offline MP3 player") { startActivity(Intent(this, OfflineActivity::class.java)) }

        title("Hide from YouTube")
        listOf("shorts" to "Entire Shorts feed", "comments" to "Comments", "related" to "Related videos",
            "home" to "Home feed", "endcards" to "End-screen cards").forEach { (key, label) ->
            box.addView(Switch(this).apply {
                text = label; isChecked = prefs.getBoolean(key, false); setPadding(40, 32, 40, 32)
                background = Ui.round(Ui.CARD)
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(0, 8, 0, 8) }
                setOnCheckedChangeListener { _, on -> prefs.edit().putBoolean(key, on).apply() }
            })
        }
        val custom = EditText(this).apply { hint = "Custom CSS selectors, one per line"; setText(prefs.getString("custom", "")) }
        box.addView(custom)
        button("Save selectors") {
            prefs.edit().putString("custom", custom.text.toString()).apply()
            Toast.makeText(this, "Saved", Toast.LENGTH_SHORT).show()
        }

        title("App")
        button("Check for update") { Updates.check(this, true) }
        button("Developer and legal") {
            AlertDialog.Builder(this).setTitle("YouZ ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})").setMessage(
                "Developer: Anas Rizwan\nanasrizz@proton.me\n\nYouZ is an unofficial client. It is not affiliated with or endorsed by " +
                "YouTube or Google; YouTube is their trademark. Your use of YouTube is subject to its Terms of Service, which " +
                "restrict ad blocking and background play.\n\nIncludes uBlock Origin by Raymond Hill (GPLv3, github.com/gorhill/uBlock) " +
                "and Mozilla GeckoView (MPL 2.0). Provided as is, without warranty.").setPositiveButton("OK", null).show()
        }
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; setBackgroundColor(Ui.BG); addView(box) })
        for (i in 0 until box.childCount) box.getChildAt(i).run {
            alpha = 0f; translationY = 60f
            animate().alpha(1f).translationY(0f).setStartDelay(i * 30L).setDuration(300)
        }
    }

    override fun onResume() { super.onResume(); Updates.check(this) }
}
