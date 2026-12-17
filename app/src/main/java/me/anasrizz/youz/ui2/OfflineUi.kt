package me.anasrizz.youz.ui2

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.anasrizz.youz.Library

private val cache = android.util.LruCache<String, Pair<Bitmap?, Long>>(60)

/** Preview frame and length of a file, read once in the background. */
@Composable
private fun rememberPreview(item: Library.Item): Pair<Bitmap?, Long> {
    val ctx = LocalContext.current
    var value by remember(item.uri) { mutableStateOf(cache.get(item.uri.toString()) ?: (null to item.durationMs)) }
    LaunchedEffect(item.uri) {
        if (cache.get(item.uri.toString()) != null) return@LaunchedEffect
        value = withContext(Dispatchers.IO) {
            val r = MediaMetadataRetriever()
            runCatching {
                if (item.uri.scheme == "file") r.setDataSource(item.uri.path) else r.setDataSource(ctx, item.uri)
                val ms = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: item.durationMs
                val frame = if (item.video) r.getFrameAtTime(Math.min(ms * 1000 / 5, 5_000_000L)) else null
                frame to ms
            }.getOrDefault(null to item.durationMs).also { r.release(); cache.put(item.uri.toString(), it) }
        }
    }
    return value
}

private fun sizeText(item: Library.Item): String {
    val path = item.uri.takeIf { it.scheme == "file" }?.path ?: return ""
    val bytes = java.io.File(path).length()
    return if (bytes >= 1_048_576) "%.1f MB".format(bytes / 1_048_576.0) else "%d KB".format(bytes / 1024)
}

@Composable
fun OfflineLibrary(
    state: PlayerState, tab: Int, onTab: (Int) -> Unit, items: List<Library.Item>, needAccess: Boolean,
    onAllow: () -> Unit, onAdd: () -> Unit, onDownload: () -> Unit, onPlayVideo: (List<Library.Item>, Int) -> Unit,
    onDelete: (Library.Item) -> Unit, modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    LazyColumn(modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(Modifier.padding(top = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Offline", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                    FilledTonalButton(onDownload) {
                        Icon(Icons.Rounded.Download, null, Modifier.size(18.dp)); Text("  New download")
                    }
                }
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.WifiOff, null, Modifier.size(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("  Everything below plays without internet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { DownloadCards() }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(tab == 0, { onTab(0) }, { Text("Downloaded") })
                FilterChip(tab == 1, { onTab(1) }, { Text("On this phone") })
                FilterChip(false, onAdd, { Text("Add files") }, leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)) })
            }
        }
        if (items.isEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    when {
                        tab == 0 -> "Nothing downloaded yet.\nTap New download, paste a link, and your video or audio will appear here."
                        needAccess -> "Allow access to media files to list music and videos on this phone."
                        else -> "No media found.\nUse Add files to pick songs from your phone."
                    }, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (tab == 1 && needAccess) Button(onAllow) { Text("Allow access") }
            }
        }
        itemsIndexed(items, key = { _, it -> it.uri.toString() }) { index, item ->
            val current = state.mediaId == item.uri.toString()
            val (frame, length) = rememberPreview(item)
            val sub = listOf(item.artist, if (item.video) "Video" else "Audio", if (length > 0) Library.time(length) else "", sizeText(item))
                .filter { it.isNotEmpty() }.joinToString(" · ")
            if (item.video) {
                Surface(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).clickable { onPlayVideo(items.filter { it.video }, items.filter { it.video }.indexOf(item)) },
                    shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column {
                        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(MaterialTheme.colorScheme.surfaceContainerHighest), Alignment.Center) {
                            if (frame != null) Image(frame.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            Box(Modifier.size(56.dp).clip(CircleShape).background(Color.Black.copy(alpha = .55f)), Alignment.Center) {
                                Icon(Icons.Rounded.PlayArrow, "Play video", Modifier.size(34.dp), Color.White)
                            }
                            if (length > 0) Text(Library.time(length), Modifier.align(Alignment.BottomEnd).padding(10.dp).clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = .7f)).padding(horizontal = 8.dp, vertical = 2.dp), color = Color.White, style = MaterialTheme.typography.labelMedium)
                        }
                        Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton({ onDelete(item) }) { Icon(Icons.Rounded.Delete, "Delete ${item.title}") }
                        }
                    }
                }
            } else {
                Surface(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable {
                        state.controller?.run {
                            val audio = items.filter { !it.video }
                            setMediaItems(audio.map {
                                MediaItem.Builder().setMediaId(it.uri.toString()).setUri(it.uri)
                                    .setMediaMetadata(MediaMetadata.Builder().setTitle(it.title).setArtist(it.artist.ifEmpty { null }).build()).build()
                            }, audio.indexOf(item), 0)
                            prepare(); play()
                        }
                    },
                    shape = RoundedCornerShape(24.dp),
                    color = if (current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (current && state.playing) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote, null, Modifier.size(24.dp), MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(start = 16.dp)) {
                            Text(item.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton({ onDelete(item) }) { Icon(Icons.Rounded.Delete, "Delete ${item.title}") }
                    }
                }
            }
        }
        item { Box(Modifier.size(8.dp)) }
    }
}
