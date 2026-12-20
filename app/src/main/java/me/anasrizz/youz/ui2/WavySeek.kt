package me.anasrizz.youz.ui2

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/**
 * The squiggly progress line: the played part waves while playing, the rest is a flat track.
 * Tap or drag to seek; [onSeek] gets a fraction from 0 to 1. Same look as the Wisp browser's player.
 */
@Composable
fun WavySeek(
    value: Float, waving: Boolean, onSeek: (Float) -> Unit, modifier: Modifier = Modifier,
    height: Dp = 40.dp, track: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .3f),
    color: Color = MaterialTheme.colorScheme.primary, onDrag: (Float?) -> Unit = {},
) {
    val amp by animateFloatAsState(if (waving) 1f else 0f, spring(dampingRatio = 0.5f, stiffness = 200f), label = "amp")
    val phase by rememberInfiniteTransition(label = "wave").animateFloat(0f, (2 * PI).toFloat(),
        infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "phase")
    var drag by remember { mutableStateOf<Float?>(null) }
    val shown = drag ?: value
    Canvas(modifier.height(height).pointerInput(Unit) {
        detectTapGestures { onSeek((it.x / size.width).coerceIn(0f, 1f)) }
    }.pointerInput(Unit) {
        detectHorizontalDragGestures(
            onDragStart = { drag = (it.x / size.width).coerceIn(0f, 1f); onDrag(drag) },
            onDragEnd = { drag?.let(onSeek); drag = null; onDrag(null) }, onDragCancel = { drag = null; onDrag(null) },
        ) { c, _ -> drag = (c.position.x / size.width).coerceIn(0f, 1f); onDrag(drag) }
    }) {
        val w = size.width; val cy = size.height / 2; val x = w * shown.coerceIn(0f, 1f)
        val stroke = (size.height / 8f).coerceIn(3.dp.toPx(), 5.dp.toPx()); val a = stroke * amp; val len = 26.dp.toPx()
        drawLine(track, Offset(x, cy), Offset(w, cy), stroke, StrokeCap.Round)
        val path = Path()
        var px = 0f
        path.moveTo(0f, cy)
        while (px < x) { px += 3f; path.lineTo(px.coerceAtMost(x), cy + a * sin((px / len) * 2 * PI.toFloat() - phase)) }
        drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round))
        drawCircle(color, stroke * 1.8f, Offset(x, cy))
    }
}
