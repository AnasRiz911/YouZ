package me.anasrizz.youz.ui2

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import me.anasrizz.youz.Ui

/** Material 3 Expressive theme built from the palette chosen in YouZ (wallpaper colours or a preset). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun YouzTheme(content: @Composable () -> Unit) {
    val accent = Color(Ui.ACCENT); val onAccent = Color(Ui.ON_ACCENT)
    val bg = Color(Ui.BG); val card = Color(Ui.CARD); val tonal = Color(Ui.TONAL)
    MaterialExpressiveTheme(
        colorScheme = darkColorScheme(
            primary = accent, onPrimary = onAccent,
            primaryContainer = tonal, onPrimaryContainer = accent,
            secondaryContainer = tonal, onSecondaryContainer = Color.White,
            background = bg, onBackground = Color.White,
            surface = bg, onSurface = Color.White,
            surfaceVariant = tonal, onSurfaceVariant = Color(0xFFCAC4D0),
            surfaceContainer = card, surfaceContainerHigh = tonal, surfaceContainerHighest = tonal,
        ),
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}
