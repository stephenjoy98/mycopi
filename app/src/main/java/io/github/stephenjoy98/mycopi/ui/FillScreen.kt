package io.github.stephenjoy98.mycopi.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stephenjoy98.mycopi.R
import io.github.stephenjoy98.mycopi.contacts.ContactsStore
import io.github.stephenjoy98.mycopi.data.Prefs
import io.github.stephenjoy98.mycopi.fill.FillState
import io.github.stephenjoy98.mycopi.storage.Pictures

/** "Fill in pictures": choose who, then watch the pictures appear. Runs on in the background. */
@Composable
fun FillScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val progress by FillState.progress.collectAsStateWithLifecycle()
    val contacts by ContactsStore.contacts.collectAsStateWithLifecycle()
    val backups by Prefs.backups.collectAsStateWithLifecycle()
    var everyone by rememberSaveable { mutableStateOf(false) }
    val all = contacts.orEmpty()
    val missing = all.count { !it.hasPhoto }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        FillState.start(context, everyone)
    }
    val storage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        FillState.start(context, everyone)
    }
    LaunchedEffect(Unit) { if (contacts == null) ContactsStore.refresh(context) }

    fun start() {
        when {
            everyone && backups && Pictures.needsPermission(context) -> storage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED ->
                notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> FillState.start(context, everyone)
        }
    }

    val idle = !progress.running && !progress.finished
    PageScaffold(
        title = "Fill in pictures",
        onBack = onClose,
        navIcon = { TipIconButton(R.drawable.ic_close, "Close", onClose) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).navigationBarsPadding()) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(72.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        if (missing == 1) "1 contact has no picture" else "$missing contacts have no picture",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (idle) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.padding(vertical = 8.dp)) {
                                Choice(!everyone, "Only contacts without a picture", "$missing contacts") { everyone = false }
                                Choice(
                                    everyone, "Every contact",
                                    "${all.size} contacts · " + if (backups) "current photos are backed up" else "backups are off, current photos are lost",
                                ) { everyone = true }
                            }
                        }
                    }
                } else {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(Modifier.padding(top = 8.dp)) {
                            Text(
                                when {
                                    progress.running -> "Working… ${progress.done + progress.failed} of ${progress.total}"
                                    progress.stopped -> "Stopped after ${progress.done} of ${progress.total}"
                                    else -> if (progress.done == 1) "Done: 1 picture set" else "Done: ${progress.done} pictures set"
                                },
                                style = MaterialTheme.typography.titleMedium,
                            )
                            if (progress.failed > 0) {
                                Text(
                                    "${progress.failed} couldn't be set (read-only accounts or contacts without a name)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { if (progress.total == 0) 0f else (progress.done + progress.failed) / progress.total.toFloat() },
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
                            )
                        }
                    }
                    itemsIndexed(progress.recent) { _, bmp ->
                        Image(bmp.asImageBitmap(), null, Modifier.aspectRatio(1f).clip(CircleShape))
                    }
                    if (progress.running) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                "You can leave Mycopi; a notification shows progress.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(16.dp)) {
                when {
                    idle -> Button(
                        onClick = ::start,
                        enabled = if (everyone) all.isNotEmpty() else missing > 0,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) {
                        MaterialIcon(R.drawable.ic_auto_awesome, null)
                        Text("Start", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
                    }
                    progress.running -> FilledTonalButton(
                        onClick = { FillState.stop(context) },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) { Text("Stop") }
                    else -> Button(
                        onClick = { FillState.reset(); onClose() },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) { Text("Done") }
                }
            }
        }
    }
}

@Composable
private fun Choice(selected: Boolean, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, onClick = onClick, role = Role.RadioButton).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(horizontal = 12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
