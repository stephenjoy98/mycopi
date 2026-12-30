package io.github.stephenjoy98.mycopi.ui

import io.github.stephenjoy98.common.localization.Dates
import io.github.stephenjoy98.common.ui.*
import io.github.stephenjoy98.common.haptics.*
import androidx.compose.material3.DropdownMenuItem

import androidx.compose.material3.DropdownMenu

import androidx.activity.result.contract.ActivityResultContracts

import androidx.activity.compose.rememberLauncherForActivityResult

import android.Manifest

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material3.OutlinedButton
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stephenjoy98.mycopi.contacts.ContactSummary
import io.github.stephenjoy98.mycopi.data.Prefs
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.stephenjoy98.mycopi.R
import io.github.stephenjoy98.mycopi.contacts.Assign
import io.github.stephenjoy98.mycopi.contacts.ContactsRepo
import io.github.stephenjoy98.mycopi.contacts.ContactsStore
import io.github.stephenjoy98.mycopi.storage.Backup
import io.github.stephenjoy98.mycopi.storage.Pictures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Date

/**
 * Restore: photos kept before Mycopi replaced them (tap to put one back or delete it), and the pictures Mycopi
 * made (tap to take one off: the contact gets its old photo back if there's a backup, else no picture).
 */
@Composable
fun RestoreScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val haptic = rememberHaptic()
    var reload by remember { mutableIntStateOf(0) }
    val backups by produceState<List<Backup>?>(null, reload) {
        value = withContext(Dispatchers.IO) { Pictures.backups(context) }
    }
    val contacts by ContactsStore.contacts.collectAsStateWithLifecycle()
    val made by Prefs.made.collectAsStateWithLifecycle()
    val madeHere = remember(contacts, made) { contacts.orEmpty().filter { it.madeHere(made) } }
    var picked by remember { mutableStateOf<Backup?>(null) }
    var undoing by remember { mutableStateOf<ContactSummary?>(null) }
    var removeAll by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var deleteBackups by remember { mutableStateOf(false) }
    // Removing every picture asks twice: 1 = first question, 2 = "are you sure".
    var wipeStep by remember { mutableIntStateOf(0) }
    val storage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if (it) wipeStep = 1 }

    fun newestBackup(c: ContactSummary) = backups.orEmpty().filter { it.contactId == c.id }.maxByOrNull { it.time }

    /** Takes Mycopi's picture off [c]: its old photo back if there's a backup, else no picture. Null = done. */
    fun undo(c: ContactSummary): String? {
        val backup = newestBackup(c)
        val bytes = backup?.let { Pictures.read(context, it) }
        return if (bytes != null) Assign.restore(context, c.id, bytes)
        else if (Assign.remove(context, c)) null else "Contacts didn't let Mycopi remove it"
    }

    PageScaffold("Restore", onBack, snackbar, actions = {
        Box {
            TipIconButton(R.drawable.ic_more_vert, "More", { menu = true })
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("Delete all backups…") },
                    leadingIcon = { MaterialIcon(R.drawable.ic_delete, null) },
                    enabled = !backups.isNullOrEmpty() && !busy,
                    onClick = tapped(Haptic.WARNING) { menu = false; deleteBackups = true },
                )
                DropdownMenuItem(
                    text = { Text("Remove every picture…") },
                    leadingIcon = { MaterialIcon(R.drawable.ic_delete_sweep, null) },
                    enabled = !busy,
                    onClick = tapped(Haptic.WARNING) {
                        menu = false
                        if (Pictures.needsPermission(context)) storage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else wipeStep = 1
                    },
                )
            }
        }
    }) { padding ->
        val list = backups
        when {
            list == null -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator(); IndeterminateHaptics() }
            list.isEmpty() && madeHere.isEmpty() -> EmptyState(
                R.drawable.ic_backup, "Nothing to restore",
                "When Mycopi replaces a photo, the old one is kept here (Pictures/Mycopi/Backups) so you can put it back, " +
                    "and pictures Mycopi made show here so you can take them off. Backups from before reinstalling " +
                    "Mycopi are still in that folder, but Android hides them from the app.",
                Modifier.padding(padding),
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(104.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (list.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "h-backups") {
                        GridHeader("Photos kept before replacing · ${list.size}")
                    }
                    items(list, key = { it.uri.toString() }) { backup ->
                        Column(Modifier.clickable(onClick = tapped { picked = backup }), horizontalAlignment = Alignment.CenterHorizontally) {
                            BackupImage(backup, Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape))
                            Caption(backup.name, shownDate(backup.time))
                        }
                    }
                }
                if (madeHere.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "h-made") {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                            GridHeader("Pictures Mycopi made · ${madeHere.size}", Modifier.weight(1f))
                            OutlinedButton(onClick = tapped(Haptic.WARNING) { removeAll = true }, enabled = !busy) {
                                MaterialIcon(R.drawable.ic_delete_sweep, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Remove all…")
                            }
                        }
                    }
                    items(madeHere, key = { "made-${it.id}" }) { c ->
                        Column(Modifier.clickable(onClick = tapped { undoing = c }), horizontalAlignment = Alignment.CenterHorizontally) {
                            BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f)) { ContactAvatar(c, maxWidth) }
                            Caption(c.name, if (newestBackup(c) != null) "Was: a photo" else "Was: no picture")
                        }
                    }
                }
            }
        }
    }

    picked?.let { backup ->
        WideAlertDialog(
            onDismiss = { picked = null },
            title = backup.name,
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    BackupImage(backup, Modifier.size(160.dp).clip(CircleShape))
                    Text("Put this photo back on ${backup.name}?", modifier = Modifier.padding(top = 16.dp))
                }
            },
            confirm = {
                TextButton(onClick = tapped {
                    picked = null
                    scope.launch {
                        val message = withContext(Dispatchers.IO) {
                            val contact = ContactsRepo.get(context, backup.contactId)
                                ?: ContactsRepo.all(context).firstOrNull { it.name.equals(backup.name, ignoreCase = true) }
                            val bytes = Pictures.read(context, backup)
                            when {
                                contact == null -> "${backup.name} isn't in your contacts any more"
                                bytes == null -> "Couldn't read the backup"
                                else -> Assign.restore(context, contact.id, bytes)?.let { "Couldn't put the photo back: $it" }
                                    ?: "Photo put back on ${contact.name}"
                            }
                        }
                        haptic(if (message.startsWith("Photo put back")) Haptic.CONFIRM else Haptic.REJECT)
                        ContactsStore.refresh(context, 200)
                        snackbar.showSnackbar(message)
                    }
                }) { Text("Put back") }
            },
            dismiss = {
                Row {
                    TextButton(onClick = tapped(Haptic.REJECT) {
                        picked = null
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { Pictures.delete(context, backup) }
                            reload++
                            snackbar.showSnackbar(if (ok) "Backup deleted" else "Couldn't delete the backup")
                        }
                    }) { Text("Delete") }
                    TextButton(onClick = tapped { picked = null }) { Text("Cancel") }
                }
            },
        )
    }

    undoing?.let { c ->
        val backup = newestBackup(c)
        val info = made[c.id]
        WideAlertDialog(
            onDismiss = { undoing = null },
            title = c.name,
            text = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ContactAvatar(c, 64.dp)
                        if (info != null) {
                            Text(
                                "Picture made " + shownDate(info.time) + " · version ${info.version}",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 16.dp),
                            )
                        }
                    }
                    Text(
                        if (backup != null) "Take Mycopi's picture off ${c.name} and put their old photo back?"
                        else "Take Mycopi's picture off ${c.name}? They had no picture before, so they'll go back to none.",
                        modifier = Modifier.padding(top = 16.dp),
                    )
                }
            },
            confirm = {
                TextButton(onClick = tapped {
                    undoing = null
                    scope.launch {
                        val error = withContext(Dispatchers.IO) { undo(c) }
                        ContactsStore.refresh(context, 200)
                        haptic(if (error == null) Haptic.CONFIRM else Haptic.REJECT)
                        snackbar.showSnackbar(error?.let { "Couldn't change ${c.name}: $it" } ?: "Mycopi's picture taken off ${c.name}")
                    }
                }) { Text(if (backup != null) "Put old photo back" else "Remove picture") }
            },
            dismiss = { TextButton(onClick = tapped { undoing = null }) { Text("Cancel") } },
        )
    }

    if (removeAll) {
        WideAlertDialog(
            onDismiss = { removeAll = false },
            title = "Remove all of Mycopi's pictures?",
            text = {
                Text(
                    "${madeHere.size} contacts go back to how they were: their old photo where there's a backup, " +
                        "otherwise no picture. Pictures you saved to Pictures/Mycopi stay.",
                )
            },
            confirm = {
                TextButton(onClick = tapped(Haptic.REJECT) {
                    removeAll = false
                    busy = true
                    val targets = madeHere
                    scope.launch {
                        val failed = withContext(Dispatchers.IO) { targets.count { undo(it) != null } }
                        busy = false
                        ContactsStore.refresh(context, 200)
                        snackbar.showSnackbar(
                            if (failed == 0) "Removed ${targets.size} pictures"
                            else "Removed ${targets.size - failed} pictures; $failed couldn't be changed",
                        )
                    }
                }) { Text("Remove all") }
            },
            dismiss = { TextButton(onClick = tapped { removeAll = false }) { Text("Cancel") } },
        )
    }
    if (deleteBackups) {
        val n = backups.orEmpty().size
        WideAlertDialog(
            onDismiss = { deleteBackups = false },
            title = "Delete all backups?",
            text = { Text("The $n photos kept in Pictures/Mycopi/Backups are deleted, so they can't be put back any more.") },
            confirm = {
                TextButton(onClick = tapped(Haptic.REJECT) {
                    deleteBackups = false
                    busy = true
                    val targets = backups.orEmpty()
                    scope.launch {
                        val deleted = withContext(Dispatchers.IO) { targets.count { Pictures.delete(context, it) } }
                        busy = false
                        reload++
                        snackbar.showSnackbar(if (deleted == targets.size) "Deleted $deleted backups" else "Deleted $deleted of ${targets.size} backups")
                    }
                }) { Text("Delete all") }
            },
            dismiss = { TextButton(onClick = tapped { deleteBackups = false }) { Text("Cancel") } },
        )
    }

    if (wipeStep > 0) {
        val withPhoto = contacts.orEmpty().filter { it.hasPhoto }
        WideAlertDialog(
            onDismiss = { wipeStep = 0 },
            title = if (wipeStep == 1) "Remove every contact's picture?" else "Are you sure?",
            text = {
                Text(
                    if (wipeStep == 1) {
                        "All ${withPhoto.size} contacts with a picture go back to none, whoever set it: Mycopi, Micopi, " +
                            "you, or a synced account. Every photo is backed up to Pictures/Mycopi/Backups first, even " +
                            "if backups are off, so you can put them back here."
                    } else {
                        "This takes the picture off ${withPhoto.size} contacts. Contacts whose photo couldn't be backed " +
                            "up are left as they are."
                    },
                )
            },
            confirm = {
                TextButton(onClick = tapped(if (wipeStep == 1) Haptic.WARNING else Haptic.REJECT) {
                    if (wipeStep == 1) { wipeStep = 2; return@tapped }
                    wipeStep = 0
                    busy = true
                    scope.launch {
                        var removed = 0
                        var kept = 0
                        withContext(Dispatchers.IO) {
                            for (c in withPhoto) {
                                val bytes = ContactsRepo.photoBytes(context, c.id)
                                val safe = bytes != null && Pictures.backUp(context, c.id, c.name, bytes)
                                if (safe && Assign.remove(context, c)) removed++ else kept++
                            }
                        }
                        busy = false
                        reload++
                        ContactsStore.refresh(context, 200)
                        snackbar.showSnackbar(
                            if (kept == 0) "Removed $removed pictures. They're all backed up here."
                            else "Removed $removed pictures; $kept were left because they couldn't be backed up or changed",
                        )
                    }
                }) { Text(if (wipeStep == 1) "Continue" else "Remove every picture") }
            },
            dismiss = { TextButton(onClick = tapped { wipeStep = 0 }) { Text("Cancel") } },
        )
    }
    LaunchedEffect(Unit) { ContactsStore.refresh(context) }
}

@Composable
private fun GridHeader(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = modifier.padding(vertical = 4.dp))
}

@Composable
private fun Caption(title: String, sub: String) {
    Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
    Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
}

@Composable
private fun BackupImage(backup: Backup, modifier: Modifier) {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, backup.uri) {
        value = withContext(Dispatchers.IO) {
            Pictures.read(context, backup)?.let { bytes ->
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
            }
        }
    }
    val img = image
    if (img != null) Image(img, backup.name, modifier, contentScale = ContentScale.Crop)
    else Box(modifier)
}

/** A moment ([ms]) as a date, written the way Settings › Localization says (app-common's [Dates]). */
private fun shownDate(ms: Long): String =
    Dates.show(java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).toLocalDate())
