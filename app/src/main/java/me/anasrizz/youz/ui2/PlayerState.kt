package me.anasrizz.youz.ui2

import android.content.ComponentName
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import me.anasrizz.youz.Mp3Service

/** Live view of the offline player (the Mp3Service session), readable from Compose. */
class PlayerState(private val activity: ComponentActivity) {
    var controller by mutableStateOf<MediaController?>(null); private set
    var title by mutableStateOf<String?>(null); private set
    var artist by mutableStateOf(""); private set
    var art by mutableStateOf<ImageBitmap?>(null); private set
    var playing by mutableStateOf(false); private set
    var buffering by mutableStateOf(false); private set
    var shuffle by mutableStateOf(false); private set
    var repeat by mutableStateOf(Player.REPEAT_MODE_OFF); private set
    var mediaId by mutableStateOf<String?>(null); private set
    var position by mutableLongStateOf(0); private set
    var duration by mutableLongStateOf(0); private set
    val loaded get() = title != null || mediaId != null

    private var pending: ListenableFuture<MediaController>? = null
    private var artKey: Any? = null
    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync(player)
    }

    fun start() {
        // Already connecting or connected: opening a second connection leaked the first one, which crashed on release.
        if (pending != null) return
        val app = activity.applicationContext
        val future = MediaController.Builder(app, SessionToken(app, ComponentName(app, Mp3Service::class.java))).buildAsync()
        pending = future
        future.addListener({
            if (pending !== future) return@addListener
            val c = runCatching { future.get() }.getOrNull() ?: return@addListener
            controller = c; c.addListener(listener); sync(c)
        }, activity.mainExecutor)
    }

    fun stop() {
        controller?.removeListener(listener)
        val f = pending; pending = null; controller = null
        if (f != null) runCatching { MediaController.releaseFuture(f) }
    }

    fun poll() { controller?.let { position = it.currentPosition; duration = it.duration.coerceAtLeast(0) } }

    private fun sync(p: Player) {
        val m = p.mediaMetadata
        title = if (p.mediaItemCount == 0) null else (m.title?.toString() ?: "Playing")
        artist = m.artist?.toString().orEmpty()
        mediaId = p.currentMediaItem?.mediaId
        playing = p.isPlaying
        buffering = p.playbackState == Player.STATE_BUFFERING && p.playWhenReady
        shuffle = p.shuffleModeEnabled
        repeat = p.repeatMode
        val data = m.artworkData
        if (data !== artKey) {
            artKey = data
            art = data?.let { runCatching { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }.getOrNull() }
        }
        poll()
    }
}

@Composable
fun rememberPlayerState(activity: ComponentActivity): PlayerState {
    val state = remember { PlayerState(activity) }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) state.start() else if (event == Lifecycle.Event.ON_STOP) state.stop()
        }
        activity.lifecycle.addObserver(observer)
        if (activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) state.start()
        onDispose { activity.lifecycle.removeObserver(observer); state.stop() }
    }
    return state
}
