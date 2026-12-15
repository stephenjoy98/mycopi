package io.github.stephenjoy98.mycopi.ui

import io.github.stephenjoy98.common.haptics.*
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import io.github.stephenjoy98.mycopi.fill.FillMode
import io.github.stephenjoy98.mycopi.fill.FillState
import io.github.stephenjoy98.mycopi.contacts.ContactSummary
import io.github.stephenjoy98.mycopi.storage.Pictures

/** "Fill in pictures": choose who, then watch the pictures appear. Runs on in the background. */
@Composable
fun FillScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val progress by FillState.progress.collectAsStateWithLifecycle()
    val contacts by ContactsStore.contacts.collectAsStateWithLifecycle()
    val backups by Prefs.backups.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableStateOf(FillMode.MISSING) }
    var chosen by rememberSaveable { mutableStateOf(emptySet<Long>()) }
    var choosing by remember { mutableStateOf(false) }
    val made by Prefs.made.collectAsStateWithLifecycle()
    val all = contacts.orEmpty()
    val missing = all.count { !it.hasPhoto }
    val madeCount = all.count { it.madeHere(made) }
    val chosenCount = all.count { it.id in chosen }
    val replaces = mode == FillMode.EVERYONE || mode == FillMode.CHOSEN
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        FillState.start(context, mode, chosen)
    }
    val storage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        FillState.start(context, mode, chosen)
    }
    LaunchedEffect(Unit) { if (contacts == null) ContactsStore.refresh(context) }

    fun start() {
        when {
            replaces && backups && Pictures.needsPermission(context) -> storage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED ->
                notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> FillState.start(context, mode, chosen)
        }
    }

    val idle = !progress.running && !progress.finished
    val haptic = rememberHaptic()
    // A finished run gets the milestone buzz (once per run, not on every recomposition).
    var wasRunning by remember { mutableStateOf(progress.running) }
    LaunchedEffect(progress.running, progress.finished) {
        if (wasRunning && !progress.running && progress.finished) haptic(Haptic.DONE)
        wasRunning = progress.running
    }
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
                                val backupNote = if (backups) "current photos are backed up" else "backups are off, current photos are lost"
                                Choice(mode == FillMode.MISSING, "Only contacts without a picture", "$missing contacts") { mode = FillMode.MISSING }
                                Choice(
                                    mode == FillMode.MADE, "Redo the pictures Mycopi made",
                                    "$madeCount contacts · drawn again in the current style",
                                ) { mode = FillMode.MADE }
                                Choice(
                                    mode == FillMode.CHOSEN, "Contacts I choose…",
                                    if (chosenCount == 0) "Pick from your contacts" else "$chosenCount chosen · $backupNote",
                                ) { mode = FillMode.CHOSEN; choosing = true }
                                Choice(mode == FillMode.EVERYONE, "Every contact", "${all.size} contacts · $backupNote") { mode = FillMode.EVERYONE }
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
                        onClick = tapped(onClick = ::start),
                        enabled = when (mode) {
                            FillMode.MISSING -> missing > 0
                            FillMode.MADE -> madeCount > 0
                            FillMode.CHOSEN -> chosenCount > 0
                            FillMode.EVERYONE -> all.isNotEmpty()
                        },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) {
                        MaterialIcon(R.drawable.ic_auto_awesome, null)
                        Text("Start", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 8.dp))
                    }
                    progress.running -> FilledTonalButton(
                        onClick = tapped { FillState.stop(context) },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) { Text("Stop") }
                    else -> Button(
                        onClick = tapped { FillState.reset(); onClose() },
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) { Text("Done") }
                }
            }
        }
    }
    if (choosing) {
        ChooseContactsDialog(all, chosen, onDone = { chosen = it; choosing = false }) { choosing = false }
    }
}

/** A searchable list of contacts with checkboxes, for "Contacts I choose…". */
@Composable
private fun ChooseContactsDialog(
    contacts: List<ContactSummary>,
    initial: Set<Long>,
    onDone: (Set<Long>) -> Unit,
    onDismiss: () -> Unit,
) {
    var picked by remember { mutableStateOf(initial) }
    var query by remember { mutableStateOf("") }
    val shown = contacts.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
    WideAlertDialog(
        onDismiss = onDismiss,
        title = "Choose contacts",
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search") },
                    singleLine = true,
                    leadingIcon = { MaterialIcon(R.drawable.ic_search, null) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${picked.size} chosen", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    TextButton(onClick = tapped { picked = picked + shown.map { it.id } }) { Text("All") }
                    TextButton(onClick = tapped { picked = picked - shown.map { it.id }.toSet() }) { Text("None") }
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                    items(shown, key = { it.id }) { c ->
                        val on = c.id in picked
                        Row(
                            Modifier.fillMaxWidth()
                                .toggleable(on, role = Role.Checkbox, onValueChange = switched { picked = if (it) picked + c.id else picked - c.id })
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = on, onCheckedChange = null)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(c.name.ifEmpty { "(no name)" }, style = MaterialTheme.typography.bodyLarge)
                                Text(if (c.hasPhoto) "Has a picture" else "No picture", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirm = { TextButton(onClick = tapped { onDone(picked) }) { Text("Done") } },
        dismiss = { TextButton(onClick = tapped(onClick = onDismiss)) { Text("Cancel") } },
    )
}

@Composable
private fun Choice(selected: Boolean, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected, onClick = tapped(Haptic.SELECT, onClick), role = Role.RadioButton).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(horizontal = 12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
