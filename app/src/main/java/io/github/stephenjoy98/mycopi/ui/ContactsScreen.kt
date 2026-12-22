package io.github.stephenjoy98.mycopi.ui

import io.github.stephenjoy98.common.ui.DOCK_GAP
import io.github.stephenjoy98.common.ui.DOCK_HEIGHT
import io.github.stephenjoy98.common.ui.LocalDockInset
import io.github.stephenjoy98.common.haptics.*
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stephenjoy98.mycopi.R
import io.github.stephenjoy98.mycopi.contacts.Assign
import io.github.stephenjoy98.mycopi.contacts.ContactSummary
import io.github.stephenjoy98.mycopi.contacts.ContactsRepo
import io.github.stephenjoy98.mycopi.contacts.ContactsStore
import io.github.stephenjoy98.mycopi.data.Prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import io.github.stephenjoy98.common.ui.SwipeSnackbarHost

enum class ContactFilter { NO_PICTURE, MADE_HERE, ALL }

/** Home: every contact, filtered to those without a picture by default, with "Fill in all". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(open: (Page) -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(ContactsRepo.canRead(context) && ContactsRepo.canWrite(context)) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        askedOnce = true
        granted = result.values.all { it } || (ContactsRepo.canRead(context) && ContactsRepo.canWrite(context))
        if (granted) ContactsStore.refresh(context)
    }
    val contacts by ContactsStore.contacts.collectAsStateWithLifecycle()
    val made by Prefs.made.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(ContactFilter.NO_PICTURE) }
    var query by rememberSaveable { mutableStateOf("") }
    val snackbar = remember { SnackbarHostState() }
    val haptic = rememberHaptic()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    LaunchedEffect(granted) { if (granted) ContactsStore.refresh(context) }

    val all = contacts.orEmpty()
    val noPicture = all.count { !it.hasPhoto }
    val madeHere = all.count { it.madeHere(made) }
    val shown = all.filter {
        when (filter) {
            ContactFilter.NO_PICTURE -> !it.hasPhoto
            ContactFilter.MADE_HERE -> it.madeHere(made)
            ContactFilter.ALL -> true
        } && (query.isBlank() || it.name.contains(query.trim(), ignoreCase = true))
    }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val fabExpanded by remember { derivedStateOf { listState.firstVisibleItemIndex < 2 } }

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = { Text("Mycopi") },
                scrollBehavior = scroll,
            )
        },
        snackbarHost = { SwipeSnackbarHost(snackbar) },
        floatingActionButton = {
            if (granted && noPicture > 0) {
                ExtendedFloatingActionButton(
                    onClick = tapped { open(Page.Fill) },
                    expanded = fabExpanded,
                    // Above the dock (app-common), which floats over the bottom of the page.
                    modifier = Modifier.padding(bottom = DOCK_HEIGHT + DOCK_GAP).semantics { contentDescription = "Fill in pictures" },
                    icon = { MaterialIcon(R.drawable.ic_auto_awesome, null) },
                    text = { Text("Fill in all $noPicture") },
                )
            }
        },
    ) { padding ->
        when {
            !granted -> EmptyState(
                R.drawable.ic_contacts,
                "Mycopi needs your contacts",
                "To find contacts without a picture and give them one. Nothing leaves your phone.",
                Modifier.padding(padding),
            ) {
                Button(onClick = tapped {
                    val denied = askedOnce && !ContactsRepo.canRead(context)
                    if (denied) {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                        )
                    } else {
                        request.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS))
                    }
                }) { Text(if (askedOnce) "Open app settings" else "Allow access") }
            }
            contacts == null -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 96.dp + LocalDockInset.current),
            ) {
                item(key = "search") { SearchField(query) { query = it } }
                item(key = "chips") {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChipFor("No picture · $noPicture", filter == ContactFilter.NO_PICTURE) { filter = ContactFilter.NO_PICTURE }
                        FilterChipFor("Made here · $madeHere", filter == ContactFilter.MADE_HERE) { filter = ContactFilter.MADE_HERE }
                        FilterChipFor("All · ${all.size}", filter == ContactFilter.ALL) { filter = ContactFilter.ALL }
                    }
                }
                if (shown.isEmpty()) {
                    item(key = "empty") {
                        Box(Modifier.height(360.dp)) {
                            EmptyState(
                                if (filter == ContactFilter.NO_PICTURE) R.drawable.ic_check else R.drawable.ic_person,
                                when {
                                    query.isNotBlank() -> "No matches"
                                    filter == ContactFilter.NO_PICTURE -> "Everyone has a picture"
                                    filter == ContactFilter.MADE_HERE -> "No Mycopi pictures yet"
                                    else -> "No contacts"
                                },
                                when {
                                    query.isNotBlank() -> "No contact here is called \"${query.trim()}\"."
                                    filter == ContactFilter.NO_PICTURE -> "Every contact already has a photo or a Mycopi picture."
                                    filter == ContactFilter.MADE_HERE -> "Pictures you set with Mycopi show up here."
                                    else -> "Contacts you add on this phone show up here."
                                },
                            )
                        }
                    }
                }
                items(shown, key = { it.id }) { contact ->
                    val index = shown.indexOf(contact)
                    val letter = contact.name.take(1).uppercase()
                    val showLetter = index == 0 || shown[index - 1].name.take(1).uppercase() != letter
                    ContactRow(
                        contact = contact,
                        letter = if (showLetter) letter else "",
                        madeHere = contact.madeHere(made),
                        onClick = tapped { open(Page.Contact(contact.id)) },
                        onQuickFill = {
                            haptic(Haptic.TAP)
                            scope.launch {
                                val result = withContext(Dispatchers.Default) { Assign.set(context, contact, 0, Prefs.pictureOptions()) }
                                ContactsStore.refresh(context, 200)
                                haptic(if (result is Assign.Result.Done) Haptic.CONFIRM else Haptic.REJECT)
                                if (result is Assign.Result.Done) {
                                    val r = snackbar.showSnackbar("Picture set for ${contact.name}", "Undo", duration = SnackbarDuration.Short)
                                    if (r == SnackbarResult.ActionPerformed) {
                                        haptic(Haptic.OFF)
                                        withContext(Dispatchers.IO) { Assign.remove(context, contact) }
                                        ContactsStore.refresh(context, 200)
                                    }
                                } else {
                                    snackbar.showSnackbar("Couldn't set a picture for ${contact.name}")
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    TextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text("Search contacts") },
        leadingIcon = { MaterialIcon(R.drawable.ic_search, null) },
        trailingIcon = if (query.isEmpty()) null else ({ TipIconButton(R.drawable.ic_close, "Clear", { onChange("") }) }),
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = RoundedCornerShape(28.dp),
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun FilterChipFor(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = tapped(Haptic.SELECT, onClick),
        label = { Text(label) },
        leadingIcon = if (selected) ({ MaterialIcon(R.drawable.ic_check, null, Modifier.size(18.dp)) }) else null,
    )
}

@Composable
private fun ContactRow(contact: ContactSummary, letter: String, madeHere: Boolean, onClick: () -> Unit, onQuickFill: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = tapped(onClick = onClick)).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            letter,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.width(56.dp).padding(start = 4.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        ContactAvatar(contact, 48.dp)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(contact.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(
                when {
                    !contact.hasPhoto -> "No picture"
                    madeHere -> "Made with Mycopi"
                    else -> "Photo"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!contact.hasPhoto) TipIconButton(R.drawable.ic_auto_awesome, "Give ${contact.name} a picture", onQuickFill, Modifier.padding(end = 8.dp))
        else Spacer(Modifier.width(16.dp))
    }
}

/** The contact's picture, or a letter if it has none. */
@Composable
fun ContactAvatar(contact: ContactSummary, size: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(null, contact.id, contact.photoKey) {
        value = if (!contact.hasPhoto) null else withContext(Dispatchers.IO) { ContactsRepo.thumbnail(context, contact)?.asImageBitmap() }
    }
    val img = image
    if (img != null) {
        Image(img, null, modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    } else {
        LetterAvatar(contact.name, size, modifier)
    }
}
