package me.anasrizz.youz

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import me.anasrizz.youz.ui2.VideoScreen
import me.anasrizz.youz.ui2.YouzTheme

/** Plays downloaded videos full screen with Material 3 Expressive controls. */
class VideoPlayerActivity : ComponentActivity() {
    private var player: ExoPlayer? = null

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val uris = intent.getStringArrayListExtra("uris").orEmpty()
        val titles = intent.getStringArrayListExtra("titles").orEmpty()
        val p = ExoPlayer.Builder(this).build().also { player = it }
        p.setMediaItems(uris.mapIndexed { i, u ->
            MediaItem.Builder().setUri(u).setMediaId(u).setMediaMetadata(MediaMetadata.Builder().setTitle(titles.getOrNull(i)).build()).build()
        }, intent.getIntExtra("index", 0), 0)
        p.prepare(); p.play()
        setContent {
            YouzTheme {
                VideoScreen(p, onBack = { finish() }, onFullscreen = { landscape ->
                    requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }, onBars = { visible ->
                    WindowInsetsControllerCompat(window, window.decorView).run {
                        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        if (visible) show(WindowInsetsCompat.Type.systemBars()) else hide(WindowInsetsCompat.Type.systemBars())
                    }
                })
            }
        }
    }

    override fun onStop() { player?.pause(); super.onStop() }
    override fun onDestroy() { player?.release(); player = null; super.onDestroy() }
}
