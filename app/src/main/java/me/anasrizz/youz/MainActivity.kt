package me.anasrizz.youz

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.Gravity
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import org.json.JSONObject
import org.mozilla.geckoview.*

class MainActivity : ComponentActivity() {
    companion object {
        private var runtime: GeckoRuntime? = null
        var media: MediaSession? = null
        var playing = false
        var title = "YouZ"
    }
    private lateinit var session: GeckoSession
    private var canGoBack = false
    private var fullScreen = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val rt = runtime ?: GeckoRuntime.create(applicationContext, GeckoRuntimeSettings.Builder()
            .preferredColorScheme(GeckoRuntimeSettings.COLOR_SCHEME_DARK).build()).also { runtime = it }
        session = GeckoSession(GeckoSessionSettings.Builder().suspendMediaWhenInactive(false).build())

        val dock = Ui.dock(this, "Home")
        val view = GeckoView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            fitsSystemWindows = true
            setBackgroundColor(Ui.BG)
            addView(view, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(dock)
        }
        // Splash: the logo springs in, then grows and fades into the loaded UI.
        val mark = ImageView(this).apply { setImageResource(R.drawable.logo); scaleX = .2f; scaleY = .2f; rotation = -30f }
        val splash = FrameLayout(this).apply {
            setBackgroundColor(Ui.BG)
            isClickable = true
            addView(mark, FrameLayout.LayoutParams(576, 576, Gravity.CENTER))
        }
        setContentView(FrameLayout(this).apply { addView(root); addView(splash) })
        mark.animate().scaleX(1f).scaleY(1f).rotation(0f).setInterpolator(OvershootInterpolator(2f)).setDuration(350)
        var revealed = false
        val reveal = Runnable {
            if (revealed) return@Runnable
            revealed = true
            mark.animate().scaleX(4f).scaleY(4f).setDuration(250)
            splash.animate().alpha(0f).setDuration(250).withEndAction { splash.visibility = View.GONE }
            root.scaleX = .92f
            root.scaleY = .92f
            root.animate().scaleX(1f).scaleY(1f).setDuration(250)
        }
        splash.postDelayed(reveal, 1500)
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStop(s: GeckoSession, success: Boolean) { splash.post(reveal) }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onCanGoBack(s: GeckoSession, value: Boolean) { canGoBack = value }
        }
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onFullScreen(s: GeckoSession, on: Boolean) {
                fullScreen = on
                dock.visibility = if (on) View.GONE else View.VISIBLE
                root.fitsSystemWindows = !on
                if (on) root.setPadding(0, 0, 0, 0) else root.requestApplyInsets()
                if (Build.VERSION.SDK_INT >= 30) window.insetsController?.run {
                    systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (on) hide(WindowInsets.Type.systemBars()) else show(WindowInsets.Type.systemBars())
                }
            }
        }
        session.mediaSessionDelegate = object : MediaSession.Delegate {
            private fun update() {
                runCatching { startForegroundService(Intent(applicationContext, WebAudioService::class.java)) }
            }
            override fun onPlay(s: GeckoSession, m: MediaSession) { media = m; playing = true; update() }
            override fun onPause(s: GeckoSession, m: MediaSession) { playing = false; update() }
            override fun onMetadata(s: GeckoSession, m: MediaSession, data: MediaSession.Metadata) {
                title = data.title ?: "YouZ"
                if (playing) update()
            }
            override fun onDeactivated(s: GeckoSession, m: MediaSession) {
                playing = false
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
            { session.loadUri(intent.getStringExtra("url") ?: "https://m.youtube.com") }, { session.loadUri(intent.getStringExtra("url") ?: "https://m.youtube.com") })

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
