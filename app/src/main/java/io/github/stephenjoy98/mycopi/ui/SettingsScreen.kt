package io.github.stephenjoy98.mycopi.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.stephenjoy98.mycopi.BuildConfig
import io.github.stephenjoy98.mycopi.R
import io.github.stephenjoy98.mycopi.data.Prefs
import io.github.stephenjoy98.mycopi.data.ThemeMode
import io.github.stephenjoy98.mycopi.engine.Style

val Style.label: String
    get() = when (this) {
        Style.AUTO -> "Auto (shapes or pixels, per contact)"
        Style.SHAPES -> "Shapes"
        Style.PIXELS -> "Pixels"
    }

@Composable
fun SettingsScreen(onBack: () -> Unit, open: (Page) -> Unit) {
    val theme by Prefs.theme.collectAsStateWithLifecycle()
    val dynamic by Prefs.dynamicColor.collectAsStateWithLifecycle()
    val expressive by Prefs.expressive.collectAsStateWithLifecycle()
    val style by Prefs.style.collectAsStateWithLifecycle()
    val showLetter by Prefs.showLetter.collectAsStateWithLifecycle()
    val size by Prefs.size.collectAsStateWithLifecycle()
    val backups by Prefs.backups.collectAsStateWithLifecycle()
    var pickStyle by remember { mutableStateOf(false) }
    var pickSize by remember { mutableStateOf(false) }

    PageScaffold("Settings", onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            SectionHeader("Look")
            SettingRow(R.drawable.ic_dark_mode, "Theme")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 56.dp, end = 16.dp, bottom = 8.dp)) {
                val modes = listOf(ThemeMode.SYSTEM to "System", ThemeMode.LIGHT to "Light", ThemeMode.DARK to "Dark")
                modes.forEachIndexed { i, (mode, label) ->
                    SegmentedButton(
                        selected = theme == mode,
                        onClick = { Prefs.setTheme(mode) },
                        shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                    ) { Text(label) }
                }
            }
            SettingRow(
                R.drawable.ic_palette, "Colours from wallpaper",
                if (dynamicColorSupported) "Match your phone's colours" else "Needs Android 12 or later",
                checked = dynamic && dynamicColorSupported,
                enabled = dynamicColorSupported,
                onChecked = Prefs::setDynamicColor,
            )
            SettingRow(
                R.drawable.ic_auto_awesome, "Material expressive", "Rounder shapes and springier motion",
                checked = expressive, onChecked = Prefs::setExpressive,
            )

            SectionHeader("Pictures")
            SettingRow(R.drawable.ic_category, "Style", style.label, onClick = { pickStyle = true })
            SettingRow(R.drawable.ic_text_fields, "Show the first letter", checked = showLetter, onChecked = Prefs::setShowLetter)
            SettingRow(R.drawable.ic_photo_size_select_large, "Picture size", "$size × $size", onClick = { pickSize = true })

            SectionHeader("Backups")
            SettingRow(
                R.drawable.ic_backup, "Back up photos before replacing", "Kept in Pictures/Mycopi/Backups",
                checked = backups, onChecked = Prefs::setBackups,
            )
            SettingRow(R.drawable.ic_restore, "Restore a backed-up photo", onClick = { open(Page.Restore) })

            SectionHeader("App")
            SettingRow(R.drawable.ic_system_update, "Updates", updateStatus(), dot = updateWaiting(), onClick = { open(Page.Updates) })
            SettingRow(
                R.drawable.ic_info, "About Mycopi", "Version ${BuildConfig.VERSION_NAME} · based on Micopi",
                onClick = { open(Page.About) },
            )
        }
    }

    if (pickStyle) {
        ChoiceDialog("Style", Style.entries, style, { it.label }, onPick = { Prefs.setStyle(it); pickStyle = false }) { pickStyle = false }
    }
    if (pickSize) {
        ChoiceDialog("Picture size", Prefs.SIZES, size, { "$it × $it" + if (it == 1080) " (recommended)" else "" },
            onPick = { Prefs.setSize(it); pickSize = false }) { pickSize = false }
    }
}

@Composable
private fun <T> ChoiceDialog(title: String, options: List<T>, current: T, label: (T) -> String, onPick: (T) -> Unit, onDismiss: () -> Unit) {
    WideAlertDialog(
        onDismiss = onDismiss,
        title = title,
        text = {
            Column {
                options.forEach { option ->
                    Row(
                        Modifier.fillMaxWidth().selectable(option == current, onClick = { onPick(option) }, role = Role.RadioButton)
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == current, onClick = null)
                        Text(label(option), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp))
                    }
                }
            }
        },
        confirm = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** A settings row: icon, title, optional subtitle, and a switch or a click. */
@Composable
fun SettingRow(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String? = null,
    checked: Boolean? = null,
    enabled: Boolean = true,
    onChecked: (Boolean) -> Unit = {},
    onClick: (() -> Unit)? = null,
    dot: Boolean = false,
) {
    val click: (() -> Unit)? = when {
        !enabled -> null
        checked != null -> ({ onChecked(!checked) })
        else -> onClick
    }
    Row(
        Modifier.fillMaxWidth().let { if (click != null) it.clickable(onClick = click) else it }
            .padding(horizontal = 16.dp, vertical = if (subtitle == null) 14.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MaterialIcon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (dot) Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.error, CircleShape))
        if (checked != null) Switch(checked = checked, onCheckedChange = onChecked, enabled = enabled)
    }
}
