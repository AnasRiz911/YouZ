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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
    private val prefs by lazy { getSharedPreferences("library", MODE_PRIVATE) }
    private var tab by mutableIntStateOf(0)
    private var items by mutableStateOf(listOf<Library.Item>())
    private var needAccess by mutableStateOf(false)
    private var expanded by mutableStateOf(false)
    private var downloadUrl by mutableStateOf<String?>(null)

    private val picker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { runCatching { contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        prefs.edit().putStringSet("songs", prefs.getStringSet("songs", emptySet())!! + uris.map { it.toString() }).apply()
        tab = 1
        refresh()
    }
    private val access = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        expanded = intent.getBooleanExtra("expand", false)
        if (intent.getBooleanExtra("download", false)) downloadUrl = MainActivity.pageUrl.takeIf { it.contains("youtu") }.orEmpty()
        val host = androidx.compose.ui.platform.ComposeView(this).apply {
            setContent {
                me.anasrizz.youz.ui2.YouzTheme {
                    val player = me.anasrizz.youz.ui2.rememberPlayerState(this@OfflineActivity)
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize()) {
                            me.anasrizz.youz.ui2.OfflineLibrary(
                                player, tab, { tab = it; refresh() }, items, needAccess,
                                { access.launch(Library.permissions()) }, { picker.launch(arrayOf("audio/*", "video/*")) },
{ downloadUrl = MainActivity.pageUrl.takeIf { it.contains("youtu") }.orEmpty() },
                                { list, index ->
                                    player.controller?.pause()
                                    startActivity(Intent(this@OfflineActivity, VideoPlayerActivity::class.java)
                                        .putStringArrayListExtra("uris", ArrayList(list.map { it.uri.toString() }))
                                        .putStringArrayListExtra("titles", ArrayList(list.map { it.title }))
                                        .putExtra("index", index))
                                },
                                { item -> remove(item) }, androidx.compose.ui.Modifier.weight(1f))
                            if (player.loaded) me.anasrizz.youz.ui2.MiniPlayerBar(player, { expanded = true })
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            expanded, enter = androidx.compose.animation.slideInVertically { it } + androidx.compose.animation.fadeIn(),
                            exit = androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut()) {
                            me.anasrizz.youz.ui2.FullPlayer(player, { expanded = false })
                        }
                    }
                    androidx.compose.runtime.LaunchedEffect(Unit) {
                        var done = 0
                        Downloader.tasks.collect { list ->
                            val now = list.count { it.state == "Done" }
                            if (now != done) { done = now; refresh(); tab = 0 }
                        }
                    }
                    downloadUrl?.let { me.anasrizz.youz.ui2.DownloadDialog(it) { downloadUrl = null; refresh() } }
                    androidx.activity.compose.BackHandler(expanded) { expanded = false }
                }
            }
        }
        setContentView(Ui.withDock(this, "Offline", host, mini = false))
        refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("expand", false)) expanded = true
    }

    private fun remove(item: Library.Item) {
        if (item.uri.scheme == "file") {
            Sheet(this, "Delete download?", "\"${item.title}\" will be removed from your phone. This cannot be undone.")
                .button("Delete") {
                    java.io.File(item.uri.path!!).delete()
                    Downloader.tasks.value.filter { it.state == "Done" && it.title == item.title }.forEach { Downloader.cancel(it.id) }
                    refresh()
                }.button("Keep").show()
        } else if (item.uri.authority == "media") {
            Sheet(this, item.title, "Files found on this phone are managed by Android. Delete them in your Files app.").button("OK").show()
        } else {
            Sheet(this, item.title, "Remove from this list? The file stays on your device.")
                .button("Remove") {
                    prefs.edit().putStringSet("songs", prefs.getStringSet("songs", emptySet())!! - item.uri.toString()).apply()
                    refresh()
                }.button("Cancel").show()
        }
    }

    private fun refresh() {
        val extra = prefs.getStringSet("songs", emptySet())!!.mapNotNull { s ->
            val uri = Uri.parse(s)
            runCatching { contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) Library.Item(uri, it.getString(0), "", 0, false, false) else null } }.getOrNull()
        }
        val scanned = Library.scan(this) + Downloader.files(this)
        needAccess = !Library.allowed(this)
        items = if (tab == 0) scanned.filter { it.downloaded }
        else (scanned.filter { !it.downloaded } + extra).sortedBy { it.title.lowercase() }
    }

    override fun onStart() { super.onStart(); refresh() }
}
