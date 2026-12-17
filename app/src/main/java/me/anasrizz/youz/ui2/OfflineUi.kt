package me.anasrizz.youz.ui2

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import me.anasrizz.youz.Library

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OfflineLibrary(
    state: PlayerState, tab: Int, onTab: (Int) -> Unit, items: List<Library.Item>, needAccess: Boolean,
    onAllow: () -> Unit, onAdd: () -> Unit, onDownload: () -> Unit, onLongPress: (Library.Item) -> Unit, modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text("Offline", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 12.dp))
        Row(Modifier.padding(top = 4.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.WifiOff, null, Modifier.size(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
            Text("  Everything here plays without internet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(tab == 0, { onTab(0) }, { Text("Downloaded") })
            FilterChip(tab == 1, { onTab(1) }, { Text("On this phone") })
            FilterChip(false, onDownload, { Text("Download") }, leadingIcon = { Icon(Icons.Rounded.Download, null, Modifier.size(18.dp)) })
            FilterChip(false, onAdd, { Text("Add files") }, leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)) })
        }
        DownloadList()
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        when {
                            needAccess && tab == 0 -> "Allow access to media files to list what you downloaded."
                            tab == 0 -> "Nothing downloaded yet.\nVideos and audio saved to your Downloads folder appear here."
                            else -> "No media found.\nUse Add files to pick songs from your phone."
                        }, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (needAccess) Button(onAllow) { Text("Allow access") }
                }
            }
        } else LazyColumn(Modifier.fillMaxSize().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(items, key = { _, it -> it.uri.toString() }) { index, item ->
                val current = state.mediaId == item.uri.toString()
                val first = index == 0; val last = index == items.lastIndex
                Surface(
                    color = if (current) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(if (first) 28.dp else 6.dp, if (first) 28.dp else 6.dp, if (last) 28.dp else 6.dp, if (last) 28.dp else 6.dp),
                    modifier = Modifier.fillMaxWidth().combinedClickable(
                        onClick = {
                            state.controller?.run {
                                setMediaItems(items.map {
                                    MediaItem.Builder().setMediaId(it.uri.toString()).setUri(it.uri)
                                        .setMediaMetadata(MediaMetadata.Builder().setTitle(it.title).setArtist(it.artist.ifEmpty { null }).build()).build()
                                }, index, 0)
                                prepare(); play()
                            }
                        }, onLongClick = { onLongPress(item) }),
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (current && state.playing) Icons.Rounded.GraphicEq else if (item.video) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
                            null, Modifier.size(24.dp), MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(start = 16.dp)) {
                            Text(item.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val sub = listOf(item.artist, if (item.video) "Video" else "", if (item.durationMs > 0) Library.time(item.durationMs) else "").filter { it.isNotEmpty() }.joinToString(" · ")
                            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
