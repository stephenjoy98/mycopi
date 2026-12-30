package io.github.stephenjoy98.mycopi.ui

import io.github.stephenjoy98.common.ui.*
import io.github.stephenjoy98.common.winter.snowCap
import io.github.stephenjoy98.common.winter.snowRoom
import io.github.stephenjoy98.common.theme.effectsSpring
import io.github.stephenjoy98.common.ui.ConnectedButtonGroup
import io.github.stephenjoy98.common.haptics.*
import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stephenjoy98.mycopi.R
import io.github.stephenjoy98.mycopi.contacts.Assign
import io.github.stephenjoy98.mycopi.contacts.ContactsRepo
import io.github.stephenjoy98.mycopi.contacts.ContactsStore
import io.github.stephenjoy98.mycopi.data.Prefs
import io.github.stephenjoy98.mycopi.engine.Letters
import io.github.stephenjoy98.mycopi.engine.PictureFactory
import io.github.stephenjoy98.mycopi.engine.PictureOptions
import io.github.stephenjoy98.mycopi.engine.Seed
import io.github.stephenjoy98.mycopi.engine.Style
import io.github.stephenjoy98.mycopi.storage.Pictures
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import io.github.stephenjoy98.common.ui.SwipeSnackbarHost

/** One contact: a large preview, "Another one", style and letter, then set or save it. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ContactScreen(contactId: Long, onBack: () -> Unit, open: (Page) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val haptic = rememberHaptic()
    val contacts by ContactsStore.contacts.collectAsStateWithLifecycle()
    val made by Prefs.made.collectAsStateWithLifecycle()
    val contact = contacts?.firstOrNull { it.id == contactId }
        ?: produceState(null as io.github.stephenjoy98.mycopi.contacts.ContactSummary?, contactId) {
            value = withContext(Dispatchers.IO) { ContactsRepo.get(context, contactId) }
        }.value
    val previous = made[contactId]
    var version by rememberSaveable { mutableStateOf(previous?.version ?: 0) }
    var style by rememberSaveable { mutableStateOf(previous?.style ?: Prefs.style.value) }
    var letters by rememberSaveable { mutableStateOf(previous?.letters ?: Prefs.letters.value) }
    val mix = previous?.takeIf { it.style == Style.MIX }?.mix ?: Prefs.mix.collectAsStateWithLifecycle().value
    var busy by remember { mutableStateOf(false) }
    var confirmReplace by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var confirmRemove by remember { mutableStateOf(false) }
    // The card shows the contact's current picture until you start making a new one.
    var browsing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(contact?.photoKey) { browsing = false }
    val current by produceState<Bitmap?>(null, contact?.id, contact?.photoKey) {
        val c = contact
        value = if (c?.photoKey == null) null else withContext(Dispatchers.IO) { ContactsRepo.picture(context, c.id, PREVIEW_SIZE) }
    }
    val showingCurrent = contact?.hasPhoto == true && !browsing

    val seed by produceState<Seed?>(null, contact?.id, contact?.name) {
        value = contact?.let { c -> withContext(Dispatchers.IO) { ContactsRepo.seed(context, c) } }
    }
    val preview by produceState<Bitmap?>(null, seed, version, style, letters, mix) {
        val s = seed ?: return@produceState
        value = withContext(Dispatchers.Default) { PictureFactory.make(context, s, version, PictureOptions(style, letters, PREVIEW_SIZE, mix)) }
    }
    val options = PictureOptions(style, letters, Prefs.size.collectAsStateWithLifecycle().value, mix)

    // A picture set from Find online: say so here, with Undo.
    // (Collected rather than keyed on the value: clearing it used to restart the effect and cancel the snackbar.)
    LaunchedEffect(contactId) {
        snapshotFlow { PendingSnack.next }.filterNotNull().filter { it.contactId == contactId }.collect { pending ->
            PendingSnack.next = null
            val undo = pending.undo
            val result = snackbar.showSnackbar(pending.message, actionLabel = if (undo != null) "Undo" else null, duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed && undo != null) snackbar.showSnackbar(undo())
        }
    }

    fun assign() {
        val c = contact ?: return
        busy = true
        scope.launch {
            val result = withContext(Dispatchers.Default) { Assign.set(context, c, version, options) }
            busy = false
            haptic(if (result is Assign.Result.Done) Haptic.CONFIRM else Haptic.REJECT)
            if (result is Assign.Result.Done) browsing = false
            ContactsStore.refresh(context, 200)
            snackbar.showSnackbar(
                when (result) {
                    is Assign.Result.Done -> if (result.backedUp) "Picture set. The old photo is in Pictures/Mycopi/Backups." else "Picture set"
                    Assign.Result.NoName -> "This contact has no name to make a picture from"
                    Assign.Result.Refused -> "Contacts didn't accept the picture (the account may be read-only)"
                },
            )
        }
    }

    // Android 8 and 9 need the storage permission for backups and saving.
    val storage = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun needStorage(): Boolean {
        if (Pictures.needsPermission(context)) {
            storage.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return true
        }
        return false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { BackButton(onBack) },
                actions = {
                    TipIconButton(R.drawable.ic_share, "Share picture", {
                        val s = seed ?: return@TipIconButton
                        scope.launch { share(context, s, version, options) }
                    })
                    Box {
                        TipIconButton(R.drawable.ic_more_vert, "More", { menu = true })
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Open in Contacts") },
                                leadingIcon = { MaterialIcon(R.drawable.ic_open_in_new, null) },
                                onClick = tapped {
                                    menu = false
                                    contact?.let { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, it.uri)) } }
                                },
                            )
                            if (contact?.hasPhoto == true) {
                                DropdownMenuItem(
                                    text = { Text("Remove picture") },
                                    leadingIcon = { MaterialIcon(R.drawable.ic_hide_image, null) },
                                    onClick = tapped(Haptic.WARNING) { menu = false; confirmRemove = true },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Restore") },
                                leadingIcon = { MaterialIcon(R.drawable.ic_restore, null) },
                                onClick = tapped { menu = false; open(Page.Restore) },
                            )
                        }
                    }
                },
            )
        },
        snackbarHost = { SwipeSnackbarHost(snackbar) },
    ) { padding ->
        if (contact == null) {
            Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                if (contacts == null) { CircularProgressIndicator(); IndeterminateHaptics() } else Text("This contact no longer exists")
            }
        } else Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).navigationBarsPadding()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.snowRoom().fillMaxWidth().widthIn(max = 480.dp).aspectRatio(1f).snowCap(28.dp),
            ) {
                Box(Modifier.padding(40.dp), Alignment.Center) {
                    Crossfade(if (showingCurrent) current else preview, animationSpec = effectsSpring(), label = "preview") { bmp ->
                        if (bmp == null) {
                            Box(Modifier.fillMaxSize().clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest))
                        } else {
                            Image(bmp.asImageBitmap(), if (showingCurrent) "${contact.name}'s picture now" else "New picture for ${contact.name}", Modifier.fillMaxSize().clip(CircleShape))
                        }
                    }
                }
            }
            Text(
                contact.name,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 20.dp),
            )
            Text(
                when {
                    showingCurrent && contact.madeHere(made) -> "Current picture  ·  made with Mycopi"
                    showingCurrent -> "Current picture"
                    !contact.hasPhoto -> "No picture yet  ·  version ${version + 1}"
                    else -> "New picture  ·  version ${version + 1}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            if (contact.hasPhoto && browsing) {
                TextButton(onClick = tapped { browsing = false }) { Text("Show current picture") }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = CircleShape,
                modifier = Modifier.padding(top = 16.dp).snowCap(24.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TipIconButton(R.drawable.ic_chevron_left, "Previous one", { version--; browsing = true }, enabled = version > 0)
                    TextButton(onClick = tapped { version++; browsing = true }) { Text("Another one") }
                    TipIconButton(R.drawable.ic_chevron_right, "Next one", { version++; browsing = true })
                }
            }
            // Seven styles don't fit a segmented row, so they wrap as chips; Mix uses the styles ticked in Settings.
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                Style.entries.forEach { s ->
                    FilterChip(
                        selected = style == s,
                        onClick = tapped(Haptic.SELECT) { style = s; browsing = true },
                        label = { Text(s.shortLabel) },
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Letters", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(end = 16.dp))
                val choices = listOf(Letters.NONE to "None", Letters.FIRST to "First", Letters.INITIALS to "Initials")
                ConnectedButtonGroup(
                    labels = choices.map { it.second },
                    selected = choices.indexOfFirst { it.first == letters },
                    onSelect = { letters = choices[it].first; browsing = true },
                    modifier = Modifier.weight(1f),
                    showCheck = false,
                )
            }
            Button(
                onClick = tapped {
                    if (showingCurrent) { browsing = true; return@tapped }
                    if (Prefs.backups.value && contact.hasPhoto && needStorage()) return@tapped
                    if (contact.hasPhoto && !contact.madeHere(made)) { haptic(Haptic.WARNING); confirmReplace = true } else assign()
                },
                enabled = !busy && seed != null,
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp).height(56.dp),
            ) {
                if (busy) { CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp); IndeterminateHaptics() }
                else {
                    MaterialIcon(R.drawable.ic_account_circle, null)
                    Spacer(Modifier.size(10.dp))
                    Text(if (showingCurrent) "Make a new picture" else "Set as contact picture")
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = tapped {
                        if (needStorage()) return@tapped
                        val s = seed ?: return@tapped
                        scope.launch {
                            val ok = withContext(Dispatchers.Default) {
                                PictureFactory.make(context, s, version, options)?.let { Pictures.saveCreated(context, it, contact.name) } == true
                            }
                            haptic(if (ok) Haptic.CONFIRM else Haptic.REJECT)
                            snackbar.showSnackbar(if (ok) "Saved to Pictures/Mycopi" else "Couldn't save the picture")
                        }
                    },
                    enabled = seed != null,
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    MaterialIcon(R.drawable.ic_download, null)
                    Spacer(Modifier.size(8.dp))
                    Text("Save")
                }
                OutlinedButton(
                    onClick = tapped {
                        if (Prefs.backups.value && contact.hasPhoto && needStorage()) return@tapped
                        open(Page.Find(contact.id))
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    MaterialIcon(R.drawable.ic_image_search, null)
                    Spacer(Modifier.size(8.dp))
                    Text("Find online")
                }
            }
        }
    }

    if (confirmReplace && contact != null) {
        WideAlertDialog(
            onDismiss = { confirmReplace = false },
            title = "Replace ${contact.name}'s photo?",
            text = {
                Text(
                    if (Prefs.backups.value) "The current photo is kept in Pictures/Mycopi/Backups, so you can put it back later."
                    else "Backups are off in Settings, so the current photo can't be put back.",
                )
            },
            confirm = { TextButton(onClick = tapped { confirmReplace = false; assign() }) { Text("Replace") } },
            dismiss = { TextButton(onClick = tapped { confirmReplace = false }) { Text("Cancel") } },
        )
    }
    if (confirmRemove && contact != null) {
        WideAlertDialog(
            onDismiss = { confirmRemove = false },
            title = "Remove ${contact.name}'s picture?",
            text = { Text("The contact goes back to showing a letter. This doesn't make a backup.") },
            confirm = {
                TextButton(onClick = tapped {
                    confirmRemove = false
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { Assign.remove(context, contact) }
                        ContactsStore.refresh(context, 200)
                        haptic(if (ok) Haptic.OFF else Haptic.REJECT)
                        snackbar.showSnackbar(if (ok) "Picture removed" else "Couldn't remove the picture")
                    }
                }) { Text("Remove") }
            },
            dismiss = { TextButton(onClick = tapped { confirmRemove = false }) { Text("Cancel") } },
        )
    }
}

/** Preview size on screen; the picture that's set or saved uses the size from Settings. */
private const val PREVIEW_SIZE = 720

private suspend fun share(context: android.content.Context, seed: Seed, version: Int, options: PictureOptions) {
    val uri = withContext(Dispatchers.Default) {
        val bmp = PictureFactory.make(context, seed, version, options) ?: return@withContext null
        val dir = File(context.cacheDir, "shared").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "${seed.name.replace(Regex("[^\\p{L}\\p{N}]+"), "-")}.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    } ?: return
    val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, null))
}
