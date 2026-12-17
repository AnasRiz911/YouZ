package me.anasrizz.youz

import android.app.*
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.work.*
import java.net.URL
import java.util.concurrent.TimeUnit
import org.json.JSONObject

object Updates {
    private const val API = "https://api.github.com/repos/AnasRiz911/YouZ/releases/latest"
    /** Returns the download link if the latest release is newer, null if current. Throws if offline. */
    fun newer(): String? {
        val json = JSONObject(URL(API).openConnection().apply { connectTimeout = 10000; readTimeout = 10000 }
            .getInputStream().bufferedReader().readText())
        val (a, b, c) = json.getString("tag_name").removePrefix("v").split(".").map { it.toInt() }
        if (a * 10000 + b * 100 + c <= BuildConfig.VERSION_CODE) return null
        return json.getJSONArray("assets").getJSONObject(0).getString("browser_download_url")
    }

    private var sheet: Sheet? = null
    private var checked = 0L
    private var pending = false

    fun check(activity: Activity, manual: Boolean = false) {
        if (sheet?.showing == true && sheet?.owner == activity) return
        // GitHub limits anonymous requests, so automatic checks run at most every 30 minutes.
        val now = android.os.SystemClock.elapsedRealtime()
        if (!manual && !pending && checked != 0L && now - checked < 1_800_000) return
        checked = now
        val waiting = if (manual) Sheet(activity, "Checking for update").also { it.progress(); it.show() } else null
        sheet = waiting
        Thread {
            val result = runCatching { newer() }
            activity.runOnUiThread {
                waiting?.dismiss()
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                if (sheet?.showing == true && sheet?.owner == activity) return@runOnUiThread
                val url = result.getOrNull()
                pending = url != null
                if (url != null) offer(activity, url)
                else if (manual) sheet = Sheet(activity, if (result.isSuccess) "You're up to date" else "Could not check",
                    if (result.isSuccess) "YouZ ${BuildConfig.VERSION_NAME} is the latest version." else "Check your connection and try again.")
                    .button("OK").show()
            }
        }.start()
    }

    private fun offer(activity: Activity, url: String) {
        val offer = Sheet(activity, "Update required", "A new version of YouZ is ready.", false)
        var busy = false
        var bar: android.widget.ProgressBar? = null
        offer.button("Update now", false) {
            if (busy) return@button
            busy = true
            offer.message("Downloading…")
            if (bar == null) bar = offer.progress()
            Thread {
                var shown = -1
                val result = runCatching {
                    install(activity.applicationContext, url) { done, total ->
                        val percent = if (total > 0) (done * 100 / total).toInt() else -1
                        if (percent != shown) {
                            shown = percent
                            activity.runOnUiThread {
                                bar?.isIndeterminate = percent < 0
                                bar?.progress = percent.coerceAtLeast(0)
                                offer.message(if (percent < 0) "Downloading…"
                                    else "Downloading… $percent% (${done / 1_048_576} of ${total / 1_048_576} MB)")
                            }
                        }
                    }
                }
                activity.runOnUiThread {
                    busy = false
                    offer.message(if (result.isSuccess) "Confirm the installation when Android asks. Tap Update now to retry."
                        else "Download failed. Tap Update now to retry.")
                }
            }.start()
        }
        sheet = offer.show()
    }

    /** Downloads the APK inside the app and hands it to Android's installer. */
    private fun install(context: Context, url: String, progress: (Long, Long) -> Unit) {
        val installer = context.packageManager.packageInstaller
        val id = installer.createSession(PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL))
        installer.openSession(id).use { session ->
            session.openWrite("youz", 0, -1).use { out ->
                val connection = URL(url).openConnection().apply { connectTimeout = 15000; readTimeout = 30000 }
                val total = connection.contentLengthLong
                var done = 0L
                connection.getInputStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        out.write(buffer, 0, count)
                        done += count
                        progress(done, total)
                    }
                }
                require(total < 0 || done == total) { "Download was cut off" }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            session.commit(PendingIntent.getBroadcast(context, id, Intent(context, InstallReceiver::class.java), flags).intentSender)
        }
    }

    fun schedule(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("update", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<UpdateWorker>(12, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
    }
}

class UpdateWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        runCatching { Updates.newer() }.getOrNull() ?: return Result.success()
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("update", "Updates", NotificationManager.IMPORTANCE_HIGH))
        manager.notify(2, Notification.Builder(applicationContext, "update").setSmallIcon(R.drawable.ic_note)
            .setContentTitle("YouZ update available").setContentText("Tap to update").setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(applicationContext, 0, Intent(applicationContext, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE)).build())
        return Result.success()
    }
}

class InstallReceiver : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
        if (status != PackageInstaller.STATUS_PENDING_USER_ACTION) {
            if (status != PackageInstaller.STATUS_SUCCESS) android.widget.Toast.makeText(context,
                "Update not installed: " + intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE),
                android.widget.Toast.LENGTH_LONG).show()
            return
        }
        intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)?.let { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
