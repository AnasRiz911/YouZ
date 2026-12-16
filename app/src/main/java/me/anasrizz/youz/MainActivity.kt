package me.anasrizz.youz

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.Button
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import org.json.JSONObject
import org.mozilla.geckoview.*

class MainActivity : ComponentActivity() {
    companion object {
        private var runtime: GeckoRuntime? = null
        var media: MediaSession? = null
    }
    private lateinit var session: GeckoSession
    private var canGoBack = false
    private var fullScreen = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val rt = runtime ?: GeckoRuntime.create(applicationContext).also { runtime = it }
        session = GeckoSession(GeckoSessionSettings.Builder().suspendMediaWhenInactive(false).build())

        val menu = Button(this).apply { text = "YouZ menu"; setOnClickListener { startActivity(Intent(context, MenuActivity::class.java)) } }
        val view = GeckoView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            addView(menu, LinearLayout.LayoutParams(-1, -2))
            addView(view, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        setContentView(root)

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onCanGoBack(s: GeckoSession, value: Boolean) { canGoBack = value }
        }
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onFullScreen(s: GeckoSession, on: Boolean) {
                fullScreen = on
                menu.visibility = if (on) View.GONE else View.VISIBLE
                root.fitsSystemWindows = !on
                if (on) root.setPadding(0, 0, 0, 0) else root.requestApplyInsets()
                if (Build.VERSION.SDK_INT >= 30) window.insetsController?.run {
                    systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (on) hide(WindowInsets.Type.systemBars()) else show(WindowInsets.Type.systemBars())
                }
            }
        }
        session.mediaSessionDelegate = object : MediaSession.Delegate {
            override fun onPlay(s: GeckoSession, m: MediaSession) {
                media = m
                startForegroundService(Intent(applicationContext, WebAudioService::class.java))
            }
            override fun onDeactivated(s: GeckoSession, m: MediaSession) {
                stopService(Intent(applicationContext, WebAudioService::class.java))
            }
        }

        val ext = rt.webExtensionController
        ext.ensureBuiltIn("resource://android/assets/youz/", "controls@youz.anasrizz.me").accept { e ->
            e?.setMessageDelegate(object : WebExtension.MessageDelegate {
                override fun onMessage(app: String, message: Any, sender: WebExtension.MessageSender): GeckoResult<Any> {
                    val p = getSharedPreferences("youz", MODE_PRIVATE)
                    return GeckoResult.fromValue(JSONObject(p.all as Map<*, *>).toString())
                }
            }, "youz")
        }
        // Open YouTube only after uBlock Origin is ready, so the first page is filtered.
        session.open(rt)
        view.setSession(session)
        ext.ensureBuiltIn("resource://android/assets/ublock/", "uBlock0@raymondhill.net").accept(
            { session.loadUri("https://m.youtube.com") }, { session.loadUri("https://m.youtube.com") })

        onBackPressedDispatcher.addCallback(this) {
            if (fullScreen) session.exitFullScreen() else if (canGoBack) session.goBack() else moveTaskToBack(true)
        }
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        Updates.schedule(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra("url")?.let { session.loadUri(it) }
    }

    override fun onResume() { super.onResume(); session.setActive(true); Updates.check(this) }

    override fun onDestroy() {
        stopService(Intent(this, WebAudioService::class.java))
        session.close()
        super.onDestroy()
    }
}
