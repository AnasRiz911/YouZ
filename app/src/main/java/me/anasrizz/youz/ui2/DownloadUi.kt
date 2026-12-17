package me.anasrizz.youz.ui2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.anasrizz.youz.Downloader
import me.anasrizz.youz.Library

@Composable
fun DownloadDialog(initialUrl: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(initialUrl) }
    var info by remember { mutableStateOf<Downloader.Info?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var height by remember { mutableIntStateOf(720) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Download for offline") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(url, { url = it.trim(); info = null }, label = { Text("Video or audio link") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                info?.let {
                    Text(it.title, style = MaterialTheme.typography.titleSmall)
                    Text(listOf(it.uploader, if (it.seconds > 0) Library.time(it.seconds * 1000L) else "").filter { s -> s.isNotEmpty() }.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1080 to "1080p", 720 to "720p", 480 to "480p", 0 to "Audio").forEach { (h, label) ->
                            FilterChip(height == h, { height = h }, { Text(label) })
                        }
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                Text("Only download what you have the right to keep. This may break the site's terms.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            if (info == null) Button(enabled = url.isNotEmpty() && !busy, onClick = {
                busy = true; error = null
                scope.launch {
                    runCatching { Downloader.info(ctx, url) }.onSuccess { info = it }
                        .onFailure { error = (it.message ?: "Could not read that link").lines().last { s -> s.isNotBlank() }.take(160) }
                    busy = false
                }
            }) { Text(if (busy) "Checking…" else "Check link") }
            else Button(onClick = { Downloader.start(ctx, url, info!!.title, height); onDismiss() }) { Text("Download") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

/** Running and finished downloads, shown above the library. */
@Composable
fun DownloadList() {
    val tasks by Downloader.tasks.collectAsState()
    if (tasks.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tasks.forEach { t ->
            val live = t.state == "Starting" || t.state == "Downloading"
            Column {
                Row(Modifier.fillMaxWidth()) {
                    Text(t.title, Modifier.weight(1f), maxLines = 1, style = MaterialTheme.typography.bodyMedium)
                    TextButton({ Downloader.cancel(t.id) }) { Text(if (live) "Cancel" else "Hide") }
                }
                if (live) LinearProgressIndicator(progress = { t.progress }, modifier = Modifier.fillMaxWidth())
                Text(if (live) "${(t.progress * 100).toInt()}%" + (if (t.eta > 0) " · ${t.eta}s left" else "") else t.state,
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
