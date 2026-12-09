package io.github.stephenjoy98.mycopi.ui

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
import java.text.DateFormat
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

    fun newestBackup(c: ContactSummary) = backups.orEmpty().filter { it.contactId == c.id }.maxByOrNull { it.time }

    /** Takes Mycopi's picture off [c]: its old photo back if there's a backup, else no picture. Null = done. */
    fun undo(c: ContactSummary): String? {
        val backup = newestBackup(c)
        val bytes = backup?.let { Pictures.read(context, it) }
        return if (bytes != null) Assign.restore(context, c.id, bytes)
        else if (Assign.remove(context, c)) null else "Contacts didn't let Mycopi remove it"
    }

    PageScaffold("Restore", onBack, snackbar) { padding ->
        val list = backups
        when {
            list == null -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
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
                        Column(Modifier.clickable { picked = backup }, horizontalAlignment = Alignment.CenterHorizontally) {
                            BackupImage(backup, Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape))
                            Caption(backup.name, DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(backup.time)))
                        }
                    }
                }
                if (madeHere.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "h-made") {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                            GridHeader("Pictures Mycopi made · ${madeHere.size}", Modifier.weight(1f))
                            OutlinedButton(onClick = { removeAll = true }, enabled = !busy) {
                                MaterialIcon(R.drawable.ic_delete_sweep, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Remove all…")
                            }
                        }
                    }
                    items(madeHere, key = { "made-${it.id}" }) { c ->
                        Column(Modifier.clickable { undoing = c }, horizontalAlignment = Alignment.CenterHorizontally) {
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
                TextButton(onClick = {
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
                        ContactsStore.refresh(context, 200)
                        snackbar.showSnackbar(message)
                    }
                }) { Text("Put back") }
            },
            dismiss = {
                Row {
                    TextButton(onClick = {
                        picked = null
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { Pictures.delete(context, backup) }
                            reload++
                            snackbar.showSnackbar(if (ok) "Backup deleted" else "Couldn't delete the backup")
                        }
                    }) { Text("Delete") }
                    TextButton(onClick = { picked = null }) { Text("Cancel") }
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
                                "Picture made " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(info.time)) + " · version ${info.version}",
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
                TextButton(onClick = {
                    undoing = null
                    scope.launch {
                        val error = withContext(Dispatchers.IO) { undo(c) }
                        ContactsStore.refresh(context, 200)
                        snackbar.showSnackbar(error?.let { "Couldn't change ${c.name}: $it" } ?: "Mycopi's picture taken off ${c.name}")
                    }
                }) { Text(if (backup != null) "Put old photo back" else "Remove picture") }
            },
            dismiss = { TextButton(onClick = { undoing = null }) { Text("Cancel") } },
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
                TextButton(onClick = {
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
            dismiss = { TextButton(onClick = { removeAll = false }) { Text("Cancel") } },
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
