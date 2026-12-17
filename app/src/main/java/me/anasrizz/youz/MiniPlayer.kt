package me.anasrizz.youz

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import me.anasrizz.youz.ui2.MiniPlayerBar
import me.anasrizz.youz.ui2.YouzTheme
import me.anasrizz.youz.ui2.rememberPlayerState

/** Pop-up player shown above the dock on every screen while a song is loaded. Tap it to open the full player. */
object MiniPlayer {
    fun create(activity: ComponentActivity) = ComposeView(activity).apply {
        setContent {
            YouzTheme {
                val player = rememberPlayerState(activity)
                if (player.loaded) MiniPlayerBar(player, {
                    activity.startActivity(Intent(activity, OfflineActivity::class.java).putExtra("expand", true)
                        .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_NO_ANIMATION))
                })
            }
        }
    }
}
