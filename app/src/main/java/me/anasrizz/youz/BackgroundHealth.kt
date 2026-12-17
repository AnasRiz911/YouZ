package me.anasrizz.youz

import android.app.Activity
import android.app.NotificationManager
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

/** Looks for phone settings that stop YouZ playing in the background, and opens the right screen to fix each one. */
object BackgroundHealth {
    data class Check(val id: String, val title: String, val ok: Boolean, val detail: String, val action: String, val fix: (Activity) -> Unit)

    private fun open(a: Activity, vararg intents: Intent) {
        for (i in intents) if (runCatching { a.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        runCatching { a.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.packageName}"))) }
    }

    private fun oem(c: Context): Intent? = when (Build.MANUFACTURER.lowercase()) {
        "xiaomi", "redmi", "poco" -> Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
        "huawei", "honor" -> Intent().setComponent(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"))
        "oppo", "realme" -> Intent().setComponent(ComponentName("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"))
        "vivo" -> Intent().setComponent(ComponentName("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"))
        "oneplus" -> Intent().setComponent(ComponentName("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"))
        "samsung" -> Intent().setComponent(ComponentName("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"))
        else -> null
    }

    private fun brand(c: Context) = Build.MANUFACTURER.replaceFirstChar { it.uppercase() }

    fun checks(c: Context): List<Check> {
        val pm = c.getSystemService(PowerManager::class.java)
        val list = mutableListOf<Check>()
        val pkg = c.packageName
        list += Check("battery", "Battery optimisation", pm.isIgnoringBatteryOptimizations(pkg),
            if (pm.isIgnoringBatteryOptimizations(pkg)) "YouZ is allowed to run in the background." else "Android may stop YouZ when the screen is off. Allow it to run without restrictions.",
            "Allow") { a -> open(a, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$pkg")), Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        val notif = c.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        list += Check("notifications", "Notifications", notif, if (notif) "Playback notification is allowed." else "Without notifications, Android can end playback. Turn them on.",
            "Open settings") { a -> open(a, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg)) }
        val saver = pm.isPowerSaveMode
        list += Check("saver", "Battery saver", !saver, if (saver) "Battery saver is on and can pause background apps. Turn it off while listening." else "Battery saver is off.",
            "Open settings") { a -> open(a, Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)) }
        if (Build.VERSION.SDK_INT >= 24) {
            val restricted = c.getSystemService(ConnectivityManager::class.java).restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
            list += Check("data", "Data Saver", !restricted, if (restricted) "Data Saver blocks background internet, which stops YouTube audio. Allow YouZ unrestricted data." else "No data restriction.",
                "Allow") { a -> open(a, Intent(Settings.ACTION_IGNORE_BACKGROUND_DATA_RESTRICTIONS_SETTINGS, Uri.parse("package:$pkg"))) }
        }
        if (Build.VERSION.SDK_INT >= 28) {
            val bucket = runCatching { c.getSystemService(UsageStatsManager::class.java).appStandbyBucket }.getOrDefault(10)
            val bad = bucket >= 45
            list += Check("bucket", "App standby", !bad, if (bad) "Android has put YouZ in a restricted group because it is rarely opened. Open YouZ more often and allow unrestricted battery." else "YouZ is in an active group.",
                "App settings") { a -> open(a, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))) }
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val safe = c.packageManager.isAutoRevokeWhitelisted
            list += Check("revoke", "Pause app activity if unused", safe, if (safe) "Turned off for YouZ." else "Android may reset YouZ's permissions and stop it when unused. Turn this switch off in app settings.",
                "Open settings") { a -> open(a, Intent(Intent.ACTION_AUTO_REVOKE_PERMISSIONS, Uri.parse("package:$pkg")), Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))) }
        }
        val finish = runCatching { Settings.Global.getInt(c.contentResolver, Settings.Global.ALWAYS_FINISH_ACTIVITIES, 0) == 1 }.getOrDefault(false)
        if (finish) list += Check("finish", "Developer option: Don't keep activities", false,
            "This developer option closes screens as soon as you leave them. Turn it off.", "Open") { a -> open(a, Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
        val vendor = oem(c)
        if (vendor != null) {
            val done = c.getSharedPreferences("youz", Context.MODE_PRIVATE).getBoolean("oem_done", false)
            list += Check("oem", "${brand(c)} autostart and background limits", done,
                if (done) "Marked as done." else "${brand(c)} phones close background apps on their own. Allow autostart, set YouZ's battery to No restrictions, and lock YouZ in the recent apps list.",
                if (done) "Open again" else "Open settings") { a ->
                c.getSharedPreferences("youz", Context.MODE_PRIVATE).edit().putBoolean("oem_done", true).apply()
                open(a, vendor, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")))
            }
        }
        return list
    }

    fun problems(c: Context) = checks(c).count { !it.ok }
}
