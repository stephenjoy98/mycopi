package io.github.stephenjoy98.mycopi.ui

import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.stephenjoy98.mycopi.BuildConfig
import io.github.stephenjoy98.mycopi.R
import io.github.stephenjoy98.mycopi.data.Changelog
import io.github.stephenjoy98.mycopi.data.Release
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Everything Mycopi currently does. Keep this in step with every release (see CLAUDE.md). */
private val FEATURES = listOf(
    R.drawable.ic_contacts to "Lists your contacts, with the ones that have no picture first",
    R.drawable.ic_auto_awesome to "Makes a picture from each contact's name, phone number, e-mail and birthday, the same picture Micopi would",
    R.drawable.ic_chevron_right to "\"Another one\" steps through endless variations; Micopi 4's Shapes and Pixels and Micopi 6's Material collage, Explosive beams and Gallery tiles: one style, a mix, or Auto (with previews)",
    R.drawable.ic_text_fields to "No letter, the first letter, or initials (up to three)",
    R.drawable.ic_account_circle to "Shows each contact's current picture, and sets the new one as the contact picture in every account the contact is saved in",
    R.drawable.ic_auto_awesome to "Fills in pictures in the background: contacts without one, a redo of Mycopi's pictures, contacts you pick, or everyone",
    R.drawable.ic_image_search to "Finds a picture online: Google Images in the app, long-press a picture, fit it to the circle and set it",
    R.drawable.ic_backup to "Backs up photos before replacing them and puts them back, takes Mycopi's pictures off again, deletes backups, or removes every picture (backed up first)",
    R.drawable.ic_download to "Saves or shares any picture",
    R.drawable.ic_palette to "Light and dark themes, colours from your wallpaper, and Material expressive",
    R.drawable.ic_system_update to "Updates itself from GitHub releases: stable, new features only, or beta, by hand or automatically",
)

private fun Release.dateLabel(): String? =
    date?.let { runCatching { LocalDate.parse(it).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) }.getOrDefault(it) }

@Composable
fun AboutScreen(onBack: () -> Unit, open: (Page) -> Unit) {
    val context = LocalContext.current
    fun browse(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    PageScaffold("About", onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // painterResource can't draw adaptive icons, so the launcher icon's two layers are drawn here.
                androidx.compose.foundation.layout.Box(
                    Modifier.size(64.dp).clip(RoundedCornerShape(18.dp))
                        .then(Modifier.background(androidx.compose.ui.res.colorResource(R.color.icon_background))),
                ) {
                    Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(64.dp))
                }
                Column(Modifier.padding(start = 16.dp)) {
                    Text("Mycopi", style = MaterialTheme.typography.headlineSmall)
                    val channel = when (BuildConfig.CHANNEL) {
                        "beta" -> " · beta ${BuildConfig.BUILD_NUMBER}"
                        "dev" -> " · development build"
                        else -> ""
                    }
                    Text("Version ${BuildConfig.VERSION_NAME}$channel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Card {
                Text("What it does", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 8.dp))
                FEATURES.forEach { (icon, text) ->
                    Row(Modifier.padding(vertical = 6.dp)) {
                        MaterialIcon(icon, null, Modifier.size(20.dp), MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 14.dp))
                    }
                }
            }
            Card {
                Text("Based on Micopi", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Mycopi's pictures come from Micopi by Easy Target (2014), whose drawing rules and textures are used " +
                        "under the Apache License 2.0. Thank you!",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            Card(padding = 0.dp) {
                LinkRow(R.drawable.ic_history, "Changelog", "Everything that changed, version by version") { open(Page.Changelog) }
                LinkRow(R.drawable.ic_code, "Micopi source", "github.com/easytarget2000/micopi_android") {
                    browse("https://github.com/easytarget2000/micopi_android")
                }
                LinkRow(R.drawable.ic_description, "Licence", "GNU GPL 3.0 or later. Icons: Material Icons (Apache 2.0)") {
                    browse("https://www.gnu.org/licenses/gpl-3.0.html")
                }
            }
            Text(
                "Made in Canada by stephenjoy98. Your contacts never leave your phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 16.dp),
            )
        }
    }
}

@Composable
private fun Card(padding: androidx.compose.ui.unit.Dp = 16.dp, content: @Composable () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(padding)) { content() }
    }
}

@Composable
private fun LinkRow(@DrawableRes icon: Int, title: String, subtitle: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        MaterialIcon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.padding(start = 16.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ChangelogScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val releases = remember { Changelog.load(context) }
    PageScaffold("Changelog", onBack) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 16.dp),
        ) {
            releases.forEach { ReleaseNotes(it) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ReleaseNotes(release: Release) {
    Text(
        "Version ${release.version}" + (release.dateLabel()?.let { " · $it" } ?: ""),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
    )
    release.sections.forEach { section ->
        Text(section.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
        section.items.forEach { item ->
            Row(Modifier.padding(vertical = 3.dp)) {
                Text("•", modifier = Modifier.padding(end = 10.dp))
                Text(item, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** "What's new" after an update, as a sheet sliding up from the bottom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewSheet(releases: List<Release>, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 24.dp).verticalScroll(rememberScrollState())) {
            Text("What's new", style = MaterialTheme.typography.headlineSmall)
            releases.forEach { ReleaseNotes(it) }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)) { Text("Got it") }
        }
    }
}
