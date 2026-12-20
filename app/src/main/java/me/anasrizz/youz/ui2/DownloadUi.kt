package me.anasrizz.youz.ui2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.anasrizz.youz.Downloader
import me.anasrizz.youz.Library

private val choices = listOf(
    Triple(1080, "Video · Full HD", "Best picture, biggest file"),
    Triple(720, "Video · HD", "Good picture, recommended"),
    Triple(480, "Video · Standard", "Smaller file, saves space"),
    Triple(-1, "Audio only · MP3", "Plays on any device or player"),
    Triple(0, "Audio only · M4A", "Best sound for its size"),
)

/** Two steps: paste a link and check it, then pick exactly what to save. */
@Composable
fun DownloadDialog(initialUrl: String, autoCheck: Boolean = false, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(initialUrl) }
    var info by remember { mutableStateOf<Downloader.Info?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var height by remember { mutableIntStateOf(720) }
    val playlistOnly = url.contains("/playlist")
    var wholePlaylist by remember { mutableStateOf(url.contains("list=")) }
    // Opened from Share: read the link straight away so the quality choices are already showing.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (autoCheck && url.isNotEmpty() && info == null) {
            // The choices show at once; the title fills in a moment later.
            info = Downloader.Info("Reading title…", "", 0)
            if (!playlistOnly) runCatching { Downloader.info(ctx, url) }.onSuccess { info = it }
                .onFailure { error = (it.message ?: "Could not read that link").lines().last { s -> s.isNotBlank() }.take(160) }
            else info = Downloader.Info("Playlist", "", 0)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(32.dp),
        title = { Text(if (info == null) "New download" else "Choose what to save") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (info == null) {
                    Text("Paste a video or audio link. YouZ reads its details first, then you choose the quality.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(url, { url = it.trim(); error = null; wholePlaylist = it.contains("list=") }, label = { Text("Link") }, singleLine = true, modifier = Modifier.fillMaxWidth(), enabled = !busy)
                    if (busy) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Reading the link. The first time can take a minute while the downloader starts.", style = MaterialTheme.typography.bodySmall) }
                } else {
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text(info!!.title, style = MaterialTheme.typography.titleMedium, maxLines = 3)
                            Text(listOf(info!!.uploader, if (info!!.seconds > 0) Library.time(info!!.seconds * 1000L) else "").filter { it.isNotEmpty() }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (url.contains("list=") || playlistOnly) Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                                Text("Download the whole playlist", style = MaterialTheme.typography.bodyLarge)
                                Text("Saved together and added to Playlists", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            androidx.compose.material3.Switch(wholePlaylist || playlistOnly, { wholePlaylist = it }, enabled = !playlistOnly)
                        }
                    }
                    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        choices.forEach { (h, label, hint) ->
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (height == h) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth().selectable(height == h, onClick = { height = h }, role = Role.RadioButton),
                            ) {
                                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(height == h, null)
                                    Column(Modifier.padding(start = 12.dp)) {
                                        Text(label, style = MaterialTheme.typography.bodyLarge)
                                        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Text("Only save what you have the right to keep. This may break the site's terms.", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            if (info == null) Button(enabled = url.isNotEmpty() && !busy, onClick = {
                busy = true; error = null
                scope.launch {
                    runCatching { if (playlistOnly) Downloader.Info("Playlist", "", 0) else Downloader.info(ctx, url) }.onSuccess { info = it }
                        .onFailure { error = (it.message ?: "Could not read that link").lines().last { s -> s.isNotBlank() }.take(160) }
                    busy = false
                }
            }) { Text(if (busy) "Checking…" else "Check link") }
            else Button(onClick = { Downloader.start(ctx, url, info!!.title.takeIf { it != "Reading title…" } ?: "", height, wholePlaylist || playlistOnly); onDismiss() }) { Text("Start download") }
        },
        dismissButton = { TextButton(onDismiss) { Text(if (info == null) "Cancel" else "Back") } },
    )
}

/** One card per running, finished or failed download with a progress bar and its details. */
@Composable
fun DownloadCards() {
    val tasks by Downloader.tasks.collectAsState()
    if (tasks.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Downloading", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        tasks.forEach { t ->
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(when { t.state == "Failed" -> Icons.Rounded.Error; t.state == "Done" -> Icons.Rounded.CheckCircle
                            t.kind.startsWith("Audio") -> Icons.Rounded.GraphicEq; else -> Icons.Rounded.Movie }, null,
                            tint = if (t.state == "Failed") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(t.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2)
                            Text(t.kind, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton({ Downloader.cancel(t.id) }) { Icon(Icons.Rounded.Close, if (t.live) "Cancel download" else "Dismiss") }
                    }
                    if (t.live) {
                        if (t.state == "Downloading") LinearProgressIndicator(progress = { t.progress }, modifier = Modifier.fillMaxWidth().height(8.dp))
                        else LinearProgressIndicator(Modifier.fillMaxWidth().height(8.dp))
                    }
                    val detail = when (t.state) {
                        "Starting" -> "Getting ready…"
                        "Downloading" -> listOf(if (t.total > 0) "Item ${t.item} of ${t.total}" else null, "${(t.progress * 100).toInt()}%", t.size.takeIf { it.isNotEmpty() }?.let { "of $it" }, t.speed.takeIf { it.isNotEmpty() },
                            t.eta.takeIf { it > 0 }?.let { "${it}s left" }).filterNotNull().joinToString(" · ")
                        "Merging" -> "Joining video and audio…"
                        "Converting" -> "Converting…"
                        "Done" -> "Saved. It is now in Downloaded."
                        else -> "Failed: ${t.error}"
                    }
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = if (t.state == "Failed") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
