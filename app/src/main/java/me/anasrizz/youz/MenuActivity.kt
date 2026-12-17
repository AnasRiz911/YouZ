package me.anasrizz.youz

import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.activity.ComponentActivity

class MenuActivity : ComponentActivity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val prefs = getSharedPreferences("youz", MODE_PRIVATE)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 48, 48, 48); setBackgroundColor(Ui.BG) }
        fun title(t: String) = box.addView(TextView(this).apply { text = t; textSize = 14f; setTextColor(Ui.ACCENT); setPadding(24, 48, 0, 16) })
        fun button(t: String, run: () -> Unit) = box.addView(Ui.row(this, t, run))
        fun open(url: String) { startActivity(Intent(this, MainActivity::class.java).putExtra("url", url)); finish() }

        title("Personalise")
        button("Customise dock and look") { startActivity(Intent(this, CustomizeActivity::class.java)) }

        title("This page")
        button("Share") {
            startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, MainActivity.pageUrl.ifEmpty { "https://m.youtube.com" }), "Share"))
        }
        button("Reload") { MainActivity.dirty = true; open("") }

        title("Account")
        button("Sign in / switch account") { open("https://accounts.google.com/AccountChooser?continue=https%3A%2F%2Fm.youtube.com") }
        button("Sign out") { open("https://m.youtube.com/logout") }

        title("Extensions")
        button("Manage extensions") { startActivity(Intent(this, ExtensionsActivity::class.java)) }

        title("Background play")
        button(if (BackgroundHealth.problems(this) == 0) "Keep playing in the background · all set" else "Keep playing in the background · ${BackgroundHealth.problems(this)} to fix") { startActivity(Intent(this, BackgroundActivity::class.java)) }

        title("Offline")
        button("Download a video or audio") { startActivity(Intent(this, OfflineActivity::class.java).putExtra("download", true)) }
        button("Offline MP3 player") { startActivity(Intent(this, OfflineActivity::class.java)) }

        title("Hide from YouTube")
        listOf("shorts" to "Entire Shorts feed", "comments" to "Comments", "related" to "Related videos",
            "home" to "Home feed", "endcards" to "End-screen cards").forEach { (key, label) ->
            box.addView(Ui.toggle(Switch(this)).apply {
                tag = "row"; textSize = 16f
                text = label; isChecked = prefs.getBoolean(key, false); setPadding(56, 36, 48, 36)
                setOnCheckedChangeListener { _, on -> prefs.edit().putBoolean(key, on).apply(); MainActivity.dirty = true }
            })
        }
        val custom = EditText(this).apply { hint = "Custom CSS selectors, one per line"; setText(prefs.getString("custom", "")) }
        box.addView(Ui.field(custom))
        button("Save selectors") {
            prefs.edit().putString("custom", custom.text.toString()).apply()
            MainActivity.dirty = true
            Sheet(this, "Saved", "Reload the page to apply.").button("OK").show()
        }

        title("App")
        button("Share YouZ") { shareApp() }
        button("Check for update") { Updates.check(this, true) }
        button("Developer and legal") {
            Sheet(this, "YouZ ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                "Developer: Anas Rizwan\nanasrizz@proton.me\n\nYouZ is an unofficial client. It is not affiliated with or endorsed by " +
                "YouTube or Google; YouTube is their trademark. Your use of YouTube is subject to its Terms of Service, which " +
                "restrict ad blocking and background play.\n\nIncludes uBlock Origin by Raymond Hill (GPLv3, github.com/gorhill/uBlock) " +
                "and Mozilla GeckoView (MPL 2.0). Provided as is, without warranty.").button("OK").show()
        }
        Ui.group(box)
        setContentView(Ui.withDock(this, "YouZ", ScrollView(this).apply { addView(box) }))
    }

    /** Sends a copy of the installed APK through Android's share sheet. */
    private fun shareApp() {
        val wait = Sheet(this, "Preparing YouZ").also { it.progress(); it.show() }
        Thread {
            val result = runCatching {
                val folder = java.io.File(cacheDir, "share")
                folder.deleteRecursively()
                folder.mkdirs()
                val copy = java.io.File(folder, "YouZ-v${BuildConfig.VERSION_NAME}.apk")
                java.io.File(applicationInfo.sourceDir).copyTo(copy)
                androidx.core.content.FileProvider.getUriForFile(this, "$packageName.share", copy)
            }
            runOnUiThread {
                wait.dismiss()
                if (isDestroyed) return@runOnUiThread
                result.onSuccess { uri ->
                    val send = Intent(Intent.ACTION_SEND).setType("application/vnd.android.package-archive")
                        .putExtra(Intent.EXTRA_STREAM, uri)
                        .putExtra(Intent.EXTRA_TEXT, "YouZ ${BuildConfig.VERSION_NAME}. Latest version: https://github.com/AnasRiz911/YouZ/releases/latest")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    send.clipData = android.content.ClipData.newRawUri("YouZ", uri)
                    startActivity(Intent.createChooser(send, "Send YouZ to…"))
                }.onFailure { Sheet(this, "Could not share", it.message ?: "Unknown error").button("OK").show() }
            }
        }.start()
    }

    override fun onResume() { super.onResume(); Updates.check(this) }
}
