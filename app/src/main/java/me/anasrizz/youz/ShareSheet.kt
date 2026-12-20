package me.anasrizz.youz

import android.app.Activity
import android.content.Intent

/** What happens when Share is tapped: send the link, or save the video or audio to this phone. */
object ShareSheet {
    fun show(activity: Activity, url: String, title: String? = null) {
        Downloader.warmUp(activity)
        val link = url.ifBlank { "https://m.youtube.com" }
        val canSave = link.contains("youtu") || link.startsWith("http")
        Sheet(activity, "Share", title?.takeIf { it.isNotBlank() } ?: link).apply {
            button("Share link") {
                activity.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, title).putExtra(Intent.EXTRA_TEXT, link), "Share"))
            }
            if (canSave) button("Download to YouZ") {
                activity.startActivity(Intent(activity, OfflineActivity::class.java).putExtra("downloadUrl", link)
                    .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
            }
            button("Cancel")
        }.show()
    }
}
