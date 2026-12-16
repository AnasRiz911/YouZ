package me.anasrizz.youz

import android.app.*
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager

class WebAudioService : Service() {
    private var lock: PowerManager.WakeLock? = null
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, id: Int): Int {
        when (intent?.action) {
            "play" -> MainActivity.media?.play()
            "pause" -> MainActivity.media?.pause()
        }
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("play", "Playback", NotificationManager.IMPORTANCE_LOW))
        fun action(name: String) = Notification.Action.Builder(null, name.replaceFirstChar { it.uppercase() },
            PendingIntent.getService(this, name.hashCode(), Intent(this, javaClass).setAction(name), PendingIntent.FLAG_IMMUTABLE)).build()
        startForeground(1, Notification.Builder(this, "play")
            .setSmallIcon(R.drawable.ic_note).setContentTitle("YouZ is playing")
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .addAction(action("play")).addAction(action("pause")).build())
        if (lock == null) lock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "youz:audio").apply { acquire(6 * 3600_000L) }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(root: Intent?) = stopSelf()
    override fun onDestroy() { lock?.takeIf { it.isHeld }?.release() }
}
