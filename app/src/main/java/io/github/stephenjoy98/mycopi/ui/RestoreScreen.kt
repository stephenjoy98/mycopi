package io.github.stephenjoy98.mycopi.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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

/** Photos kept before Mycopi replaced them; tap one to put it back or delete it. */
@Composable
fun RestoreScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var reload by remember { mutableIntStateOf(0) }
    val backups by produceState<List<Backup>?>(null, reload) {
        value = withContext(Dispatchers.IO) { Pictures.backups(context) }
    }
    var picked by remember { mutableStateOf<Backup?>(null) }

    PageScaffold("Backed-up photos", onBack, snackbar) { padding ->
        val list = backups
        when {
            list == null -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
            list.isEmpty() -> EmptyState(
                R.drawable.ic_backup, "No backups",
                "When Mycopi replaces a photo, the old one is kept here (Pictures/Mycopi/Backups) so you can put it back. " +
                    "Backups from before reinstalling Mycopi are still in that folder, but Android hides them from the app.",
                Modifier.padding(padding),
            )
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(104.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(), bottom = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(list, key = { it.uri.toString() }) { backup ->
                    Column(Modifier.clickable { picked = backup }, horizontalAlignment = Alignment.CenterHorizontally) {
                        BackupImage(backup, Modifier.fillMaxWidth().aspectRatio(1f).clip(CircleShape))
                        Text(backup.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
                        Text(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(backup.time)),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                Assign.restore(context, contact.id, bytes) -> "Photo put back on ${contact.name}"
                                else -> "Contacts didn't accept the photo"
                            }
                        }
                        ContactsStore.refresh(context, 200)
                        snackbar.showSnackbar(message)
                    }
                }) { Text("Put back") }
            },
            dismiss = {
                Row2 {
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
    LaunchedEffect(Unit) { ContactsStore.refresh(context) }
}

@Composable
private fun Row2(content: @Composable () -> Unit) = androidx.compose.foundation.layout.Row { content() }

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
