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
import android.graphics.Color
import android.view.Gravity

class Mp3Service : MediaSessionService() {
    private var session: MediaSession? = null
    override fun onCreate() {
        super.onCreate()
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(AudioAttributes.DEFAULT, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL).build()
        session = MediaSession.Builder(this, player).setSessionActivity(PendingIntent.getActivity(
            this, 3, Intent(this, OfflineActivity::class.java), PendingIntent.FLAG_IMMUTABLE)).build()
        setMediaNotificationProvider(DefaultMediaNotificationProvider.Builder(this).build()
            .apply { setSmallIcon(R.drawable.ic_note) })
    }
    override fun onGetSession(info: MediaSession.ControllerInfo) = session
    override fun onTaskRemoved(root: Intent?) {
        if (session?.player?.playWhenReady != true) stopSelf()
    }
    override fun onDestroy() {
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}

class OfflineActivity : ComponentActivity() {
    private var player: MediaController? = null
    private val prefs by lazy { getSharedPreferences("library", MODE_PRIVATE) }
    private lateinit var list: ListView
    private lateinit var now: TextView
    private lateinit var seek: SeekBar
    private lateinit var play: Button
    private val tick = object : Runnable {
        override fun run() { update(); seek.postDelayed(this, 500) }
    }
    private var songs = listOf<Pair<Uri, String>>()

    private val picker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        prefs.edit().putStringSet("songs", prefs.getStringSet("songs", emptySet())!! + uris.map { it.toString() }).apply()
        refresh()
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        list = ListView(this).apply { divider = null; dividerHeight = 16; setPadding(0, 16, 0, 16); clipToPadding = false }
        now = TextView(this).apply { textSize = 18f; setTextColor(Color.WHITE); maxLines = 2; gravity = Gravity.CENTER }
        seek = SeekBar(this).apply {
            max = 1000
            progressTintList = android.content.res.ColorStateList.valueOf(Ui.ACCENT)
            thumbTintList = progressTintList
            setPadding(32, 32, 32, 32)
        }
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                if (fromUser) player?.run { if (duration > 0) seekTo(duration * value / 1000) }
            }
            override fun onStartTrackingTouch(bar: SeekBar) {}
            override fun onStopTrackingTouch(bar: SeekBar) {}
        })
        play = Ui.button(this, "Play") { player?.run { if (isPlaying) pause() else play() }; update() }
        fun weighted(button: Button, weight: Float) = button.apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, weight).apply { setMargins(8, 0, 8, 0) }
        }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.round(Ui.CARD, 96f)
            setPadding(32, 40, 32, 32)
            addView(now)
            addView(seek)
            addView(LinearLayout(context).apply {
                addView(weighted(Ui.button(context, "Prev") { player?.seekToPrevious() }, 1f))
                addView(weighted(play, 1.5f))
                addView(weighted(Ui.button(context, "Next") { player?.seekToNext() }, 1f))
            })
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            setBackgroundColor(Ui.BG)
            addView(Ui.button(context, "Add MP3 files") { picker.launch(arrayOf("audio/*")) })
            addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(controls)
        }
        setContentView(Ui.withDock(this, "Offline", content))
        list.setOnItemClickListener { _, _, index, _ ->
            player?.run {
                setMediaItems(songs.map { (uri, name) -> MediaItem.Builder().setMediaId(uri.toString()).setUri(uri)
                    .setMediaMetadata(MediaMetadata.Builder().setTitle(name).build()).build() }, index, 0)
                prepare(); play()
            }
        }
        refresh()
    }

    private fun refresh() {
        // Files that were deleted or lost permission are skipped.
        songs = prefs.getStringSet("songs", emptySet())!!.mapNotNull { s ->
            val uri = Uri.parse(s)
            runCatching { contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) uri to it.getString(0) else null } }.getOrNull()
        }.sortedBy { it.second.lowercase() }
        list.adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, songs.map { it.second }) {
            override fun getView(position: Int, old: android.view.View?, parent: android.view.ViewGroup) =
                (super.getView(position, old, parent) as TextView).apply {
                    setTextColor(Color.WHITE)
                    background = Ui.round(Ui.CARD, 56f)
                    setPadding(48, 40, 48, 40)
                }
        }
    }

    override fun onStart() {
        super.onStart()
        val future = MediaController.Builder(this, SessionToken(this, ComponentName(this, Mp3Service::class.java))).buildAsync()
        future.addListener({ player = future.get() }, mainExecutor)
        seek.post(tick)
    }

    private fun update() {
        val p = player
        now.text = p?.mediaMetadata?.title ?: "Nothing playing"
        play.text = if (p?.isPlaying == true) "Pause" else "Play"
        if (p != null && p.duration > 0) seek.progress = (p.currentPosition * 1000 / p.duration).toInt()
        else seek.progress = 0
    }

    override fun onStop() {
        seek.removeCallbacks(tick)
        player?.release(); player = null
        super.onStop()
    }
}
