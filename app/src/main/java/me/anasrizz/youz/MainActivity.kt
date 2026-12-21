package me.anasrizz.youz

import android.Manifest
import android.content.Intent
import android.content.pm.ActivityInfo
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
import android.widget.ProgressBar
import android.widget.SeekBar
import android.net.Uri
import android.app.PictureInPictureParams
import android.content.res.ColorStateList
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import org.json.JSONObject
import org.mozilla.geckoview.*

class MainActivity : ComponentActivity() {
    companion object {
        /** Sites YouTube itself needs; anything else asks first. */
        val TRUSTED = listOf("youtube.com", "youtu.be", "youtube-nocookie.com", "google.com", "gstatic.com", "googleusercontent.com", "googlevideo.com", "ytimg.com", "ggpht.com", "googleapis.com")
        private var instance: GeckoRuntime? = null
        fun runtime(context: android.content.Context) =
            instance ?: GeckoRuntime.create(context.applicationContext).also { instance = it }
        var media: MediaSession? = null
        var playing = false
        var title = "YouZ"
        var pageUrl = ""
        /** Set when a hide option or developer extension changes. */
        var dirty = false
        /** Built-in extensions are not returned by list(), so they are kept here. */
        var blocker: WebExtension? = null
        var blockerError: String? = null
        private const val HOME = "https://m.youtube.com"

        /** Only YouTube and Google sign-in addresses may be opened from an intent. */
        fun allowed(url: String?): Boolean {
            val uri = Uri.parse(url ?: return false)
            val host = uri.host ?: return false
            return uri.scheme == "https" && (host == "youtu.be" || host == "youtube.com" ||
                host.endsWith(".youtube.com") || host == "accounts.google.com")
        }
    }
    private var loaded = false
    private fun target(intent: Intent) = (intent.dataString?.replaceFirst("http://", "https://")
        ?: intent.getStringExtra("url"))?.takeIf { allowed(it) }
    private fun open() {
        if (loaded) return
        loaded = true
        session.loadUri(target(intent) ?: Config.start(this).second)
    }
    private lateinit var session: GeckoSession
    private var canGoBack = false
    private var fullScreen = false
    private var sheetOpen = false
    private var tallVideo = false
    private var onShorts = false
    private var hist = emptyList<String>()
    private var histIndex = 0
    private lateinit var floatingBar: View
    private lateinit var shortsBack: View

    private fun applyFloating() {
        floatingBar.visibility = if (sheetOpen || fullScreen || onShorts) View.GONE else View.VISIBLE
        shortsBack.visibility = if (onShorts && !fullScreen && !sheetOpen) View.VISIBLE else View.GONE
    }

    /** Leaves Shorts in one step, back to the page before the first short, instead of stepping through each short. */
    private fun exitShorts() {
        val j = (histIndex - 1 downTo 0).firstOrNull { it < hist.size && !hist[it].contains("/shorts") }
        if (j != null) session.gotoHistoryIndex(j) else if (canGoBack) session.goBack() else session.loadUri(HOME)
    }

    // Fullscreen follows the video's shape; the sensor picks which way up.
    private fun orient() {
        requestedOrientation = when {
            !fullScreen -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            tallVideo -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        Updates.postponed = false
        val rt = runtime(this)
        session = GeckoSession(GeckoSessionSettings.Builder().suspendMediaWhenInactive(false).build())

        val dock = Ui.dock(this, "Home")
        val view = GeckoView(this)
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = ColorStateList.valueOf(Ui.ACCENT)
            visibility = View.GONE
        }
        // The page fills the screen; the mini player and the pill dock float over it.
        val floating = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(MiniPlayer.create(this@MainActivity))
            addView(dock)
        }
        floatingBar = floating
        // Soft see-through back button, shown only on Shorts where the dock steps aside so titles are never covered.
        shortsBack = ImageView(this).apply {
            setImageResource(R.drawable.ic_back_arrow)
            setColorFilter(android.graphics.Color.WHITE)
            background = Ui.round(0x66000000, 999f)
            alpha = .55f
            setPadding(24, 24, 24, 24)
            visibility = View.GONE
            contentDescription = "Back"
            setOnClickListener { exitShorts() }
        }
        val root = FrameLayout(this).apply {
            fitsSystemWindows = true
            setBackgroundColor(Ui.BG)
            addView(view, FrameLayout.LayoutParams(-1, -1))
            addView(bar, FrameLayout.LayoutParams(-1, 10, Gravity.TOP))
            addView(floating, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            addView(shortsBack, FrameLayout.LayoutParams(120, 120, Gravity.CENTER_VERTICAL or Gravity.START).apply { leftMargin = 12 })
        }
        // The dock hides while a video is fullscreen (see onFullScreen).
        // Short splash that fades as soon as the page paints.
        val mark = ImageView(this).apply { setImageResource(R.drawable.logo); scaleX = .6f; scaleY = .6f }
        val splash = FrameLayout(this).apply {
            setBackgroundColor(Ui.BG)
            addView(mark, FrameLayout.LayoutParams(576, 576, Gravity.CENTER))
        }
        setContentView(FrameLayout(this).apply { addView(root); addView(splash) })
        mark.animate().scaleX(1f).scaleY(1f).setInterpolator(OvershootInterpolator(2f)).setDuration(300)
        var revealed = false
        val reveal = Runnable {
            if (revealed) return@Runnable
            revealed = true
            mark.animate().scaleX(3f).scaleY(3f).setDuration(200)
            splash.animate().alpha(0f).setDuration(200).withEndAction { splash.visibility = View.GONE }
        }
        splash.postDelayed(reveal, 1200)
        session.historyDelegate = object : GeckoSession.HistoryDelegate {
            override fun onHistoryStateChange(s: GeckoSession, list: GeckoSession.HistoryDelegate.HistoryList) {
                hist = list.map { it.uri }; histIndex = list.currentIndex
            }
        }
        CrashLog.pending(this)?.let { text -> window.decorView.post { CrashLog.show(this, text) } }
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(s: GeckoSession, url: String) { bar.visibility = View.VISIBLE }
            override fun onProgressChange(s: GeckoSession, progress: Int) { bar.progress = progress }
            override fun onPageStop(s: GeckoSession, success: Boolean) { bar.visibility = View.GONE; splash.post(reveal) }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onCanGoBack(s: GeckoSession, value: Boolean) { canGoBack = value }
            override fun onLocationChange(s: GeckoSession, url: String?,
                perms: MutableList<GeckoSession.PermissionDelegate.ContentPermission>, hasUserGesture: Boolean) {
                pageUrl = url ?: return
                onShorts = url.contains("/shorts/"); applyFloating()
                Ui.highlight(dock, when {
                    url.contains("/feed/subscriptions") -> "Subs"
                    url.contains("/feed/library") || url.contains("/feed/you") -> "You"
                    else -> "Home"
                })
            }
            // Links for other apps (mailto:, tel:, intent:, market:) open in that app instead of failing.
            override fun onLoadRequest(s: GeckoSession, request: GeckoSession.NavigationDelegate.LoadRequest): GeckoResult<org.mozilla.geckoview.AllowOrDeny>? {
                val scheme = request.uri.substringBefore(':').lowercase()
                if (scheme == "http" || scheme == "https") {
                    val host = runCatching { android.net.Uri.parse(request.uri).host.orEmpty().lowercase() }.getOrDefault("")
                    if (host.isEmpty() || TRUSTED.any { host == it || host.endsWith(".$it") }) return null
                    askExternal(request.uri, host)
                    return GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
                }
                if (scheme in setOf("http", "https", "about", "data", "blob", "file", "resource", "moz-extension", "javascript", "view-source")) return null
                runCatching {
                    val target = if (scheme == "intent") Intent.parseUri(request.uri, Intent.URI_INTENT_SCHEME).apply { selector = null; component = null }
                    else Intent(Intent.ACTION_VIEW, android.net.Uri.parse(request.uri))
                    startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
                return GeckoResult.fromValue(org.mozilla.geckoview.AllowOrDeny.DENY)
            }
            // Links that ask for a new window open here.
            override fun onNewSession(s: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                s.loadUri(uri)
                return null
            }
            override fun onLoadError(s: GeckoSession, uri: String?, error: WebRequestError): GeckoResult<String>? {
                splash.post(reveal)
                Sheet(this@MainActivity, "Can't load page", "Check your connection and try again.")
                    .button("Try again") { s.loadUri(uri ?: HOME) }.button("Close").show()
                return null
            }
        }
        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onFirstContentfulPaint(s: GeckoSession) { splash.post(reveal) }
            // Files the page cannot show (downloads) go to an app that can open them.
            override fun onExternalResponse(s: GeckoSession, response: org.mozilla.geckoview.WebResponse) {
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(response.uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            // Android can kill the page process; without this the screen stays blank.
            override fun onCrash(s: GeckoSession) = restore()
            override fun onKill(s: GeckoSession) = restore()
            private fun restore() {
                if (!session.isOpen) session.open(rt)
                session.loadUri(pageUrl.ifEmpty { HOME })
            }
            override fun onFullScreen(s: GeckoSession, on: Boolean) {
                fullScreen = on
                orient()
                applyFloating()
                root.fitsSystemWindows = !on
                if (on) root.setPadding(0, 0, 0, 0) else root.requestApplyInsets()
                if (Build.VERSION.SDK_INT >= 30) window.insetsController?.run {
                    systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (on) hide(WindowInsets.Type.systemBars()) else show(WindowInsets.Type.systemBars())
                }
            }
        }
        // YouTube's Share button uses the web Share API, which Gecko hands to the app as a prompt; without this it silently does nothing.
        session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onSharePrompt(s: GeckoSession, prompt: GeckoSession.PromptDelegate.SharePrompt): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
                val link = prompt.uri?.takeIf { it.startsWith("http") }
                    ?: Regex("https?://\\S+").find(prompt.text.orEmpty())?.value ?: pageUrl
                ShareSheet.show(this@MainActivity, link, prompt.title)
                return GeckoResult.fromValue(prompt.confirm(GeckoSession.PromptDelegate.SharePrompt.Result.SUCCESS))
            }
        }
        session.mediaSessionDelegate = object : MediaSession.Delegate {
            private fun update() {
                runCatching { startForegroundService(Intent(applicationContext, WebAudioService::class.java)) }
            }
            override fun onPlay(s: GeckoSession, m: MediaSession) {
                media = m; playing = true; update()
                // Offline audio is already playing: hold YouTube and ask, instead of playing both at once.
                val audio = Mp3Service.audioPlayer
                if (audio != null && audio.isPlaying && !Mp3Service.both && !asking) askWhichToPlay(m, audio)
            }
            override fun onPause(s: GeckoSession, m: MediaSession) { playing = false; update() }
            override fun onMetadata(s: GeckoSession, m: MediaSession, data: MediaSession.Metadata) {
                title = data.title ?: "YouZ"
                if (playing) update()
            }
            override fun onFullscreen(s: GeckoSession, m: MediaSession, enabled: Boolean, meta: MediaSession.ElementMetadata?) {
                tallVideo = enabled && meta != null && meta.height > meta.width
                orient()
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
                    if (message is JSONObject && message.has("sheet")) {
                        val open = message.optBoolean("sheet")
                        runOnUiThread { sheetOpen = open; applyFloating() }
                        return GeckoResult.fromValue("{}")
                    }
                    val p = getSharedPreferences("youz", MODE_PRIVATE)
                    return GeckoResult.fromValue(JSONObject(p.all as Map<*, *>).toString())
                }
            }, "youz")
        }
        // Open YouTube only after uBlock Origin is ready, so the first page is filtered.
        session.open(rt)
        view.setSession(session)
        ext.ensureBuiltIn("resource://android/assets/ublock/", "uBlock0@raymondhill.net").accept({ blocker = it; open() }, { blockerError = it?.message ?: "Unknown error"; open() })
        // Do not keep the person waiting if the blocker is slow to start.
        view.postDelayed({ open() }, 4000)

        onBackPressedDispatcher.addCallback(this) {
            if (fullScreen) session.exitFullScreen() else if (onShorts) exitShorts() else if (canGoBack) session.goBack() else moveTaskToBack(true)
        }
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        Updates.schedule(this)
    }

    // Pages outside YouTube never take over the app: choose a browser or a small preview with a back button.
    private fun askExternal(url: String, host: String) {
        Sheet(this, "Open outside YouTube?", host + "\n\nThis link leads to another website. It will not open inside YouZ's main screen.").apply {
            button("Open in browser") { runCatching { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) } }
            button("Preview here") { startActivity(Intent(this@MainActivity, PreviewActivity::class.java).putExtra("url", url)) }
            button("Cancel")
        }.show()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        target(intent)?.let { loaded = true; session.loadUri(it) }
    }

    override fun onResume() {
        super.onResume()
        session.setActive(true)
        runtime(this).settings.fontSizeFactor = Config.size(this) / 100f
        if (dirty) { dirty = false; session.reload() }
        Updates.check(this)
    }

    // Keep watching in a small window when leaving a fullscreen video.
    private var asking = false

    /** One quick choice when YouTube starts while offline audio is playing. */
    private fun askWhichToPlay(m: MediaSession, audio: androidx.media3.common.Player) {
        asking = true
        m.pause()
        val name = audio.mediaMetadata.title?.toString().orEmpty().ifBlank { "Offline audio" }
        val sheet = Sheet(this, "Audio is playing", name, false)
        val volume = SeekBar(this).apply { max = 100; progress = (audio.volume * 100).toInt().coerceAtLeast(10); visibility = android.view.View.GONE
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(b: SeekBar?, p: Int, user: Boolean) { audio.volume = (p / 100f).coerceIn(0.05f, 1f) }
                override fun onStartTrackingTouch(b: SeekBar?) {}
                override fun onStopTrackingTouch(b: SeekBar?) {}
            }) }
        sheet.button("Play YouTube (pause audio)") { audio.pause(); audio.volume = 1f; asking = false; m.play() }
        sheet.button("Keep audio (YouTube stays paused)") { asking = false }
        sheet.button("Play both, set audio volume", false) {
            Mp3Service.both = true
            audio.setAudioAttributes(androidx.media3.common.AudioAttributes.DEFAULT, false)
            audio.volume = 0.4f; volume.progress = 40; volume.visibility = android.view.View.VISIBLE
            m.play()
        }
        sheet.addView(volume)
        sheet.button("Done", true) { asking = false }
        sheet.show()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (fullScreen && playing) runCatching { enterPictureInPictureMode(PictureInPictureParams.Builder().build()) }
    }

    override fun onDestroy() {
        stopService(Intent(this, WebAudioService::class.java))
        session.close()
        media = null
        playing = false
        super.onDestroy()
    }
}
