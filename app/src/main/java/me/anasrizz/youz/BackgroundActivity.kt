package me.anasrizz.youz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.ui.platform.ComposeView
import me.anasrizz.youz.ui2.BackgroundScreen
import me.anasrizz.youz.ui2.YouzTheme

class BackgroundActivity : ComponentActivity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val host = ComposeView(this).apply { setContent { YouzTheme { BackgroundScreen(this@BackgroundActivity) } } }
        setContentView(Ui.withDock(this, "YouZ", host))
    }
}
