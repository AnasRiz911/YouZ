package me.anasrizz.youz

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView

/** A small, separate window for a link that leads outside YouTube. Never fullscreen: Back always returns to YouZ. */
class PreviewActivity : ComponentActivity() {
    private lateinit var session: GeckoSession
    private var canGoBack = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val url = intent.getStringExtra("url") ?: return finish()
        session = GeckoSession()
        val title = TextView(this).apply { text = Uri.parse(url).host.orEmpty(); textSize = 16f; setTextColor(android.graphics.Color.WHITE); maxLines = 1 }
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progressTintList = android.content.res.ColorStateList.valueOf(Ui.ACCENT); visibility = View.GONE
        }
        val view = GeckoView(this)
        val top = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(16, 16, 16, 16); setBackgroundColor(Ui.CARD)
            addView(Ui.button(this@PreviewActivity, "Back") { finish() })
            addView(title, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(24, 0, 24, 0) })
            addView(Ui.button(this@PreviewActivity, "Browser") {
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            })
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; fitsSystemWindows = true; setBackgroundColor(Ui.BG)
            addView(top, LinearLayout.LayoutParams(-1, -2))
            addView(bar, LinearLayout.LayoutParams(-1, 10))
            addView(view, LinearLayout.LayoutParams(-1, 0, 1f))
        })
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onProgressChange(s: GeckoSession, progress: Int) { bar.progress = progress; bar.visibility = if (progress in 1..99) View.VISIBLE else View.GONE }
            override fun onPageStop(s: GeckoSession, success: Boolean) { bar.visibility = View.GONE }
        }
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onCanGoBack(s: GeckoSession, can: Boolean) { canGoBack = can }
            override fun onLocationChange(s: GeckoSession, uri: String?, perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>, hasUserGesture: Boolean) {
                uri?.let { title.text = Uri.parse(it).host ?: it }
            }
            // Only web pages open here; other apps and pop-ups stay closed.
            override fun onLoadRequest(s: GeckoSession, request: GeckoSession.NavigationDelegate.LoadRequest): GeckoResult<AllowOrDeny>? {
                val scheme = request.uri.substringBefore(':').lowercase()
                return if (scheme in setOf("http", "https", "about", "data", "blob")) null else GeckoResult.fromValue(AllowOrDeny.DENY)
            }
            override fun onNewSession(s: GeckoSession, uri: String): GeckoResult<GeckoSession>? { s.loadUri(uri); return null }
        }
        session.open(MainActivity.runtime(this))
        view.setSession(session)
        session.loadUri(url)
        onBackPressedDispatcher.addCallback(this) { if (canGoBack) session.goBack() else finish() }
    }

    override fun onDestroy() { if (::session.isInitialized) session.close(); super.onDestroy() }
}
