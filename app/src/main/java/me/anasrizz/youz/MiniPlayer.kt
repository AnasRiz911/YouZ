package me.anasrizz.youz

import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

/** Pop-up player that floats above the dock on every screen while a song is loaded. Tap it to open the full player. */
object MiniPlayer {
    fun create(activity: ComponentActivity): View {
        var controller: MediaController? = null
        var pending: ListenableFuture<MediaController>? = null
        val name = TextView(activity).apply { textSize = 15f; setTextColor(Color.WHITE); maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }
        val sub = TextView(activity).apply { textSize = 12f; setTextColor(Color.LTGRAY); maxLines = 1 }
        val bar = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000; progressTintList = android.content.res.ColorStateList.valueOf(Ui.ACCENT)
        }
        fun button(res: Int, label: String, run: () -> Unit) = ImageButton(activity).apply {
            setImageResource(res); setColorFilter(Color.WHITE); contentDescription = label
            background = null; setPadding(24, 24, 24, 24)
            layoutParams = LinearLayout.LayoutParams(120, 120)
            setOnClickListener { run() }
        }
        val play = button(R.drawable.ic_play, "Play or pause") { controller?.run { if (isPlaying) pause() else play() } }
        val next = button(R.drawable.ic_next, "Next") { controller?.seekToNext() }
        val text = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; addView(name); addView(sub) }
        val row = LinearLayout(activity).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(text, LinearLayout.LayoutParams(0, -2, 1f)); addView(play); addView(next)
        }
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = Ui.round(Ui.TONAL, 72f)
            setPadding(48, 20, 24, 8)
            visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { setMargins(24, 8, 24, 0) }
            addView(row)
            addView(bar, LinearLayout.LayoutParams(-1, 12))
            setOnClickListener { activity.startActivity(Intent(activity, OfflineActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_NO_ANIMATION)) }
        }
        val tick = object : Runnable {
            override fun run() {
                val p = controller
                val has = p != null && p.mediaItemCount > 0
                if (has && card.visibility != View.VISIBLE) {
                    card.visibility = View.VISIBLE; card.alpha = 0f; card.translationY = 60f
                    card.animate().alpha(1f).translationY(0f).setDuration(220).start()
                } else if (!has) card.visibility = View.GONE
                if (p != null && has) {
                    name.text = p.mediaMetadata.title ?: "Playing"
                    sub.text = p.mediaMetadata.artist ?: "On this phone"
                    play.setImageResource(if (p.isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
                    bar.progress = if (p.duration > 0) (p.currentPosition * 1000 / p.duration).toInt() else 0
                }
                card.postDelayed(this, 600)
            }
        }
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                val future = MediaController.Builder(activity, SessionToken(activity, ComponentName(activity, Mp3Service::class.java))).buildAsync()
                pending = future
                future.addListener({ if (pending === future) controller = runCatching { future.get() }.getOrNull() }, activity.mainExecutor)
                card.post(tick)
            }
            override fun onStop(owner: LifecycleOwner) {
                card.removeCallbacks(tick)
                pending?.let { MediaController.releaseFuture(it) }
                pending = null; controller = null
            }
        })
        return card
    }
}
