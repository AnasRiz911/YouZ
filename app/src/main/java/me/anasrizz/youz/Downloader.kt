package me.anasrizz.youz

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Environment
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Saves videos and audio to this phone with yt-dlp (youtubedl-android, GPLv3) so they can be played offline.
 * Only download what you have the right to keep; this may breach the terms of the site you download from.
 */
object Downloader {
    data class Info(val title: String, val uploader: String, val seconds: Int)
    data class Task(val id: Long, val title: String, val kind: String = "", val progress: Float = 0f, val eta: Long = -1, val state: String = "Starting",
        val size: String = "", val speed: String = "", val error: String = "", val item: Int = 0, val total: Int = 0) {
        val live get() = state == "Starting" || state == "Downloading" || state == "Merging" || state == "Converting"
    }

    val tasks = MutableStateFlow<List<Task>>(emptyList())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val running = mutableMapOf<Long, Job>()
    private var ready = false
    private var updated = false
    private var next = 1L

    fun dir(ctx: Context) = File(ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: ctx.filesDir, "YouZ").apply { mkdirs() }

    /** Finished downloads stored by YouZ. */
    fun files(ctx: Context): List<Library.Item> = dir(ctx).walkTopDown()
        .filter { it.isFile && it.extension.lowercase() in setOf("mp4", "mkv", "webm", "m4a", "mp3", "opus", "ogg", "aac", "wav", "flac") }
        .map { Library.Item(android.net.Uri.fromFile(it), it.nameWithoutExtension, "", 0, it.extension.lowercase() in setOf("mp4", "mkv", "webm"), true) }.toList()

    private val engine = java.util.concurrent.locks.ReentrantLock()
    /** Details already read for a link, so the download can skip reading the page a second time. */
    private class Cached(val file: File, val time: Long)
    private val cached = java.util.concurrent.ConcurrentHashMap<String, Cached>()

    private fun prepare(ctx: Context) {
        if (ready) return
        engine.lock()
        try {
            if (ready) return
            // A damaged install (python files missing) is wiped here so it unpacks again from scratch.
            val flags = ctx.getSharedPreferences("downloader", Context.MODE_PRIVATE)
            if (flags.getBoolean("repair", false)) {
                ctx.noBackupFilesDir.listFiles()?.filter { it.name.startsWith("youtubedl") }?.forEach { it.deleteRecursively() }
                flags.edit().putBoolean("repair", false).putLong("updated", 0L).apply()
            }
            YoutubeDL.getInstance().init(ctx.applicationContext)
            FFmpeg.getInstance().init(ctx.applicationContext)
            ready = true
        } finally { engine.unlock() }
    }

    /**
     * "CANNOT LINK EXECUTABLE ... libandroid-support.so" means the unpacked python files are incomplete (an unpack was
     * cut short). Mark it for repair and restart the app once, which unpacks everything again.
     */
    private fun repairIfBroken(ctx: Context, t: Throwable): Boolean {
        if (!(t.message ?: "").contains("CANNOT LINK EXECUTABLE")) return false
        val prefs = ctx.getSharedPreferences("downloader", Context.MODE_PRIVATE)
        if (System.currentTimeMillis() - prefs.getLong("repaired", 0L) < 10 * 60_000L) return false
        prefs.edit().putBoolean("repair", true).putLong("repaired", System.currentTimeMillis()).apply()
        val launch = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK) ?: return false
        val pending = android.app.PendingIntent.getActivity(ctx, 77, launch, android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_CANCEL_CURRENT)
        ctx.getSystemService(android.app.AlarmManager::class.java).set(android.app.AlarmManager.RTC, System.currentTimeMillis() + 700, pending)
        android.os.Process.killProcess(android.os.Process.myPid())
        return true
    }

    /**
     * Starts the downloader in the background as soon as the app opens or Share is tapped, and updates yt-dlp at most
     * once a day, so nothing waits for either when a link is checked or a download starts.
     */
    fun warmUp(ctx: Context) {
        val app = ctx.applicationContext
        scope.launch {
            runCatching { prepare(app) }
            val prefs = app.getSharedPreferences("downloader", Context.MODE_PRIVATE)
            if (System.currentTimeMillis() - prefs.getLong("updated", 0L) < 24 * 3600_000L || updated) return@launch
            updated = true
            engine.lock()
            try {
                runCatching { YoutubeDL.getInstance().updateYoutubeDL(app, YoutubeDL.UpdateChannel.STABLE) }
                    .onSuccess { prefs.edit().putLong("updated", System.currentTimeMillis()).apply() }
            } finally { engine.unlock() }
        }
    }

    /** Looks the link up without downloading it. The result is kept so the download itself starts faster. */
    suspend fun info(ctx: Context, url: String): Info = withContext(Dispatchers.IO) {
        prepare(ctx)
        // Only waits if the daily update is running right now.
        engine.lock(); engine.unlock()
        val req = YoutubeDLRequest(url)
        req.addOption("--dump-single-json"); req.addOption("--no-playlist"); req.addOption("--skip-download")
        req.addOption("--no-warnings"); req.addOption("--socket-timeout", "15")
        val out = try { YoutubeDL.getInstance().execute(req).out } catch (t: Throwable) { repairIfBroken(ctx, t); throw t }
        val json = org.json.JSONObject(out.substring(out.indexOf('{')))
        val file = File(ctx.cacheDir, "info-" + url.hashCode().toUInt() + ".json").also { it.writeText(json.toString()) }
        cached[url] = Cached(file, System.currentTimeMillis())
        Info(json.optString("title", url), json.optString("uploader", ""), json.optInt("duration", 0))
    }

    /** [height]: 0 = audio as M4A, -1 = audio as MP3, otherwise the video height limit. */
    fun start(ctx: Context, url: String, title: String, height: Int, playlist: Boolean = false) {
        val app = ctx.applicationContext
        val id = next++
        tasks.update { it + Task(id, if (playlist) "Playlist: $title" else title.ifBlank { url }, when { height == 0 -> "Audio (M4A)"; height < 0 -> "Audio (MP3)"; else -> "Video up to ${height}p" }) }
        ContextCompat.startForegroundService(app, Intent(app, DownloadService::class.java))
        running[id] = scope.launch {
            try {
                prepare(app)
                val started = System.currentTimeMillis()
                engine.lock(); engine.unlock()
                val saved = if (playlist) null else cached[url]?.takeIf { it.file.exists() && System.currentTimeMillis() - it.time < 3 * 3600_000L }
                fun request(useSaved: Boolean): YoutubeDLRequest {
                val req = if (useSaved) YoutubeDLRequest(emptyList()).also { it.addOption("--load-info-json", saved!!.file.absolutePath) } else YoutubeDLRequest(url)
                req.addOption("-N", "4")
                req.addOption("-o", dir(app).absolutePath + if (playlist) "/%(playlist_title|Playlist)s/%(playlist_index)02d - %(title).120B.%(ext)s" else "/%(title).120B.%(ext)s")
                req.addOption("--no-mtime"); req.addOption(if (playlist) "--yes-playlist" else "--no-playlist"); req.addOption("--embed-metadata")
                if (height <= 0) {
                    val format = if (height < 0) "mp3" else "m4a"
                    req.addOption("-f", if (height < 0) "bestaudio" else "bestaudio[ext=m4a]/bestaudio"); req.addOption("-x")
                    req.addOption("--audio-format", format)
                    if (height < 0) req.addOption("--audio-quality", "0")
                } else {
                    req.addOption("-f", "bv*[height<=$height]+ba/b[height<=$height]/b"); req.addOption("--merge-output-format", "mp4")
                }
                return req
                }
                val onLine: (Float, Long, String) -> Unit = { progress, eta, line ->
                    Regex("""Destination:\s+.*/([^/]+)\.\w+$""").find(line)?.let { m -> tasks.update { l -> l.map { if (it.id == id && (it.title.startsWith("http") || it.title.isEmpty())) it.copy(title = m.groupValues[1]) else it } } }
                    val size = Regex("""of\s+~?\s*([\d.]+\s?\w+)""").find(line)?.groupValues?.get(1).orEmpty()
                    val speed = Regex("""at\s+([\d.]+\s?\w+/s)""").find(line)?.groupValues?.get(1).orEmpty()
                    Regex("""Downloading item (\d+) of (\d+)""").find(line)?.let { m ->
                        tasks.update { l -> l.map { if (it.id == id) it.copy(item = m.groupValues[1].toInt(), total = m.groupValues[2].toInt(), progress = 0f) else it } }
                    }
                    val stage = when {
                        line.contains("[Merger]") -> "Merging"
                        line.contains("[ExtractAudio]") || line.contains("[VideoConvertor]") || line.contains("[Fixup") -> "Converting"
                        else -> "Downloading"
                    }
                    tasks.update { l -> l.map {
                        if (it.id != id) it else if (stage == "Downloading") it.copy(progress = progress.coerceAtLeast(0f) / 100f, eta = eta, state = stage,
                            size = size.ifEmpty { it.size }, speed = speed.ifEmpty { it.speed })
                        else it.copy(state = stage, progress = 1f, speed = "")
                    } }
                }
                // If the saved details have gone stale, fall back to reading the page again.
                try { YoutubeDL.getInstance().execute(request(saved != null), "yz$id", onLine) }
                catch (e: Exception) { if (saved == null || e is kotlinx.coroutines.CancellationException || !running.containsKey(id)) throw e; YoutubeDL.getInstance().execute(request(false), "yz$id", onLine) }
                if (playlist) {
                    // Everything this download saved into its own folder becomes a playlist.
                    val made = files(app).filter { java.io.File(it.uri.path!!).lastModified() >= started - 5000 && java.io.File(it.uri.path!!).parentFile != dir(app) }
                    made.groupBy { java.io.File(it.uri.path!!).parentFile!!.name }.forEach { (name, list) ->
                        Playlists.create(app, name, list.sortedBy { it.uri.path }.map { it.id })
                    }
                }
                tasks.update { l -> l.map { if (it.id == id) it.copy(progress = 1f, state = "Done") else it } }
            } catch (t: Throwable) {
                repairIfBroken(app, t)
                if (t is kotlinx.coroutines.CancellationException) throw t
                tasks.update { l -> l.map { if (it.id == id) it.copy(state = "Failed", error = (t.message ?: t.javaClass.simpleName).lines().last { s -> s.isNotBlank() }.take(160)) else it } }
            } finally { running.remove(id) }
        }
    }

    fun cancel(id: Long) {
        runCatching { YoutubeDL.getInstance().destroyProcessById("yz$id") }
        running.remove(id)?.cancel()
        tasks.update { l -> l.filter { it.id != id } }
    }

    fun clearFinished() = tasks.update { l -> l.filter { it.live } }
    fun active() = tasks.value.any { it.live }
}

class DownloadService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watcher: Job? = null

    private fun notification(text: String, progress: Int): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("downloads", "Downloads", NotificationManager.IMPORTANCE_LOW))
        return NotificationCompat.Builder(this, "downloads").setSmallIcon(R.drawable.ic_note).setContentTitle("YouZ downloads")
            .setContentText(text).setOngoing(true).setOnlyAlertOnce(true).setProgress(100, progress, progress == 0).build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val first = notification("Starting…", 0)
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 29) startForeground(7, first, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            else startForeground(7, first)
        }
        if (watcher == null) watcher = scope.launch {
            Downloader.tasks.collect { list ->
                val live = list.filter { it.live }
                if (live.isEmpty()) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(); return@collect }
                val avg = (live.map { it.progress }.average() * 100).toInt()
                getSystemService(NotificationManager::class.java).notify(7, notification("${live.size} downloading · $avg%", avg))
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() { scope.coroutineContext[Job]?.cancel(); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}
