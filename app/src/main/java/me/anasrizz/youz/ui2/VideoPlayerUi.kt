package me.anasrizz.youz.ui2

import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import me.anasrizz.youz.Library

private val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

/** YouTube-style video player: tap to show controls, double-tap sides to skip 10 seconds, speed, fullscreen, previous and next. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun VideoScreen(player: Player, onBack: () -> Unit, onFullscreen: (Boolean) -> Unit, onBars: (Boolean) -> Unit) {
    var title by remember { mutableStateOf(player.mediaMetadata.title?.toString().orEmpty()) }
    var playing by remember { mutableStateOf(player.isPlaying) }
    var buffering by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0) }
    var duration by remember { mutableLongStateOf(0) }
    var speed by remember { mutableFloatStateOf(1f) }
    var shown by remember { mutableStateOf(true) }
    var seekFlash by remember { mutableStateOf("") }
    var fit by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var skipSide by remember { mutableIntStateOf(0) }
    var skipTotal by remember { mutableIntStateOf(0) }
    var skipAt by remember { mutableLongStateOf(0) }
    var boost by remember { mutableStateOf(false) }
    var normal by remember { mutableFloatStateOf(1f) }
    var locked by remember { mutableStateOf(false) }
    var options by remember { mutableStateOf(false) }
    var loop by remember { mutableStateOf(player.repeatMode == Player.REPEAT_MODE_ONE) }
    val act = androidx.compose.ui.platform.LocalContext.current as android.app.Activity
    val audio = remember { act.getSystemService(android.media.AudioManager::class.java) }
    var dragging by remember { mutableStateOf<Float?>(null) }
    var hideAt by remember { mutableLongStateOf(System.currentTimeMillis() + 3500) }
    val landscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    var index by remember { mutableIntStateOf(player.currentMediaItemIndex) }

    DisposableEffect(player) {
        val l = object : Player.Listener {
            override fun onEvents(p: Player, e: Player.Events) {
                title = p.mediaMetadata.title?.toString().orEmpty(); playing = p.isPlaying
                buffering = p.playbackState == Player.STATE_BUFFERING; duration = p.duration.coerceAtLeast(0)
                index = p.currentMediaItemIndex
                if (p.playbackState == Player.STATE_ENDED) shown = true
            }
        }
        player.addListener(l)
        onDispose { player.removeListener(l); player.repeatMode = Player.REPEAT_MODE_OFF }
    }
    LaunchedEffect(index) { zoom = 1f; panX = 0f; panY = 0f }
    LaunchedEffect(player) { while (true) { position = player.currentPosition; delay(250) } }
    LaunchedEffect(shown, playing, hideAt, dragging) {
        onBars(shown || !landscape)
        if (shown && playing && dragging == null) { delay(maxOf(0, hideAt - System.currentTimeMillis())); if (System.currentTimeMillis() >= hideAt) shown = false }
    }
    LaunchedEffect(seekFlash) { if (seekFlash.isNotEmpty()) { delay(700); seekFlash = "" } }
    fun poke() { shown = true; hideAt = System.currentTimeMillis() + 3500 }
    // Double-tap skip: the controls stay hidden and a soft highlight shows on the tapped side. Keep tapping to add more.
    fun tapSkip(side: Int) {
        val now = System.currentTimeMillis()
        skipTotal = if (side == skipSide && now - skipAt < 900) skipTotal + 10 else 10
        skipSide = side; skipAt = now
        player.seekTo((player.currentPosition + side * 10_000L).coerceIn(0, player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE))
    }
    LaunchedEffect(skipAt) { if (skipAt > 0) { delay(850); if (System.currentTimeMillis() - skipAt >= 800) skipSide = 0 } }
    fun skip(ms: Long) {
        player.seekTo((player.currentPosition + ms).coerceIn(0, player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE))
        seekFlash = if (ms > 0) "+10 s" else "−10 s"; poke()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView({ ctx ->
            PlayerView(ctx).apply {
                useController = false; this.player = player; resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                layoutParams = ViewGroup.LayoutParams(-1, -1)
            }
        }, Modifier.fillMaxSize().graphicsLayer(scaleX = zoom, scaleY = zoom, translationX = panX, translationY = panY), update = { it.resizeMode = when (fit) { 1 -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM; 2 -> AspectRatioFrameLayout.RESIZE_MODE_FILL; else -> AspectRatioFrameLayout.RESIZE_MODE_FIT } })
        // Tap toggles controls; double-tap the left or right half to skip.
        Box(Modifier.fillMaxSize().pointerInput(locked) {
            if (locked) return@pointerInput
            // Pinch with two fingers to zoom (playing or paused) and drag to move around; one finger keeps its usual gestures.
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                do {
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                    if (e.changes.count { it.pressed } >= 2) {
                        val pan = e.calculatePan(); zoom = (zoom * e.calculateZoom()).coerceIn(1f, 4f)
                        val mx = (zoom - 1f) * size.width / 2f; val my = (zoom - 1f) * size.height / 2f
                        panX = (panX + pan.x).coerceIn(-mx, mx); panY = (panY + pan.y).coerceIn(-my, my)
                        e.changes.forEach { it.consume() }
                    }
                } while (e.changes.any { it.pressed })
            }
        }.pointerInput(locked) {
            if (locked) return@pointerInput
            detectTapGestures(
                onTap = { o ->
                    val side = if (o.x < size.width / 2) -1 else 1
                    if (skipSide == side && System.currentTimeMillis() - skipAt < 700) tapSkip(side) else if (shown) shown = false else poke()
                },
                onDoubleTap = { o -> tapSkip(if (o.x < size.width / 2) -1 else 1) },
                // Hold for 2x speed, release to go back.
                onLongPress = { normal = speed; player.setPlaybackSpeed(2f); boost = true },
                onPress = { tryAwaitRelease(); if (boost) { boost = false; player.setPlaybackSpeed(normal) } },
            )
        }.pointerInput(locked) {
            if (locked) return@pointerInput
            // Swipe up or down: left half brightness, right half volume.
            detectVerticalDragGestures { change, dy ->
                if (change.position.x < size.width / 2) {
                    val lp = act.window.attributes
                    val cur = if (lp.screenBrightness < 0) 0.5f else lp.screenBrightness
                    lp.screenBrightness = (cur - dy / size.height).coerceIn(0.02f, 1f); act.window.attributes = lp
                    seekFlash = "Brightness ${(lp.screenBrightness * 100).toInt()}%"
                } else {
                    val max = audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC)
                    val cur = audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)
                    val next = (cur - (dy / size.height * max * 1.6f)).coerceIn(0f, max.toFloat())
                    if (next.toInt() != cur) audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, next.toInt(), 0)
                    seekFlash = "Volume ${audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) * 100 / max}%"
                }
            }
        })
        if (boost) Text("2×", Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp).background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraLarge)
            .padding(horizontal = 16.dp, vertical = 6.dp), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelLarge)
        if (skipSide != 0) Box(
            Modifier.align(if (skipSide < 0) Alignment.CenterStart else Alignment.CenterEnd).fillMaxHeight(.7f).fillMaxWidth(.34f).padding(12.dp)
                .background(Color.White.copy(alpha = .16f), RoundedCornerShape(56.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(if (skipSide < 0) Icons.Rounded.Replay10 else Icons.Rounded.Forward10, null, Modifier.size(40.dp), tint = Color.White)
                Text("${if (skipSide < 0) "−" else "+"}$skipTotal s", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
        }
        if (seekFlash.isNotEmpty()) Text(seekFlash, Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = .6f), MaterialTheme.shapes.extraLarge)
            .padding(horizontal = 20.dp, vertical = 10.dp), color = Color.White, style = MaterialTheme.typography.titleLarge)
        if (buffering) LoadingIndicator(Modifier.align(Alignment.Center).size(56.dp))
        // Locked: touches do nothing except the unlock button, so a pocket or a child can't skip or pause.
        if (locked) FilledTonalIconButton({ locked = false; poke() }, Modifier.align(Alignment.CenterStart).padding(16.dp)) { Icon(Icons.Rounded.Lock, "Unlock controls") }
        if (options) ModalBottomSheet({ options = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Speed", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    speeds.forEach { r -> FilterChip(speed == r, { player.setPlaybackSpeed(r); speed = r }, { Text(if (r == 1f) "1×" else "$r×") }) }
                }
                Text("Picture", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Fit", "Zoom", "Fill").forEachIndexed { i, n -> FilterChip(fit == i, { fit = i }, { Text(n) }) }
                    FilterChip(zoom > 1f, { zoom = 1f; panX = 0f; panY = 0f }, { Text(if (zoom > 1f) "Reset zoom" else "Zoom 1×") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(loop, { loop = !loop; player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF }, { Text("Loop this video") })
                    FilterChip(false, { options = false; locked = true; shown = false }, { Text("Lock controls") })
                }
                Text("Tip: double-tap the sides to skip 10 seconds, hold for 2×, swipe the left side for brightness and the right side for volume, and pinch to zoom.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        AnimatedVisibility(shown && !locked, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(.65f), Color.Transparent, Color.Transparent, Color.Black.copy(.75f))))) {
                Row(Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
                    Text(title, Modifier.weight(1f).padding(horizontal = 4.dp), color = Color.White, maxLines = 1, style = MaterialTheme.typography.titleMedium)
                    IconButton({ locked = true; shown = false }) { Icon(Icons.Rounded.LockOpen, "Lock controls", tint = Color.White) }
                    IconButton({ options = true }) { Icon(Icons.Rounded.MoreVert, "More options", tint = Color.White) }
                    FilledTonalButton({
                        player.setPlaybackSpeed(speeds[(speeds.indexOf(speed).let { if (it < 0) 2 else it } + 1) % speeds.size].also { speed = it }); poke()
                    }) { Text(if (speed == 1f) "1×" else "${speed}×") }
                }
                Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton({ player.seekToPreviousMediaItem(); poke() }, modifier = Modifier.size(56.dp), shapes = IconButtonDefaults.shapes(),
                        enabled = player.hasPreviousMediaItem()) { Icon(Icons.Rounded.SkipPrevious, "Previous video", Modifier.size(30.dp)) }
                    FilledTonalIconButton({ skip(-10_000) }, modifier = Modifier.size(56.dp), shapes = IconButtonDefaults.shapes()) { Icon(Icons.Rounded.Replay10, "Back 10 seconds", Modifier.size(30.dp)) }
                    FilledIconButton({ if (player.isPlaying) player.pause() else player.play(); poke() }, modifier = Modifier.size(80.dp), shapes = IconButtonDefaults.shapes(),
                        colors = IconButtonDefaults.filledIconButtonColors(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)) {
                        Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", Modifier.size(44.dp))
                    }
                    FilledTonalIconButton({ skip(10_000) }, modifier = Modifier.size(56.dp), shapes = IconButtonDefaults.shapes()) { Icon(Icons.Rounded.Forward10, "Forward 10 seconds", Modifier.size(30.dp)) }
                    FilledTonalIconButton({ player.seekToNextMediaItem(); poke() }, modifier = Modifier.size(56.dp), shapes = IconButtonDefaults.shapes(),
                        enabled = player.hasNextMediaItem()) { Icon(Icons.Rounded.SkipNext, "Next video", Modifier.size(30.dp)) }
                }
                Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    val fraction = dragging ?: if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
                    WavySeek(fraction, playing, { f -> if (duration > 0) player.seekTo((duration * f).toLong()); poke() },
                        Modifier.fillMaxWidth(), track = Color.White.copy(alpha = .3f), onDrag = { dragging = it; poke() })
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("${Library.time((fraction * duration).toLong())} / ${Library.time(duration)}", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.weight(1f))
                        FilledTonalButton({ zoom = when { zoom < 1.4f -> 1.5f; zoom < 1.9f -> 2f; zoom < 2.9f -> 3f; else -> 1f }; panX = 0f; panY = 0f; poke() }) { Text("${"%.1f".format(zoom).removeSuffix(".0")}×") }
                        FilledTonalButton({ fit = (fit + 1) % 3; poke() }) { Text(listOf("Fit", "Zoom", "Fill")[fit]) }
                        IconButton({ onFullscreen(!landscape) }) { Icon(if (landscape) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen, if (landscape) "Exit fullscreen" else "Fullscreen", tint = Color.White) }
                    }
                }
            }
        }
    }
}
