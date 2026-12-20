package me.anasrizz.youz.ui2

// The layouts below are adapted from "The Music App" by Ivorisnoob (MiniPlayer, ExpandablePlayer and
// PlayerSheetContent), licensed CC BY-NC 4.0: https://github.com/Ivorisnoob/TheMusicApp
// Changes: rewritten to read YouZ's offline player session, simplified, and recoloured with YouZ's theme.

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlinx.coroutines.delay
import me.anasrizz.youz.Library

/** Pop-up player: a pill with a progress ring around the artwork, play/pause and next. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiniPlayerBar(state: PlayerState, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    LaunchedEffect(state.playing) { while (state.playing) { state.poll(); delay(500) } }
    val progress = if (state.duration > 0) (state.position.toFloat() / state.duration).coerceIn(0f, 1f) else 0f
    val ring = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .2f)
    // Swipe the pill sideways to change song, or down to stop the music and hide the player.
    val ox = remember { androidx.compose.animation.core.Animatable(0f) }
    val oy = remember { androidx.compose.animation.core.Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val swipe = Modifier
        .offset { androidx.compose.ui.unit.IntOffset(ox.value.toInt(), oy.value.toInt()) }
        .graphicsLayer { alpha = (1f - kotlin.math.max(0f, kotlin.math.abs(ox.value) - size.width * .3f) / (size.width * .5f) - kotlin.math.max(0f, oy.value) / (size.width * 1.2f)).coerceIn(.2f, 1f) }
        .pointerInput(Unit) {
            detectDragGestures(
                onDragEnd = {
                    scope.launch {
                        val w = size.width.toFloat(); val h = size.height.toFloat()
                        when {
                            // Far to either side: stop the music and hide the player.
                            kotlin.math.abs(ox.value) > w * .6f && kotlin.math.abs(ox.value) > oy.value -> {
                                ox.animateTo(if (ox.value > 0) w * 1.5f else -w * 1.5f, tween(160))
                                state.controller?.run { stop(); clearMediaItems() }
                                oy.snapTo(0f); ox.snapTo(0f)
                            }
                            // Swipe right: next song. Swipe left: previous song.
                            ox.value > w * .22f && ox.value > oy.value -> {
                                ox.animateTo(w, tween(120)); state.controller?.seekToNext(); ox.snapTo(0f)
                            }
                            ox.value < -w * .22f && -ox.value > oy.value -> {
                                ox.animateTo(-w, tween(120)); state.controller?.seekToPrevious(); ox.snapTo(0f)
                            }
                            oy.value > h * .6f -> {
                                oy.animateTo(h * 4, tween(160))
                                state.controller?.run { stop(); clearMediaItems() }
                                oy.snapTo(0f); ox.snapTo(0f)
                            }
                            else -> { launch { ox.animateTo(0f, spring(0.6f, 400f)) }; oy.animateTo(0f, spring(0.6f, 400f)) }
                        }
                    }
                },
                onDragCancel = { scope.launch { ox.animateTo(0f); oy.animateTo(0f) } },
            ) { change, drag ->
                change.consume()
                scope.launch { ox.snapTo(ox.value + drag.x); oy.snapTo((oy.value + drag.y).coerceAtLeast(0f)) }
            }
        }
    Surface(
        onClick = onOpen, modifier = modifier.then(swipe).fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = RoundedCornerShape(32.dp),
        shadowElevation = 8.dp, tonalElevation = 4.dp,
    ) {
        Column(Modifier.padding(horizontal = 8.dp).padding(top = 8.dp, bottom = 2.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant), Alignment.Center) {
                val art = state.art
                if (art != null) Image(art, null, Modifier.size(52.dp), contentScale = ContentScale.Crop)
                else Icon(Icons.Rounded.MusicNote, null, Modifier.size(24.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(state.title ?: "", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.artist.ifEmpty { "On this phone" }, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (state.buffering) {
                Box(Modifier.size(44.dp), Alignment.Center) { LoadingIndicator(Modifier.size(24.dp), color = MaterialTheme.colorScheme.primary) }
            } else {
                FilledIconButton(
                    onClick = { state.controller?.run { if (isPlaying) pause() else play() } }, modifier = Modifier.size(44.dp),
                    shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledIconButtonColors(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary),
                ) { Icon(if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (state.playing) "Pause" else "Play") }
            }
            Spacer(Modifier.width(8.dp))
            FilledTonalIconButton(onClick = { state.controller?.seekToNext() }, modifier = Modifier.size(44.dp), shapes = IconButtonDefaults.shapes()) {
                Icon(Icons.Rounded.SkipNext, "Next")
            }
        }
        WavySeek(progress, state.playing, { f -> state.controller?.run { if (duration > 0) seekTo((duration * f).toLong()) } }, Modifier.fillMaxWidth().padding(horizontal = 6.dp), height = 22.dp)
        }
    }
}

/** Full-screen player: drifting colour mist, artwork that changes shape with playback, seek bar and round controls. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FullPlayer(state: PlayerState, onClose: () -> Unit, modifier: Modifier = Modifier) {
    LaunchedEffect(state.playing) { while (true) { state.poll(); delay(300) } }
    val scheme = MaterialTheme.colorScheme
    val drift by rememberInfiniteTransition(label = "mist").animateFloat(
        0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "drift")
    // Corner radius percent: round while paused, a softer square while playing.
    val corner by animateIntAsState(if (state.playing) 22 else 50, label = "shape")
    val scale by animateFloatAsState(if (state.playing) 1f else .88f, label = "scale")
    var dragging by remember { mutableStateOf<Float?>(null) }
    val fraction = dragging ?: if (state.duration > 0) (state.position.toFloat() / state.duration).coerceIn(0f, 1f) else 0f

    Box(modifier.fillMaxSize().background(scheme.background)) {
        Canvas(Modifier.fillMaxSize()) {
            val t = drift * 6.2832f
            fun blob(color: Color, fx: Float, fy: Float, r: Float, ph: Float) {
                val c = androidx.compose.ui.geometry.Offset(
                    size.width * (fx + .12f * kotlin.math.sin(t + ph)), size.height * (fy + .08f * kotlin.math.cos(t + ph)))
                drawCircle(Brush.radialGradient(listOf(color.copy(alpha = .45f), Color.Transparent), c, size.minDimension * r), size.minDimension * r, c)
            }
            blob(scheme.primary, .25f, .2f, .75f, 0f)
            blob(scheme.tertiary, .8f, .55f, .7f, 2f)
            blob(scheme.secondary, .3f, .9f, .8f, 4f)
        }
        Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClose) { Icon(Icons.Rounded.KeyboardArrowDown, "Close player", Modifier.size(32.dp)) }
                Text("Playing offline", Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant)
                Spacer(Modifier.size(48.dp))
            }
            Spacer(Modifier.weight(.5f))
            Box(
                Modifier.fillMaxWidth(.82f).aspectRatio(1f).padding((16 * (1f - scale) * 8).dp)
                    .clip(RoundedCornerShape(corner)).background(scheme.primaryContainer),
                Alignment.Center,
            ) {
                val art = state.art
                if (art != null) Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Icon(Icons.Rounded.MusicNote, null, Modifier.size(96.dp), scheme.onPrimaryContainer)
            }
            Spacer(Modifier.weight(.6f))
            Text(state.title ?: "Nothing playing", style = MaterialTheme.typography.headlineSmall, maxLines = 2,
                overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            Text(state.artist, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, maxLines = 1)
            Spacer(Modifier.height(16.dp))
            WavySeek(fraction, state.playing, { f -> state.controller?.run { if (duration > 0) seekTo((duration * f).toLong()) } },
                Modifier.fillMaxWidth(), onDrag = { dragging = it })
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                Text(Library.time((fraction * state.duration).toLong()), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text(Library.time(state.duration), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                FilledTonalIconButton({ state.controller?.run { shuffleModeEnabled = !shuffleModeEnabled } }, modifier = Modifier.size(52.dp), shapes = IconButtonDefaults.shapes(),
                    colors = if (state.shuffle) IconButtonDefaults.filledIconButtonColors(scheme.primary, scheme.onPrimary) else IconButtonDefaults.filledTonalIconButtonColors()) {
                    Icon(Icons.Rounded.Shuffle, "Shuffle")
                }
                FilledTonalIconButton({ state.controller?.seekToPrevious() }, modifier = Modifier.size(64.dp), shapes = IconButtonDefaults.shapes()) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", Modifier.size(32.dp))
                }
                if (state.buffering) Box(Modifier.size(88.dp), Alignment.Center) { LoadingIndicator(Modifier.size(48.dp)) }
                else FilledIconButton({ state.controller?.run { if (isPlaying) pause() else play() } }, modifier = Modifier.size(88.dp), shapes = IconButtonDefaults.shapes(),
                    colors = IconButtonDefaults.filledIconButtonColors(scheme.primary, scheme.onPrimary)) {
                    Icon(if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (state.playing) "Pause" else "Play", Modifier.size(44.dp))
                }
                FilledTonalIconButton({ state.controller?.seekToNext() }, modifier = Modifier.size(64.dp), shapes = IconButtonDefaults.shapes()) {
                    Icon(Icons.Rounded.SkipNext, "Next", Modifier.size(32.dp))
                }
                FilledTonalIconButton({ state.controller?.run { repeatMode = if (repeatMode == Player.REPEAT_MODE_OFF) Player.REPEAT_MODE_ALL else if (repeatMode == Player.REPEAT_MODE_ALL) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF } },
                    modifier = Modifier.size(52.dp), shapes = IconButtonDefaults.shapes(),
                    colors = if (state.repeat != Player.REPEAT_MODE_OFF) IconButtonDefaults.filledIconButtonColors(scheme.primary, scheme.onPrimary) else IconButtonDefaults.filledTonalIconButtonColors()) {
                    Icon(if (state.repeat == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, "Repeat")
                }
            }
            Spacer(Modifier.weight(.4f))
        }
    }
}
