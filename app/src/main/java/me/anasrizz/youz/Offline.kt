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
import androidx.activity.result.IntentSenderRequest
import android.view.Gravity

class Mp3Service : MediaSessionService() {
    private var session: MediaSession? = null

    companion object {
        /** Minutes chosen for the sleep timer, 0 when off. */
        var minutes = 0
        private val handler = android.os.Handler(android.os.Looper.getMainLooper())
        private var player: Player? = null
        /** The offline player, for the YouTube-or-audio prompt. */
        val audioPlayer: Player? get() = player
        /** True while the user chose to hear offline audio and YouTube together. */
        var both = false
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
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying && !both) MainActivity.media?.pause()
                // Back to normal once the audio stops: own audio focus and full volume again.
                if (!isPlaying && both) { both = false; player.setAudioAttributes(AudioAttributes.DEFAULT, true); player.volume = 1f }
            }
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
    private val model = me.anasrizz.youz.ui2.OfflineModel()
    private var expanded by mutableStateOf(false)
    private var downloadUrl by mutableStateOf<String?>(null)
    private var autoCheck by mutableStateOf(false)

    private val picker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { runCatching { contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        prefs.edit().putStringSet("songs", prefs.getStringSet("songs", emptySet())!! + uris.map { it.toString() }).apply()
        refresh()
    }
    private val access = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }
    private val deleteRequest = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { refresh() }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        expanded = intent.getBooleanExtra("expand", false)
        intent.getStringExtra("downloadUrl")?.let { downloadUrl = it; autoCheck = true }
        if (intent.getBooleanExtra("download", false)) downloadUrl = MainActivity.pageUrl.takeIf { it.contains("youtu") }.orEmpty()
        val host = androidx.compose.ui.platform.ComposeView(this).apply {
            setContent {
                me.anasrizz.youz.ui2.YouzTheme {
                    val player = me.anasrizz.youz.ui2.rememberPlayerState(this@OfflineActivity)
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize()) {
                            me.anasrizz.youz.ui2.OfflineScreen(
                                player, model, { access.launch(Library.permissions()) }, { picker.launch(arrayOf("audio/*", "video/*")) },
                                { downloadUrl = MainActivity.pageUrl.takeIf { it.contains("youtu") }.orEmpty() },
                                { list, index ->
                                    player.controller?.pause()
                                    startActivity(Intent(this@OfflineActivity, VideoPlayerActivity::class.java)
                                        .putStringArrayListExtra("uris", ArrayList(list.map { it.uri.toString() }))
                                        .putStringArrayListExtra("titles", ArrayList(list.map { it.title }))
                                        .putExtra("index", index))
                                },
                                { list -> delete(list) }, { item, name -> rename(item, name) },
                                androidx.compose.ui.Modifier.weight(1f))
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
                            if (now != done) { done = now; refresh() }
                        }
                    }
                    downloadUrl?.let { me.anasrizz.youz.ui2.DownloadDialog(it, autoCheck) { downloadUrl = null; autoCheck = false; refresh() } }
                    androidx.activity.compose.BackHandler(expanded || model.open != null || model.selecting) {
                        when { expanded -> expanded = false; model.selecting -> { model.selecting = false; model.selected = emptySet() }; else -> model.open = null }
                    }
                }
            }
        }
        setContentView(Ui.withDock(this, "Offline", host, mini = false))
        refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("expand", false)) expanded = true
        intent.getStringExtra("downloadUrl")?.let { downloadUrl = it; autoCheck = true }
    }

    private fun delete(list: List<Library.Item>) {
        val own = list.filter { it.uri.scheme == "file" }
        own.forEach { java.io.File(it.uri.path!!).delete() }
        val media = list.filter { it.uri.authority == "media" }
        val picked = list.filter { it !in own && it !in media }
        if (picked.isNotEmpty()) prefs.edit().putStringSet("songs", prefs.getStringSet("songs", emptySet())!! - picked.map { it.id }.toSet()).apply()
        if (media.isNotEmpty()) {
            if (Build.VERSION.SDK_INT >= 30) {
                runCatching { deleteRequest.launch(IntentSenderRequest.Builder(android.provider.MediaStore.createDeleteRequest(contentResolver, media.map { it.uri }).intentSender).build()) }
            } else media.forEach { runCatching { contentResolver.delete(it.uri, null, null) } }
        }
        Playlists.forget(this, list.map { it.id })
        Downloader.tasks.value.filter { t -> t.state == "Done" && list.any { it.title == t.title } }.forEach { Downloader.cancel(it.id) }
        refresh()
    }

    private fun rename(item: Library.Item, wanted: String) {
        val file = java.io.File(item.uri.path ?: return)
        val clean = wanted.replace(Regex("""[\\/:*?"<>|]"""), " ").trim().ifEmpty { return }
        val target = java.io.File(file.parentFile, clean + "." + file.extension)
        if (target.exists() || !file.renameTo(target)) {
            Toast.makeText(this, "Could not rename. That name may already exist.", Toast.LENGTH_LONG).show()
            return
        }
        Playlists.replace(this, item.id, Uri.fromFile(target).toString())
        refresh()
    }

    private fun refresh() {
        val extra = prefs.getStringSet("songs", emptySet())!!.mapNotNull { s ->
            val uri = Uri.parse(s)
            val video = contentResolver.getType(uri)?.startsWith("video") == true
            runCatching { contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) Library.Item(uri, it.getString(0), "", 0, video, false) else null } }.getOrNull()
        }
        val mine = Downloader.files(this)
        model.items = (Library.scan(this) + extra + mine).distinctBy { it.id }
        model.playlists = Playlists.all(this)
        model.bgIssues = BackgroundHealth.problems(this)
        model.needAccess = !Library.allowed(this)
        model.youzBytes = mine.sumOf { java.io.File(it.uri.path!!).length() }
        runCatching {
            val stat = android.os.StatFs(android.os.Environment.getExternalStorageDirectory().path)
            model.totalBytes = stat.totalBytes; model.freeBytes = stat.availableBytes
        }
        model.selected = model.selected.filter { id -> model.items.any { it.id == id } }.toSet()
    }

    override fun onStart() { super.onStart(); refresh() }
}
