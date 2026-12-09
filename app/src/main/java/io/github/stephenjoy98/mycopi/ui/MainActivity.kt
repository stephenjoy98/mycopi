package io.github.stephenjoy98.mycopi.ui

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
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
import io.github.stephenjoy98.mycopi.data.Changelog
import io.github.stephenjoy98.mycopi.data.Prefs
import io.github.stephenjoy98.mycopi.data.Release
import kotlinx.coroutines.CancellationException

/** The pages above the contacts list. */
sealed interface Page {
    data class Contact(val id: Long) : Page
    data object Fill : Page
    data object Settings : Page
    data object Restore : Page
    data object About : Page
    data object Changelog : Page

    fun key(): String = when (this) {
        is Contact -> "contact:$id"
        Fill -> "fill"
        Settings -> "settings"
        Restore -> "restore"
        About -> "about"
        Changelog -> "changelog"
    }

    companion object {
        fun fromKey(key: String): Page? = when {
            key.startsWith("contact:") -> key.removePrefix("contact:").toLongOrNull()?.let(::Contact)
            key == "fill" -> Fill
            key == "settings" -> Settings
            key == "restore" -> Restore
            key == "about" -> About
            key == "changelog" -> Changelog
            else -> null
        }
    }
}

class MainActivity : ComponentActivity() {
    private val requested = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) requested.value = intent?.getStringExtra(EXTRA_OPEN)
        setContent {
            MycopiTheme {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    App(requested.value) { requested.value = null }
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
    }

    companion object {
        const val EXTRA_OPEN = "open"
        const val OPEN_FILL = "fill"

        /** A tap target for notifications; each page gets its own request code so their intents stay distinct. */
        fun openIntent(context: Context, page: String): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
                .setAction("open.$page")
                .putExtra(EXTRA_OPEN, page)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            return PendingIntent.getActivity(context, page.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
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
    var backProgress by remember { mutableFloatStateOf(0f) }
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
        if (requested == MainActivity.OPEN_FILL) {
            stack.toList().forEach { saved.removeState(it.key()) }
            stack.clear()
            open(Page.Fill)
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

    // Predictive back: the page shrinks a little with the gesture, then goes.
    PredictiveBackHandler(enabled = stack.isNotEmpty()) { progress ->
        try {
            progress.collect { backProgress = it.progress }
            backProgress = 0f
            pop()
        } catch (e: CancellationException) {
            backProgress = 0f
            throw e
        }
    }

    AnimatedContent(
        targetState = stack.lastOrNull(),
        transitionSpec = {
            val dir = if (popping) -1 else 1
            (slideInHorizontally(tween(300)) { dir * it / 5 } + fadeIn(tween(300)))
                .togetherWith(slideOutHorizontally(tween(300)) { -dir * it / 5 } + fadeOut(tween(200)))
        },
        label = "pages",
    ) { page ->
        val scale = if (page != null && page == stack.lastOrNull()) 1f - 0.08f * backProgress else 1f
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0.5f, 0.5f)
            },
        ) {
            Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                saved.SaveableStateProvider(page?.key() ?: "contacts") {
                when (page) {
                    null -> ContactsScreen(::open)
                    is Page.Contact -> ContactScreen(page.id, ::pop, ::open)
                    Page.Fill -> FillScreen(::pop)
                    Page.Settings -> SettingsScreen(::pop, ::open)
                    Page.Restore -> RestoreScreen(::pop)
                    Page.About -> AboutScreen(::pop, ::open)
                    Page.Changelog -> ChangelogScreen(::pop)
                }
                }
            }
        }
    }

    whatsNew?.let { WhatsNewSheet(it) { whatsNew = null } }
}
