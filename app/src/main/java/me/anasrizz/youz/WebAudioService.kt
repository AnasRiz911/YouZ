package me.anasrizz.youz

import android.app.*
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.IBinder
import android.os.PowerManager

class WebAudioService : Service() {
    private var lock: PowerManager.WakeLock? = null
    private var wifi: android.net.wifi.WifiManager.WifiLock? = null
    private lateinit var session: MediaSession
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        session = MediaSession(this, "youz").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { MainActivity.media?.play() }
                override fun onPause() { MainActivity.media?.pause() }
            })
            isActive = true
        }
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("play", "Playback", NotificationManager.IMPORTANCE_LOW))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, id: Int): Int {
        when (intent?.action) {
            "play" -> MainActivity.media?.play()
            "pause" -> MainActivity.media?.pause()
        }
        val playing = MainActivity.playing
        session.setMetadata(MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE, MainActivity.title).build())
        session.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE)
            .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f).build())
        val name = if (playing) "pause" else "play"
        val toggle = Notification.Action.Builder(
            if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            name.replaceFirstChar { it.uppercase() },
            PendingIntent.getService(this, name.hashCode(), Intent(this, javaClass).setAction(name), PendingIntent.FLAG_IMMUTABLE)).build()
        startForeground(1, Notification.Builder(this, "play")
            .setSmallIcon(R.drawable.ic_note).setContentTitle(MainActivity.title)
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .addAction(toggle)
            .setStyle(Notification.MediaStyle().setMediaSession(session.sessionToken).setShowActionsInCompactView(0))
            .build())
        // Keep the CPU awake only while audio is playing.
        if (playing && lock?.isHeld != true) lock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "youz:audio").apply { acquire(6 * 3600_000L) }
        else if (!playing) release()
        // Wi-Fi would otherwise sleep with the screen off and stop the stream.
        if (playing && wifi?.isHeld != true) wifi = (applicationContext.getSystemService(android.content.Context.WIFI_SERVICE) as android.net.wifi.WifiManager)
            .createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF, "youz:wifi").apply { setReferenceCounted(false); acquire() }
        return START_STICKY
    }

    private fun release() { lock?.takeIf { it.isHeld }?.release(); wifi?.takeIf { it.isHeld }?.release() }
    // Swiping YouZ out of recents must not end playback that is still going.
    override fun onTaskRemoved(root: Intent?) { if (!MainActivity.playing) stopSelf() }
    override fun onDestroy() { release(); session.release() }
}
