package me.anasrizz.youz.ui2

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import me.anasrizz.youz.BackgroundHealth

/** Settings that can stop YouZ in the background, rechecked every time you come back from fixing one. */
@Composable
fun BackgroundScreen(activity: androidx.activity.ComponentActivity) {
    var checks by remember { mutableStateOf(BackgroundHealth.checks(activity)) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) checks = BackgroundHealth.checks(activity) }
        owner.lifecycle.addObserver(o); onDispose { owner.lifecycle.removeObserver(o) }
    }
    val bad = checks.count { !it.ok }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(Modifier.padding(top = 16.dp, bottom = 4.dp)) {
                Text("Keep playing in the background", style = MaterialTheme.typography.headlineSmall)
                Text(if (bad == 0) "Everything is set. YouZ should keep playing with the screen off." else "$bad setting${if (bad == 1) "" else "s"} may close YouZ while you listen. Fix each one below.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(checks, key = { it.id }) { c ->
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = if (c.ok) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.errorContainer.copy(alpha = .35f)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (c.ok) Icons.Rounded.CheckCircle else Icons.Rounded.Warning, null, Modifier.size(28.dp), if (c.ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(c.title, style = MaterialTheme.typography.titleSmall)
                        Text(c.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (!c.ok || c.id == "oem") FilledTonalButton({ c.fix(activity) }) { Text(c.action) }
                }
            }
        }
        item { Text("Some phones also need YouZ locked in the recent apps list (long-press its card, then Lock).", Modifier.padding(8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
