package me.anasrizz.youz

import android.Manifest
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.media3.common.*
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import android.graphics.Color
import android.view.Gravity

class Mp3Service : MediaSessionService() {
    private var session: MediaSession? = null

    companion object {
        /** Minutes chosen for the sleep timer, 0 when off. */
        var minutes = 0
        private val handler = android.os.Handler(android.os.Looper.getMainLooper())
        private var player: Player? = null
        private val sleep = Runnable { player?.pause(); minutes = 0 }
        fun sleepAfter(value: Int) {
            minutes = value
            handler.removeCallbacks(sleep)
            if (value > 0) handler.postDelayed(sleep, value * 60_000L)
        }
    }
    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL).build()
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { if (isPlaying) MainActivity.media?.pause() }
        })
        // The file address is dropped between app and player, so it is rebuilt from the id.
        val callback = object : MediaSession.Callback {
            override fun onAddMediaItems(session: MediaSession, controller: MediaSession.ControllerInfo,
                items: MutableList<MediaItem>): ListenableFuture<MutableList<MediaItem>> =
                Futures.immediateFuture(items.map { it.buildUpon().setUri(Uri.parse(it.mediaId)).build() }.toMutableList())
        }
        Mp3Service.player = player
        session = MediaSession.Builder(this, player).setCallback(callback).setSessionActivity(PendingIntent.getActivity(
            this, 3, Intent(this, OfflineActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).build()
        setMediaNotificationProvider(DefaultMediaNotificationProvider.Builder(this).build()
            .apply { setSmallIcon(R.drawable.ic_note) })
    }
    override fun onGetSession(info: MediaSession.ControllerInfo) = session
    override fun onTaskRemoved(root: Intent?) {
        if (session?.player?.playWhenReady != true) stopSelf()
    }
    override fun onDestroy() {
        sleepAfter(0)
        Mp3Service.player = null
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}

class OfflineActivity : ComponentActivity() {
    private var player: MediaController? = null
    private var pending: ListenableFuture<MediaController>? = null
    private val prefs by lazy { getSharedPreferences("library", MODE_PRIVATE) }
    private lateinit var list: ListView
    private lateinit var empty: TextView
    private lateinit var title: TextView
    private lateinit var sub: TextView
    private lateinit var art: TextView
    private lateinit var seek: SeekBar
    private lateinit var elapsed: TextView
    private lateinit var total: TextView
    private lateinit var play: ImageButton
    private lateinit var shuffle: ImageButton
    private lateinit var repeat: ImageButton
    private lateinit var tabs: LinearLayout
    private var tab = 0 // 0 downloaded, 1 on this device
    private var scanned = listOf<Library.Item>()
    private var shown = listOf<Library.Item>()
    private val tick = object : Runnable {
        override fun run() { update(); seek.postDelayed(this, 500) }
    }

    private val picker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { runCatching { contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        prefs.edit().putStringSet("songs", prefs.getStringSet("songs", emptySet())!! + uris.map { it.toString() }).apply()
        tab = 1
        refresh()
    }
    private val access = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }

    private fun icon(res: Int, size: Int, fill: Int, tint: Int, label: String, run: () -> Unit) = ImageButton(this).apply {
        setImageResource(res)
        setColorFilter(tint)
        background = Ui.round(fill, size / 2f)
        contentDescription = label
        layoutParams = LinearLayout.LayoutParams(size, size).apply { setMargins(12, 0, 12, 0) }
        setOnClickListener { animate().scaleX(.9f).scaleY(.9f).setDuration(80).withEndAction { animate().scaleX(1f).scaleY(1f).setDuration(120) }; run() }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        list = ListView(this).apply { divider = null; dividerHeight = 12; setPadding(0, 16, 0, 16); clipToPadding = false }
        // Artwork tile: a large squircle that changes shape while playing.
        art = TextView(this).apply {
            textSize = 64f; gravity = Gravity.CENTER; setTextColor(Ui.ON_ACCENT)
            background = Ui.round(Ui.ACCENT, 160f); text = "♪"
            layoutParams = LinearLayout.LayoutParams(320, 320).apply { gravity = Gravity.CENTER_HORIZONTAL; setMargins(0, 8, 0, 24) }
        }
        title = TextView(this).apply { textSize = 20f; setTextColor(Color.WHITE); maxLines = 2; gravity = Gravity.CENTER }
        sub = TextView(this).apply { textSize = 14f; setTextColor(Color.LTGRAY); maxLines = 1; gravity = Gravity.CENTER }
        seek = SeekBar(this).apply {
            max = 1000
            progressTintList = android.content.res.ColorStateList.valueOf(Ui.ACCENT)
            thumbTintList = progressTintList
            setPadding(32, 24, 32, 8)
        }
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                if (fromUser) player?.run { if (duration > 0) seekTo(duration * value / 1000) }
            }
            override fun onStartTrackingTouch(bar: SeekBar) {}
            override fun onStopTrackingTouch(bar: SeekBar) {}
        })
        elapsed = TextView(this).apply { textSize = 12f; setTextColor(Color.LTGRAY) }
        total = TextView(this).apply { textSize = 12f; setTextColor(Color.LTGRAY); gravity = Gravity.END }
        play = icon(R.drawable.ic_play, 176, Ui.ACCENT, Ui.ON_ACCENT, "Play or pause") { player?.run { if (isPlaying) pause() else play() }; update() }
        shuffle = icon(R.drawable.ic_shuffle, 120, Ui.TONAL, Color.LTGRAY, "Shuffle") { player?.run { shuffleModeEnabled = !shuffleModeEnabled }; update() }
        repeat = icon(R.drawable.ic_repeat, 120, Ui.TONAL, Color.LTGRAY, "Repeat") {
            player?.run { repeatMode = if (repeatMode == Player.REPEAT_MODE_OFF) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF }; update()
        }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.round(Ui.CARD, 96f)
            setPadding(32, 32, 32, 32)
            addView(art)
            addView(title); addView(sub)
            addView(seek)
            addView(LinearLayout(context).apply {
                setPadding(40, 0, 40, 8)
                addView(elapsed, LinearLayout.LayoutParams(0, -2, 1f)); addView(total, LinearLayout.LayoutParams(0, -2, 1f))
            })
            addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER; setPadding(0, 8, 0, 8)
                addView(shuffle)
                addView(icon(R.drawable.ic_prev, 120, Ui.TONAL, Color.WHITE, "Previous") { player?.seekToPrevious() })
                addView(play)
                addView(icon(R.drawable.ic_next, 120, Ui.TONAL, Color.WHITE, "Next") { player?.seekToNext() })
                addView(repeat)
            })
        }
        lateinit var timer: Button
        fun timerLabel() = if (Mp3Service.minutes == 0) "Sleep timer off" else "Stop after ${Mp3Service.minutes} min"
        timer = Ui.button(this, timerLabel()) {
            val choices = listOf(0, 15, 30, 60)
            if (player != null) Mp3Service.sleepAfter(choices[(choices.indexOf(Mp3Service.minutes) + 1) % choices.size])
            timer.text = timerLabel()
        }
        controls.addView(timer)

        tabs = LinearLayout(this).apply { setPadding(0, 0, 0, 8) }
        empty = TextView(this).apply { setTextColor(Color.LTGRAY); gravity = Gravity.CENTER; setPadding(48, 48, 48, 48) }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            setBackgroundColor(Ui.BG)
            addView(tabs)
            addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(empty, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(controls)
        }
        setContentView(Ui.withDock(this, "Offline", content, mini = false))
        list.setOnItemClickListener { _, _, index, _ ->
            player?.run {
                setMediaItems(shown.map { it.toMedia() }, index, 0)
                prepare(); play()
            }
        }
        list.setOnItemLongClickListener { _, _, index, _ ->
            val item = shown[index]
            if (item.uri.scheme == "content" && item.uri.authority == "media") {
                Sheet(this, item.title, "Files found on this phone are managed by Android. Delete them in your Files app.").button("OK").show()
            } else {
                Sheet(this, item.title, "Remove from this list? The file stays on your device.")
                    .button("Remove") {
                        prefs.edit().putStringSet("songs", prefs.getStringSet("songs", emptySet())!! - item.uri.toString()).apply()
                        refresh()
                    }.button("Cancel").show()
            }
            true
        }
        refresh()
    }

    private fun Library.Item.toMedia() = MediaItem.Builder().setMediaId(uri.toString()).setUri(uri)
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist.ifEmpty { null }).build()).build()

    private fun chip(label: String, on: Boolean, run: () -> Unit) = TextView(this).apply {
        text = label; textSize = 14f; gravity = Gravity.CENTER; setPadding(48, 28, 48, 28)
        setTextColor(if (on) Ui.ON_ACCENT else Color.WHITE)
        background = Ui.round(if (on) Ui.ACCENT else Ui.TONAL, 80f)
        layoutParams = LinearLayout.LayoutParams(-2, -2).apply { setMargins(0, 0, 16, 0) }
        setOnClickListener { run() }
    }

    private fun refresh() {
        val extra = prefs.getStringSet("songs", emptySet())!!.mapNotNull { s ->
            val uri = Uri.parse(s)
            runCatching { contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) Library.Item(uri, it.getString(0), "", 0, false, false) else null } }.getOrNull()
        }
        scanned = Library.scan(this)
        shown = when (tab) {
            0 -> scanned.filter { it.downloaded }
            else -> (scanned.filter { !it.downloaded } + extra).sortedBy { it.title.lowercase() }
        }
        tabs.removeAllViews()
        tabs.addView(chip("Downloaded", tab == 0) { tab = 0; refresh() })
        tabs.addView(chip("On this phone", tab == 1) { tab = 1; refresh() })
        tabs.addView(chip("Add files", false) { picker.launch(arrayOf("audio/*", "video/*")) })
        list.adapter = object : ArrayAdapter<Library.Item>(this, android.R.layout.simple_list_item_2, shown) {
            override fun getView(position: Int, old: android.view.View?, parent: android.view.ViewGroup) =
                (super.getView(position, old, parent) as LinearLayout).apply {
                    val item = shown[position]
                    findViewById<TextView>(android.R.id.text1).run { text = item.title; setTextColor(Color.WHITE); maxLines = 1 }
                    findViewById<TextView>(android.R.id.text2).run {
                        text = listOf(item.artist, if (item.video) "Video" else "", if (item.durationMs > 0) Library.time(item.durationMs) else "")
                            .filter { it.isNotEmpty() }.joinToString(" · ")
                        setTextColor(Color.LTGRAY)
                    }
                    background = Ui.round(Ui.CARD, 56f)
                    setPadding(48, 32, 48, 32)
                }
        }
        val needAccess = !Library.allowed(this)
        empty.text = when {
            needAccess && tab == 0 -> "Allow access to media files to list what you downloaded. Tap here."
            tab == 0 -> "Nothing downloaded yet.\nVideos and audio saved to your Downloads folder appear here and play without internet."
            else -> "No media found.\nTap Add files to pick songs from your phone."
        }
        empty.setOnClickListener { if (needAccess) access.launch(Library.permissions()) }
        list.emptyView = empty
        empty.visibility = if (shown.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE
    }

    override fun onStart() {
        super.onStart()
        refresh()
        val future = MediaController.Builder(this, SessionToken(this, ComponentName(this, Mp3Service::class.java))).buildAsync()
        pending = future
        future.addListener({ if (pending === future) player = runCatching { future.get() }.getOrNull() }, mainExecutor)
        seek.post(tick)
    }

    private fun update() {
        val p = player
        val name = p?.mediaMetadata?.title?.toString()
        title.text = name ?: "Nothing playing"
        sub.text = p?.mediaMetadata?.artist ?: if (name == null) "Pick a song below" else ""
        art.text = name?.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "♪"
        val playing = p?.isPlaying == true
        play.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        // Expressive shape change: round while paused, squircle while playing.
        (art.background as? android.graphics.drawable.GradientDrawable)?.cornerRadius = if (playing) 96f else 160f
        play.background = Ui.round(Ui.ACCENT, if (playing) 64f else 88f)
        shuffle.background = Ui.round(if (p?.shuffleModeEnabled == true) Ui.ACCENT else Ui.TONAL, 60f)
        shuffle.setColorFilter(if (p?.shuffleModeEnabled == true) Ui.ON_ACCENT else Color.LTGRAY)
        val rep = p != null && p.repeatMode != Player.REPEAT_MODE_OFF
        repeat.background = Ui.round(if (rep) Ui.ACCENT else Ui.TONAL, 60f)
        repeat.setColorFilter(if (rep) Ui.ON_ACCENT else Color.LTGRAY)
        if (p != null && p.duration > 0) {
            seek.progress = (p.currentPosition * 1000 / p.duration).toInt()
            elapsed.text = Library.time(p.currentPosition); total.text = Library.time(p.duration)
        } else { seek.progress = 0; elapsed.text = "0:00"; total.text = "0:00" }
    }

    override fun onStop() {
        seek.removeCallbacks(tick)
        pending?.let { MediaController.releaseFuture(it) }
        pending = null
        player = null
        super.onStop()
    }
}
