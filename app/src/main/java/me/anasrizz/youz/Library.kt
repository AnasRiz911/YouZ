package me.anasrizz.youz

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore

/** Audio and video files stored on this phone. Everything here plays without internet. */
object Library {
    data class Item(val uri: Uri, val title: String, val artist: String, val durationMs: Long, val video: Boolean, val downloaded: Boolean)

    fun permissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO)
        else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

    fun allowed(ctx: Context) = permissions().all { ctx.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }

    @Suppress("DEPRECATION")
    fun scan(ctx: Context): List<Item> {
        if (!allowed(ctx)) return emptyList()
        val out = mutableListOf<Item>()
        fun read(base: Uri, video: Boolean) = runCatching {
            val cols = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.TITLE, MediaStore.MediaColumns.DISPLAY_NAME,
                MediaStore.MediaColumns.DATA, MediaStore.MediaColumns.DURATION, "artist")
            ctx.contentResolver.query(base, cols.filter { it != "artist" || !video }.toTypedArray(), null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val path = c.getString(3).orEmpty()
                    val ms = c.getLong(4)
                    if (ms in 1..2000) continue // sounds and clips too short to be music
                    val title = c.getString(1)?.takeIf { it.isNotBlank() } ?: c.getString(2).orEmpty()
                    val artist = if (video) "" else c.getString(5).orEmpty().takeIf { it != "<unknown>" }.orEmpty()
                    out += Item(android.content.ContentUris.withAppendedId(base, id), title, artist, ms, video,
                        path.contains("/Download", ignoreCase = true))
                }
            }
        }
        read(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, false)
        read(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true)
        return out.sortedBy { it.title.lowercase() }
    }

    fun time(ms: Long): String {
        if (ms <= 0) return "0:00"
        val s = ms / 1000
        return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
    }
}
