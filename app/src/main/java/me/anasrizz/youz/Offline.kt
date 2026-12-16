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
import androidx.media3.ui.PlayerControlView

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
    private lateinit var controls: PlayerControlView
    private var songs = listOf<Pair<Uri, String>>()

    private val picker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        prefs.edit().putStringSet("songs", prefs.getStringSet("songs", emptySet())!! + uris.map { it.toString() }).apply()
        refresh()
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        list = ListView(this)
        controls = PlayerControlView(this).apply { showTimeoutMs = 0 }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            setBackgroundColor(Ui.BG)
            addView(Ui.button(context, "Add MP3 files") { picker.launch(arrayOf("audio/*")) })
            addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(controls, LinearLayout.LayoutParams(-1, (150 * resources.displayMetrics.density).toInt()))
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
        list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, songs.map { it.second })
    }

    override fun onStart() {
        super.onStart()
        val future = MediaController.Builder(this, SessionToken(this, ComponentName(this, Mp3Service::class.java))).buildAsync()
        future.addListener({ player = future.get(); controls.player = player }, mainExecutor)
    }

    override fun onStop() {
        controls.player = null
        player?.release(); player = null
        super.onStop()
    }
}
