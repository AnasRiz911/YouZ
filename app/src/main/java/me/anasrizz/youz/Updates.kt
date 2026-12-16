package me.anasrizz.youz

import android.app.*
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.work.*
import java.net.URL
import java.util.concurrent.TimeUnit
import org.json.JSONObject

object Updates {
    private const val API = "https://api.github.com/repos/AnasRiz911/YouZ/releases/latest"
    private var dialog: AlertDialog? = null

    /** Returns the download link if the latest release is newer, null if current. Throws if offline. */
    fun newer(): String? {
        val json = JSONObject(URL(API).openConnection().apply { connectTimeout = 10000; readTimeout = 10000 }
            .getInputStream().bufferedReader().readText())
        val (a, b, c) = json.getString("tag_name").removePrefix("v").split(".").map { it.toInt() }
        if (a * 10000 + b * 100 + c <= BuildConfig.VERSION_CODE) return null
        return json.getJSONArray("assets").getJSONObject(0).getString("browser_download_url")
    }

    fun check(activity: Activity, manual: Boolean = false) {
        Thread {
            val result = runCatching { newer() }
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                val url = result.getOrNull()
                if (url != null) {
                    if (dialog?.isShowing == true && dialog?.ownerActivity == activity) return@runOnUiThread
                    dialog = AlertDialog.Builder(activity).setTitle("Update required")
                        .setMessage("A new version of YouZ is available.").setCancelable(false)
                        .setPositiveButton("Download") { _, _ -> activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        .create().apply { setOwnerActivity(activity); show() }
                } else if (manual) Toast.makeText(activity,
                    if (result.isSuccess) "You are up to date" else "Could not check for updates", Toast.LENGTH_SHORT).show()
            }
        }.start()
    }

    fun schedule(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("update", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<UpdateWorker>(12, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
    }
}

class UpdateWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
    override fun doWork(): Result {
        val url = runCatching { Updates.newer() }.getOrNull() ?: return Result.success()
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("update", "Updates", NotificationManager.IMPORTANCE_HIGH))
        manager.notify(2, Notification.Builder(applicationContext, "update").setSmallIcon(R.drawable.ic_note)
            .setContentTitle("YouZ update available").setContentText("Tap to download").setAutoCancel(true)
            .setContentIntent(PendingIntent.getActivity(applicationContext, 0, Intent(Intent.ACTION_VIEW, Uri.parse(url)),
                PendingIntent.FLAG_IMMUTABLE)).build())
        return Result.success()
    }
}
