package me.anasrizz.youz.ui2

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material.icons.rounded.Info
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import me.anasrizz.youz.Playlists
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

internal val cache = android.util.LruCache<String, Pair<Bitmap?, Long>>(60)

/** Preview frame and length of a file, read once in the background. */
@Composable
internal fun rememberPreview(item: Library.Item): Pair<Bitmap?, Long> {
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

internal fun sizeText(item: Library.Item): String {
    val path = item.uri.takeIf { it.scheme == "file" }?.path ?: return ""
    val bytes = java.io.File(path).length()
    return if (bytes >= 1_048_576) "%.1f MB".format(bytes / 1_048_576.0) else "%d KB".format(bytes / 1024)
}


/** Everything the Offline screen shows and what is selected; the activity fills it in. */
class OfflineModel {
    var category by androidx.compose.runtime.mutableIntStateOf(0)
    var items by mutableStateOf(listOf<Library.Item>())
    var playlists by mutableStateOf(mapOf<String, List<String>>())
    var open by mutableStateOf<String?>(null)
    var selecting by mutableStateOf(false)
    var selected by mutableStateOf(setOf<String>())
    var needAccess by mutableStateOf(false)
    var sort by androidx.compose.runtime.mutableIntStateOf(0)
    var youzBytes by androidx.compose.runtime.mutableLongStateOf(0)
    var totalBytes by androidx.compose.runtime.mutableLongStateOf(1)
    var freeBytes by androidx.compose.runtime.mutableLongStateOf(0)
    var bgIssues by androidx.compose.runtime.mutableIntStateOf(0)
}

internal fun bytes(n: Long): String = when {
    n >= 1L shl 30 -> "%.1f GB".format(n / (1L shl 30).toDouble())
    n >= 1L shl 20 -> "%.0f MB".format(n / (1L shl 20).toDouble())
    else -> "%d KB".format(n / 1024)
}

@Composable
fun StorageBar(m: OfflineModel) {
    val used = (m.totalBytes - m.freeBytes).coerceAtLeast(0)
    val other = (used - m.youzBytes).coerceAtLeast(0)
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Storage, null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
                Text("  Storage", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text("${bytes(m.freeBytes)} free", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                Box(Modifier.weight(maxOf(m.youzBytes, 1L).toFloat()).fillMaxSize().background(MaterialTheme.colorScheme.primary))
                Box(Modifier.weight(maxOf(other, 1L).toFloat()).fillMaxSize().background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .45f)))
                Box(Modifier.weight(maxOf(m.freeBytes, 1L).toFloat()).fillMaxSize())
            }
            Text("YouZ downloads ${bytes(m.youzBytes)} · Other ${bytes(other)} · Total ${bytes(m.totalBytes)}", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private sealed interface Prompt {
    data class Delete(val items: List<Library.Item>) : Prompt
    data class Rename(val item: Library.Item) : Prompt
    data class NewPlaylist(val add: List<Library.Item>) : Prompt
    data class RenamePlaylist(val name: String) : Prompt
    data class DeletePlaylist(val name: String) : Prompt
    data class PickPlaylist(val items: List<Library.Item>) : Prompt
    data class Details(val item: Library.Item) : Prompt
}

private val categories = listOf("YouZ videos", "YouZ audio", "Local videos", "Local audio", "Playlists")

@Composable
fun OfflineScreen(
    state: PlayerState, m: OfflineModel, onAllow: () -> Unit, onAdd: () -> Unit, onDownload: () -> Unit,
    onPlayVideo: (List<Library.Item>, Int) -> Unit, onDelete: (List<Library.Item>) -> Unit, onRename: (Library.Item, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    var prompt by remember { mutableStateOf<Prompt?>(null) }
    val byId = remember(m.items) { m.items.associateBy { it.id } }
    val inCategory = remember(m.items, m.category) {
        m.items.filter { when (m.category) { 0 -> it.downloaded && it.video; 1 -> it.downloaded && !it.video; 2 -> !it.downloaded && it.video; 3 -> !it.downloaded && !it.video; else -> false } }
    }
    val shown = m.open?.let { name -> (m.playlists[name] ?: emptyList()).mapNotNull { byId[it] } }
        ?: when (m.sort) {
            1 -> inCategory.sortedByDescending { fileOf(it)?.lastModified() ?: 0L }
            2 -> inCategory.sortedByDescending { fileOf(it)?.length() ?: 0L }
            3 -> inCategory.sortedByDescending { it.durationMs }
            4 -> inCategory.sortedBy { it.title.lowercase() }
            else -> inCategory
        }
    fun count(c: Int) = if (c == 4) m.playlists.size else m.items.count { when (c) { 0 -> it.downloaded && it.video; 1 -> it.downloaded && !it.video; 2 -> !it.downloaded && it.video; else -> !it.downloaded && !it.video } }
    fun play(list: List<Library.Item>, index: Int) {
        val target = list[index]
        if (target.video) { val v = list.filter { it.video }; onPlayVideo(v, v.indexOf(target)) }
        else state.controller?.run {
            val audio = list.filter { !it.video }
            setMediaItems(audio.map { MediaItem.Builder().setMediaId(it.id).setUri(it.uri)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(it.title).setArtist(it.artist.ifEmpty { null }).build()).build() }, audio.indexOf(target), 0)
            prepare(); play()
        }
    }
    fun leave() { m.selecting = false; m.selected = emptySet() }
    val chosen = shown.filter { it.id in m.selected }

    LazyColumn(modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(Modifier.padding(top = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Offline", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                    FilledTonalButton(onDownload) { Icon(Icons.Rounded.Download, null, Modifier.size(18.dp)); Text("  New download") }
                }
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.WifiOff, null, Modifier.size(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("  Everything here plays without internet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (m.bgIssues > 0) item {
            Surface(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable { ctx.startActivity(android.content.Intent(ctx, me.anasrizz.youz.BackgroundActivity::class.java)) },
                shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.errorContainer.copy(alpha = .4f)) {
                Text("${m.bgIssues} phone setting${if (m.bgIssues == 1) "" else "s"} may stop playback when the screen is off. Tap to fix.", Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        item { StorageBar(m) }
        item { DownloadCards() }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEachIndexed { i, label ->
                    FilterChip(m.category == i && m.open == null || (m.open != null && i == 4), { m.category = i; m.open = null; leave() }, { Text("$label · ${count(i)}") })
                }
            }
        }
        // Playlist header, with rename and delete.
        m.open?.let { name ->
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton({ m.open = null; leave() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to playlists") }
                    Column(Modifier.weight(1f)) { Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 1); Text("${shown.size} items", style = MaterialTheme.typography.bodySmall) }
                    IconButton({ prompt = Prompt.RenamePlaylist(name) }) { Icon(Icons.Rounded.Edit, "Rename playlist") }
                    IconButton({ prompt = Prompt.DeletePlaylist(name) }) { Icon(Icons.Rounded.Delete, "Delete playlist") }
                }
                if (shown.isNotEmpty()) Button({ play(shown, 0) }, Modifier.fillMaxWidth()) { Icon(Icons.Rounded.PlayArrow, null); Text("  Play all") }
            }
        }
        // Edit bar for the current list.
        if (m.category != 4 || m.open != null) item {
            if (m.selecting) {
                Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${chosen.size} selected", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 4.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton({ m.selected = if (chosen.size == shown.size) emptySet() else shown.map { it.id }.toSet() }) { Text(if (chosen.size == shown.size) "None" else "All") }
                            if (chosen.size == 1) FilledTonalButton({ prompt = Prompt.Details(chosen[0]) }) { Icon(Icons.Rounded.Info, null, Modifier.size(18.dp)); Text("  Details") }
                            FilledTonalButton({ prompt = Prompt.PickPlaylist(chosen) }, enabled = chosen.isNotEmpty()) { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, Modifier.size(18.dp)); Text("  Playlist") }
                            if (chosen.size == 1 && chosen[0].downloaded) FilledTonalButton({ prompt = Prompt.Rename(chosen[0]) }) { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)); Text("  Rename") }
                            if (m.open != null) FilledTonalButton({ Playlists.remove(ctx, m.open!!, chosen.map { it.id }); m.playlists = Playlists.all(ctx); leave() }, enabled = chosen.isNotEmpty()) { Text("Remove from playlist") }
                            else FilledTonalButton({ prompt = Prompt.Delete(chosen) }, enabled = chosen.isNotEmpty()) { Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp)); Text("  Delete") }
                            TextButton({ leave() }) { Text("Done") }
                        }
                    }
                }
            } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (shown.isNotEmpty()) FilterChip(false, { m.selecting = true }, { Text("Edit") }, leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)) })
                if (m.open == null && m.category >= 2) FilterChip(false, onAdd, { Text("Add files") }, leadingIcon = { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)) })
                if (m.open == null && shown.size > 1) FilterChip(m.sort != 0, { m.sort = (m.sort + 1) % SORTS.size }, { Text("Sort: ${SORTS[m.sort]}") })
            }
        }
        // Playlists overview.
        if (m.category == 4 && m.open == null) {
            item {
                FilledTonalButton({ prompt = Prompt.NewPlaylist(emptyList()) }, Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Add, null); Text("  New playlist") }
            }
            if (m.playlists.isEmpty()) item {
                Text("No playlists yet.\nCreate one, add items with Edit > Playlist, or turn on \"Download the whole playlist\" in New download.",
                    Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            m.playlists.forEach { (name, list) ->
                item(key = "pl-$name") {
                    val present = list.count { it in byId }
                    Surface(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).clickable { m.open = name }, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, null, Modifier.size(28.dp), MaterialTheme.colorScheme.primary)
                            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                                Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("$present items", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton({ prompt = Prompt.RenamePlaylist(name) }) { Icon(Icons.Rounded.Edit, "Rename $name") }
                            IconButton({ prompt = Prompt.DeletePlaylist(name) }) { Icon(Icons.Rounded.Delete, "Delete $name") }
                        }
                    }
                }
            }
        } else {
            if (shown.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        when {
                            m.open != null -> "This playlist is empty.\nSelect items in a category, tap Edit, then Playlist."
                            m.category <= 1 -> "Nothing here yet.\nTap New download, paste a link, and it will appear here."
                            m.needAccess -> "Allow access to media files to list ${if (m.category == 2) "videos" else "music"} on this phone."
                            else -> "No media found.\nUse Add files to pick some from your phone."
                        }, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (m.category >= 2 && m.needAccess && m.open == null) Button(onAllow) { Text("Allow access") }
                }
            }
            itemsIndexed(shown, key = { _, it -> "m-" + it.id }) { index, item ->
                MediaCard(item, state, item.id in m.selected, m.selecting, onInfo = { prompt = Prompt.Details(item) },
                    onClick = { if (m.selecting) m.selected = if (item.id in m.selected) m.selected - item.id else m.selected + item.id else play(shown, index) },
                    onLong = { m.selecting = true; m.selected = m.selected + item.id })
            }
        }
        item { Box(Modifier.size(8.dp)) }
    }

    fun dismiss() { prompt = null }
    when (val p = prompt) {
        is Prompt.Delete -> {
            val local = p.items.count { !it.downloaded }
            AlertDialog(::dismiss, shape = RoundedCornerShape(28.dp),
                title = { Text("Delete ${p.items.size} item${if (p.items.size == 1) "" else "s"}?") },
                text = { Text(buildString {
                    append(p.items.take(3).joinToString("\n") { "• " + it.title })
                    if (p.items.size > 3) append("\n• and ${p.items.size - 3} more")
                    append("\n\nThis removes the file from your phone and cannot be undone.")
                    if (local > 0) append(" Android will ask you to confirm for files that are not from YouZ.")
                }) },
                confirmButton = { Button({ onDelete(p.items); leave(); dismiss() }, colors = androidx.compose.material3.ButtonDefaults.buttonColors(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError)) { Text("Delete") } },
                dismissButton = { TextButton(::dismiss) { Text("Keep") } })
        }
        is Prompt.Rename -> { var text by remember { mutableStateOf(p.item.title) }
            AlertDialog(::dismiss, shape = RoundedCornerShape(28.dp), title = { Text("Rename") },
                text = { OutlinedTextField(text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
                confirmButton = { Button({ onRename(p.item, text); leave(); dismiss() }, enabled = text.isNotBlank()) { Text("Rename") } },
                dismissButton = { TextButton(::dismiss) { Text("Cancel") } }) }
        is Prompt.NewPlaylist -> { var text by remember { mutableStateOf("") }
            AlertDialog(::dismiss, shape = RoundedCornerShape(28.dp), title = { Text("New playlist") },
                text = { OutlinedTextField(text, { text = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
                confirmButton = { Button({ Playlists.create(ctx, text, p.add.map { it.id }); m.playlists = Playlists.all(ctx); leave(); dismiss() }) { Text("Create") } },
                dismissButton = { TextButton(::dismiss) { Text("Cancel") } }) }
        is Prompt.RenamePlaylist -> { var text by remember { mutableStateOf(p.name) }
            AlertDialog(::dismiss, shape = RoundedCornerShape(28.dp), title = { Text("Rename playlist") },
                text = { OutlinedTextField(text, { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
                confirmButton = { Button({ if (Playlists.rename(ctx, p.name, text)) { if (m.open == p.name) m.open = text.trim(); m.playlists = Playlists.all(ctx) }; dismiss() }, enabled = text.isNotBlank()) { Text("Rename") } },
                dismissButton = { TextButton(::dismiss) { Text("Cancel") } }) }
        is Prompt.DeletePlaylist -> AlertDialog(::dismiss, shape = RoundedCornerShape(28.dp), title = { Text("Delete playlist?") },
            text = { Text("\"${p.name}\" will be deleted. The videos and songs in it stay on your phone.") },
            confirmButton = { Button({ Playlists.delete(ctx, p.name); if (m.open == p.name) m.open = null; m.playlists = Playlists.all(ctx); dismiss() },
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError)) { Text("Delete") } },
            dismissButton = { TextButton(::dismiss) { Text("Keep") } })
        is Prompt.PickPlaylist -> AlertDialog(::dismiss, shape = RoundedCornerShape(28.dp), title = { Text("Add to playlist") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton({ prompt = Prompt.NewPlaylist(p.items) }, Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Add, null); Text("  New playlist") }
                m.playlists.keys.forEach { name -> TextButton({ Playlists.add(ctx, name, p.items.map { it.id }); m.playlists = Playlists.all(ctx); leave(); dismiss() }, Modifier.fillMaxWidth()) { Text(name) } }
            } },
            confirmButton = {}, dismissButton = { TextButton(::dismiss) { Text("Cancel") } })
        is Prompt.Details -> DetailsSheet(p.item, onPlay = { dismiss(); play(listOf(p.item), 0) },
            onRename = if (p.item.downloaded) ({ prompt = Prompt.Rename(p.item) }) else null,
            onDelete = { prompt = Prompt.Delete(listOf(p.item)) }, onClose = ::dismiss)
        null -> {}
    }
}

private val SORTS = listOf("Default", "Newest", "Size", "Longest", "Name")

internal fun fileOf(item: Library.Item): java.io.File? = item.uri.takeIf { it.scheme == "file" }?.path?.let { java.io.File(it) }

/** Big preview with everything known about a file, like the details view in Wisp's vault. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailsSheet(item: Library.Item, onPlay: () -> Unit, onRename: (() -> Unit)?, onDelete: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val (frame, length) = rememberPreview(item)
    var resolution by remember(item.uri) { mutableStateOf("") }
    LaunchedEffect(item.uri) {
        if (!item.video) return@LaunchedEffect
        resolution = withContext(Dispatchers.IO) {
            val r = MediaMetadataRetriever()
            runCatching {
                if (item.uri.scheme == "file") r.setDataSource(item.uri.path) else r.setDataSource(ctx, item.uri)
                var w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                var h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                if (rot == 90 || rot == 270) { val t = w; w = h; h = t }
                if (w > 0) "$w×$h (${minOf(w, h)}p)" else ""
            }.getOrDefault("").also { r.release() }
        }
    }
    val file = fileOf(item)
    val rows = listOf(
        "Type" to if (item.video) "Video" else "Audio",
        "Length" to if (length > 0) Library.time(length) else "",
        "Resolution" to resolution,
        "Size" to sizeText(item),
        "Added" to (file?.lastModified()?.takeIf { it > 0 }?.let { java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(it)) } ?: ""),
        "Where" to if (item.downloaded) "YouZ downloads" else "On this phone",
    ).filter { it.second.isNotEmpty() }
    ModalBottomSheet(onClose, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest).clickable(onClick = onPlay), Alignment.Center) {
                if (frame != null) Image(frame.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Icon(if (item.video) Icons.Rounded.PlayArrow else Icons.Rounded.MusicNote, null, Modifier.size(48.dp), MaterialTheme.colorScheme.primary)
                if (frame != null) Box(Modifier.size(64.dp).clip(CircleShape).background(Color.Black.copy(alpha = .55f)), Alignment.Center) { Icon(Icons.Rounded.PlayArrow, "Play", Modifier.size(38.dp), Color.White) }
            }
            Text(item.title, style = MaterialTheme.typography.titleLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (item.artist.isNotEmpty()) Text(item.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { (k, v) ->
                        Row { Text(k, Modifier.weight(.35f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(v, Modifier.weight(.65f), style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onPlay, Modifier.weight(1f)) { Icon(Icons.Rounded.PlayArrow, null); Text("  Play") }
                if (onRename != null) FilledTonalButton(onRename) { Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)); Text("  Rename") }
                FilledTonalButton(onDelete) { Icon(Icons.Rounded.Delete, null, Modifier.size(18.dp)) }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun MediaCard(item: Library.Item, state: PlayerState, picked: Boolean, selecting: Boolean, onInfo: () -> Unit, onClick: () -> Unit, onLong: () -> Unit) {
    val (frame, length) = rememberPreview(item)
    val current = state.mediaId == item.id
    val sub = listOf(item.artist, if (item.video) "Video" else "Audio", if (length > 0) Library.time(length) else "", sizeText(item)).filter { it.isNotEmpty() }.joinToString(" · ")
    val tint = if (picked) MaterialTheme.colorScheme.primaryContainer else if (current) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer
    Surface(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).combinedClickable(onClick = onClick, onLongClick = onLong), shape = RoundedCornerShape(28.dp), color = tint) {
        if (item.video) Column {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(MaterialTheme.colorScheme.surfaceContainerHighest), Alignment.Center) {
                if (frame != null) Image(frame.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                if (!selecting) Box(Modifier.size(56.dp).clip(CircleShape).background(Color.Black.copy(alpha = .55f)), Alignment.Center) { Icon(Icons.Rounded.PlayArrow, "Play video", Modifier.size(34.dp), Color.White) }
                if (length > 0) Text(Library.time(length), Modifier.align(Alignment.BottomEnd).padding(10.dp).clip(RoundedCornerShape(8.dp)).background(Color.Black.copy(alpha = .7f))
                    .padding(horizontal = 8.dp, vertical = 2.dp), color = Color.White, style = MaterialTheme.typography.labelMedium)
                if (selecting) Checkbox(picked, null, Modifier.align(Alignment.TopStart).padding(12.dp))
                else IconButton(onInfo, Modifier.align(Alignment.TopEnd).padding(4.dp)) { Icon(Icons.Rounded.Info, "Details", tint = Color.White) }
            }
            Column(Modifier.padding(16.dp, 10.dp)) {
                Text(item.title, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else Row(Modifier.padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (selecting) Checkbox(picked, null, Modifier.padding(end = 12.dp))
            Icon(if (current && state.playing) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote, null, Modifier.size(24.dp), MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f).padding(start = 16.dp)) {
                Text(item.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (!selecting) IconButton(onInfo) { Icon(Icons.Rounded.Info, "Details", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
