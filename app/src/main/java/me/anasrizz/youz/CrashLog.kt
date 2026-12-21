package me.anasrizz.youz

import android.app.Activity
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import java.io.File

/** Keeps the last crash on the phone so it can be shown, copied and shared the next time YouZ opens. */
object CrashLog {
    private fun file(ctx: Context) = File(ctx.filesDir, "last-crash.txt")

    fun install(app: Context) {
        val old = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                file(app).writeText("YouZ ${BuildConfig.VERSION_NAME} on Android ${Build.VERSION.RELEASE} (${Build.MODEL})\n" +
                    "Thread: ${t.name}\n${android.util.Log.getStackTraceString(e)}")
            }
            old?.uncaughtException(t, e)
        }
    }

    /** Text about the last crash or abnormal exit, or null if there was none. */
    fun pending(ctx: Context): String? {
        val parts = ArrayList<String>()
        file(ctx).takeIf { it.exists() }?.let { parts += it.readText().take(2500); it.delete() }
        if (Build.VERSION.SDK_INT >= 30) runCatching {
            val am = ctx.getSystemService(ActivityManager::class.java)
            val last = am.getHistoricalProcessExitReasons(ctx.packageName, 0, 1).firstOrNull()
            val seen = ctx.getSharedPreferences("crash", Context.MODE_PRIVATE)
            if (last != null && last.timestamp > seen.getLong("seen", 0L)) {
                seen.edit().putLong("seen", last.timestamp).apply()
                val bad = last.reason in setOf(ApplicationExitInfoReasons.CRASH, ApplicationExitInfoReasons.NATIVE, ApplicationExitInfoReasons.ANR,
                    ApplicationExitInfoReasons.LOW_MEMORY, ApplicationExitInfoReasons.SIGNALED, ApplicationExitInfoReasons.INIT_FAILURE)
                if (bad) parts += "Last exit: reason ${last.reason}, status ${last.status}, ${last.description.orEmpty()}"
            }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString("\n\n")
    }

    private object ApplicationExitInfoReasons {
        const val CRASH = android.app.ApplicationExitInfo.REASON_CRASH
        const val NATIVE = android.app.ApplicationExitInfo.REASON_CRASH_NATIVE
        const val ANR = android.app.ApplicationExitInfo.REASON_ANR
        const val LOW_MEMORY = android.app.ApplicationExitInfo.REASON_LOW_MEMORY
        const val SIGNALED = android.app.ApplicationExitInfo.REASON_SIGNALED
        const val INIT_FAILURE = android.app.ApplicationExitInfo.REASON_INITIALIZATION_FAILURE
    }

    fun show(activity: Activity, text: String) {
        Sheet(activity, "YouZ closed unexpectedly", text.take(1400))
            .button("Copy") {
                activity.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("YouZ crash", text))
                Toast.makeText(activity, "Copied", Toast.LENGTH_SHORT).show()
            }
            .button("Share") { activity.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share crash details")) }
            .button("Close").show()
    }
}
