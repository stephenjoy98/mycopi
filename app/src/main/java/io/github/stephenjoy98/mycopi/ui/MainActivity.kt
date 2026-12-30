package io.github.stephenjoy98.mycopi.ui

import io.github.stephenjoy98.mycopi.R
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.AnimatedVisibility
import io.github.stephenjoy98.common.theme.spatialSpring
import io.github.stephenjoy98.common.ui.dockInset
import io.github.stephenjoy98.common.ui.LocalDockInset
import io.github.stephenjoy98.common.ui.DockTab
import io.github.stephenjoy98.common.ui.AppDock
import io.github.stephenjoy98.common.changelog.WhatsNewSheet
import io.github.stephenjoy98.common.ui.PredictiveBackPages
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.IntOffset
import io.github.stephenjoy98.common.theme.effectsSpring
import io.github.stephenjoy98.common.theme.LocalExpressive
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import io.github.stephenjoy98.mycopi.BuildConfig
import io.github.stephenjoy98.mycopi.contacts.ContactsStore
import io.github.stephenjoy98.common.changelog.Changelog
import io.github.stephenjoy98.mycopi.data.Prefs
import io.github.stephenjoy98.common.changelog.Release
import io.github.stephenjoy98.mycopi.update.UpdateWorker
import io.github.stephenjoy98.mycopi.update.Updater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.lifecycle.lifecycleScope
import io.github.stephenjoy98.common.sharing.SharedSettings

/** The pages above the contacts list. */
sealed interface Page {
    data class Contact(val id: Long) : Page
    data object Fill : Page
    data class Find(val contactId: Long) : Page
    data object Settings : Page
    data object Restore : Page
    data object Look : Page
    data object Pictures : Page
    data object Backups : Page
    data object About : Page
    data object Changelog : Page
    data object Features : Page
    data object Updates : Page
    data object Localization : Page

    fun key(): String = when (this) {
        is Contact -> "contact:$id"
        is Find -> "find:$contactId"
        Fill -> "fill"
        Settings -> "settings"
        Restore -> "restore"
        Look -> "look"
        Pictures -> "settings/pictures"
        Backups -> "settings/backups"
        About -> "about"
        Changelog -> "changelog"
        Features -> "features"
        Updates -> "updates"
        Localization -> "settings/localization"
    }

    companion object {
        fun fromKey(key: String): Page? = when {
            key.startsWith("contact:") -> key.removePrefix("contact:").toLongOrNull()?.let(::Contact)
            key.startsWith("find:") -> key.removePrefix("find:").toLongOrNull()?.let(::Find)
            key == "fill" -> Fill
            key == "settings" -> Settings
            key == "restore" -> Restore
            key == "look" -> Look
            key == "settings/pictures" -> Pictures
            key == "settings/backups" -> Backups
            key == "about" -> About
            key == "changelog" -> Changelog
            key == "features" -> Features
            key == "updates" -> Updates
            key == "settings/localization" -> Localization
            else -> null
        }
    }
}

class MainActivity : ComponentActivity() {
    private var stoppedAt = 0L
    private val requested = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) requested.value = intent?.getStringExtra(EXTRA_OPEN)
        setContent {
            MycopiTheme {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    App(requested.value) { requested.value = null }
                    // The winter theme's snow falls in front of everything (app-common; off outside December to February).
                    io.github.stephenjoy98.common.winter.Snowfall()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requested.value = intent.getStringExtra(EXTRA_OPEN)
    }

    override fun onResume() {
        super.onResume()
        ContactsStore.refresh(this)
        Updater.inForeground = true
        // An update still "installing" when you come back means Android's confirmation was missed: offer it again.
        if (Updater.resumeMissedInstall()) UpdatePrompt.offeredThisSession = false
    }

    override fun onPause() {
        super.onPause()
        Updater.inForeground = false
    }

    override fun onStart() {
        super.onStart()
        // Back after a while away counts as opening the app again: a new version may be offered once more.
        if (stoppedAt > 0 && System.currentTimeMillis() - stoppedAt > NEW_SESSION_AFTER_MS) UpdatePrompt.offeredThisSession = false
        UpdateWorker.runNow(this)
        // Choices my other apps made under Localization since Mycopi was last in front (app-common SharedSettings).
        lifecycleScope.launch { runCatching { SharedSettings.pull(this@MainActivity) } }
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = System.currentTimeMillis()
        // An update downloaded while you were using the app installs once you leave it.
        if (Prefs.autoUpdate.value) {
            val app = applicationContext
            CoroutineScope(Dispatchers.IO).launch { Updater.installIfWaiting(app) }
        }
    }

    companion object {
        const val EXTRA_OPEN = "open"
        const val OPEN_FILL = "fill"
        const val OPEN_UPDATES = "updates"
        private const val NEW_SESSION_AFTER_MS = 30 * 60_000L

        /** A tap target for notifications; each page gets its own request code so their intents stay distinct. */
        fun openIntent(context: Context, page: String?): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
                .setAction("open.${page ?: "app"}")
                .apply { if (page != null) putExtra(EXTRA_OPEN, page) }
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            return PendingIntent.getActivity(context, (page ?: "app").hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
    }
}

private val stackSaver = listSaver<SnapshotStateList<Page>, String>(
    save = { list -> list.map { it.key() } },
    restore = { keys -> mutableStateListOf<Page>().apply { addAll(keys.mapNotNull(Page::fromKey)) } },
)

@Composable
private fun App(requested: String?, onHandled: () -> Unit) {
    val context = LocalContext.current
    val stack = rememberSaveable(saver = stackSaver) { mutableStateListOf() }
    var popping by remember { mutableStateOf(false) }
    var whatsNew by remember { mutableStateOf<List<Release>?>(null) }
    // Keeps each page's saved state (filter, search, scroll) while it's in the stack, so coming back restores it.
    val saved = rememberSaveableStateHolder()

    fun open(page: Page) {
        popping = false
        if (stack.lastOrNull() != page) stack.add(page)
    }

    fun pop() {
        popping = true
        if (stack.isNotEmpty()) {
            val gone = stack.removeAt(stack.lastIndex)
            if (gone !in stack) saved.removeState(gone.key())
        }
    }

    LaunchedEffect(requested) {
        val target = when (requested) {
            MainActivity.OPEN_FILL -> Page.Fill
            MainActivity.OPEN_UPDATES -> Page.Updates
            else -> null
        }
        if (target != null) {
            stack.toList().forEach { saved.removeState(it.key()) }
            stack.clear()
            open(target)
        }
        if (requested != null) onHandled()
    }
    LaunchedEffect(Unit) {
        val last = Prefs.lastSeenVersion
        if (last != null && last != BuildConfig.VERSION_NAME) {
            whatsNew = Changelog.whatsNew(Changelog.load(context), last, BuildConfig.VERSION_NAME).ifEmpty { null }
        }
        Prefs.lastSeenVersion = BuildConfig.VERSION_NAME
    }


    // The pages, with Material 3 expressive motion and predictive back (app-common): the back gesture shrinks the
    // page over the one it goes back to.
    // The pages leave room at the bottom for the dock (app-common), which floats over them.
    CompositionLocalProvider(LocalDockInset provides dockInset()) {
        PredictiveBackPages(
            current = stack.lastOrNull(),
            previous = stack.getOrNull(stack.size - 2),
            canGoBack = stack.isNotEmpty(),
            backwards = popping,
            onBack = { pop() },
        ) { page ->
            Box(Modifier.fillMaxSize()) {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    saved.SaveableStateProvider(page?.key() ?: "contacts") {
                    when (page) {
                        null -> ContactsScreen({ open(it) })
                        is Page.Contact -> ContactScreen(page.id, { pop() }, { open(it) })
                        Page.Fill -> FillScreen({ pop() })
                        is Page.Find -> FindOnlineScreen(page.contactId, { pop() })
                        Page.Settings -> SettingsScreen({ pop() }, { open(it) })
                        Page.Restore -> RestoreScreen({ pop() })
                        Page.Look -> LookScreen({ pop() })
                        Page.Pictures -> PicturesScreen({ pop() })
                        Page.Backups -> BackupsScreen({ pop() }, { open(it) })
                        Page.About -> AboutScreen({ pop() }, { open(it) })
                        Page.Changelog -> ChangelogScreen({ pop() })
                        Page.Features -> FeaturesScreen({ pop() })
                        Page.Updates -> UpdatesScreen({ pop() })
                        Page.Localization -> LocalizationScreen({ pop() })
                    }
                    }
                }
            }
        }
    }
    // app-common's dock, the same in every app: Contacts on the left, Settings on the right. It shows on the first page
    // and on Settings; the pages opened from them have a back arrow instead.
    val onSettings = stack.lastOrNull() == Page.Settings
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = stack.isEmpty() || onSettings,
            enter = slideInVertically(spatialSpring()) { it } + fadeIn(effectsSpring()),
            exit = slideOutVertically(spatialSpring()) { it } + fadeOut(effectsSpring()),
        ) {
            AppDock(
                home = DockTab("Contacts", R.drawable.ic_contacts),
                settings = DockTab("Settings", R.drawable.ic_settings),
                selected = if (onSettings) 1 else 0,
                onSelect = { i ->
                    if (i == 0) while (stack.isNotEmpty()) pop()
                    else if (!onSettings) { while (stack.isNotEmpty()) pop(); open(Page.Settings) }
                },
            )
        }
    }

    whatsNew?.let { WhatsNewSheet(it) { whatsNew = null } }
    // A newer version slides up on the contacts list, once per session, never over What's new.
    UpdateSheet(onHome = stack.isEmpty() && whatsNew == null)
}
