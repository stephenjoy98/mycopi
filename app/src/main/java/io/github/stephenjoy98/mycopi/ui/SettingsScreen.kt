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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Checkbox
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.produceState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import io.github.stephenjoy98.mycopi.engine.Letters
import io.github.stephenjoy98.mycopi.engine.Micopi6
import io.github.stephenjoy98.mycopi.engine.PictureFactory
import io.github.stephenjoy98.mycopi.engine.PictureOptions
import io.github.stephenjoy98.mycopi.engine.Seed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val Style.label: String
    get() = when (this) {
        Style.AUTO -> "Auto (shapes or pixels, per contact)"
        Style.SHAPES -> "Shapes"
        Style.PIXELS -> "Pixels"
        Style.MATERIAL -> "Material collage"
        Style.BEAMS -> "Explosive beams"
        Style.TILES -> "Gallery tiles"
        Style.MIX -> "Mix"
    }

/** Short name for buttons where space is tight. */
val Style.shortLabel: String
    get() = when (this) {
        Style.MATERIAL -> "Material"
        Style.BEAMS -> "Beams"
        Style.TILES -> "Tiles"
        else -> label.substringBefore(" (")
    }

val Letters.label: String
    get() = when (this) {
        Letters.NONE -> "None"
        Letters.FIRST -> "First letter"
        Letters.INITIALS -> "Initials"
    }

@Composable
fun SettingsScreen(onBack: () -> Unit, open: (Page) -> Unit) {
    val theme by Prefs.theme.collectAsStateWithLifecycle()
    val dynamic by Prefs.dynamicColor.collectAsStateWithLifecycle()
    val expressive by Prefs.expressive.collectAsStateWithLifecycle()
    val style by Prefs.style.collectAsStateWithLifecycle()
    val letters by Prefs.letters.collectAsStateWithLifecycle()
    val mix by Prefs.mix.collectAsStateWithLifecycle()
    var pickLetters by remember { mutableStateOf(false) }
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
            SettingRow(
                R.drawable.ic_category, "Style",
                if (style == Style.MIX) "Mix: " + mix.joinToString(", ") { it.shortLabel } else style.label,
                onClick = { pickStyle = true },
            )
            SettingRow(R.drawable.ic_text_fields, "Letters", letters.label, onClick = { pickLetters = true })
            SettingRow(R.drawable.ic_photo_size_select_large, "Picture size", "$size × $size", onClick = { pickSize = true })

            SectionHeader("Backups")
            SettingRow(
                R.drawable.ic_backup, "Back up photos before replacing", "Kept in Pictures/Mycopi/Backups",
                checked = backups, onChecked = Prefs::setBackups,
            )
            SettingRow(R.drawable.ic_restore, "Restore", "Put old photos back or take Mycopi's pictures off", onClick = { open(Page.Restore) })

            SectionHeader("App")
            SettingRow(R.drawable.ic_system_update, "Updates", updateStatus(), dot = updateWaiting(), onClick = { open(Page.Updates) })
            SettingRow(
                R.drawable.ic_info, "About Mycopi", "Version ${BuildConfig.VERSION_NAME} · based on Micopi",
                onClick = { open(Page.About) },
            )
        }
    }

    if (pickStyle) {
        StyleDialog(style, mix, letters) { pickStyle = false }
    }
    if (pickLetters) {
        ChoiceDialog("Letters", Letters.entries.toList(), letters, {
            when (it) {
                Letters.NONE -> "None"
                Letters.FIRST -> "First letter"
                Letters.INITIALS -> "Initials (up to three)"
            }
        }, onPick = { Prefs.setLetters(it); pickLetters = false }) { pickLetters = false }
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

/** Sample contacts for the Style previews. */
private val SAMPLES = listOf("Alex Morgan", "Chris O'Neil", "Priya Shah", "Jordan Lee")

/**
 * The version of sample [i] to show, chosen so that Auto shows a mix: samples 0 and 2 drawn as shapes, 1 and 3 as
 * pixels (Auto decides from the picture's MD5, like Micopi did).
 */
private fun sampleVersion(i: Int): Int {
    val seed = Seed(SAMPLES[i], null, Seed.NO_PHONE, null)
    val wantPixels = i % 2 == 1
    return (0 until 200).firstOrNull { (seed.md5(it)[3].code % 4 == 1) == wantPixels } ?: 0
}

private val STYLE_TEXT = mapOf(
    Style.SHAPES to "Overlapping plates and circles with a soft texture",
    Style.PIXELS to "A blocky, mirrored mosaic, like an old game sprite",
    Style.MATERIAL to "Layered paper-like shapes with soft shadows",
    Style.BEAMS to "Bright square outlines bursting from a corner",
    Style.TILES to "A grid of coloured, textured tiles",
)

private enum class StyleMode(val label: String) { ONE("One style"), MIX("Mix"), AUTO("Auto") }

/**
 * Choose how new pictures are drawn: one style for everyone (radio buttons), a mix where each contact gets one of
 * the ticked styles (checkboxes), or Auto (Shapes or Pixels, as before). Four sample contacts show each choice.
 */
@Composable
private fun StyleDialog(current: Style, currentMix: Set<Style>, letters: Letters, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var mode by remember {
        mutableStateOf(when (current) { Style.AUTO -> StyleMode.AUTO; Style.MIX -> StyleMode.MIX; else -> StyleMode.ONE })
    }
    var ticked by remember { mutableStateOf(currentMix) }
    fun samples(options: PictureOptions) = SAMPLES.indices.mapNotNull { i ->
        PictureFactory.make(context, Seed(SAMPLES[i], null, Seed.NO_PHONE, null), sampleVersion(i), options)?.asImageBitmap()
    }
    val previews by produceState<Map<Style, List<ImageBitmap>>>(emptyMap(), letters) {
        value = withContext(Dispatchers.Default) {
            (Micopi6.ORDER + Style.AUTO).associateWith { st -> samples(PictureOptions(st, letters, 168)) }
        }
    }
    val mixPreview by produceState<List<ImageBitmap>?>(null, letters, ticked) {
        value = null
        value = withContext(Dispatchers.Default) { samples(PictureOptions(Style.MIX, letters, 168, ticked)) }
    }

    @Composable
    fun SampleRow(images: List<ImageBitmap>?, size: Int = 48) {
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SAMPLES.indices.forEach { i ->
                val img = images?.getOrNull(i)
                if (img != null) {
                    Image(img, SAMPLES[i], Modifier.size(size.dp).clip(CircleShape))
                } else {
                    Box(Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest))
                }
            }
        }
    }

    WideAlertDialog(
        onDismiss = onDismiss,
        title = "Style",
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("How new pictures are drawn", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 12.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                    StyleMode.entries.forEachIndexed { i, m ->
                        SegmentedButton(
                            selected = mode == m,
                            onClick = {
                                mode = m
                                // Auto has nothing more to choose, so picking it applies it.
                                if (m == StyleMode.AUTO) Prefs.setStyle(Style.AUTO)
                            },
                            shape = SegmentedButtonDefaults.itemShape(i, StyleMode.entries.size),
                        ) { Text(m.label) }
                    }
                }
                when (mode) {
                    StyleMode.AUTO -> {
                        Text(
                            "Like before: each contact gets Shapes or Pixels, picked from their name.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        SampleRow(previews[Style.AUTO], 64)
                    }
                    else -> {
                        Micopi6.ORDER.forEach { st ->
                            val one = mode == StyleMode.ONE
                            val selected = if (one) st == current else st in ticked
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(MaterialTheme.shapes.large)
                                    .background(if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
                                    .then(
                                        if (one) Modifier.selectable(selected, onClick = { Prefs.setStyle(st); onDismiss() }, role = Role.RadioButton)
                                        else Modifier.toggleable(selected, role = Role.Checkbox, onValueChange = { on ->
                                            val next = if (on) ticked + st else ticked - st
                                            if (next.isNotEmpty()) ticked = next
                                        }),
                                    )
                                    .padding(12.dp),
                            ) {
                                if (one) RadioButton(selected = selected, onClick = null) else Checkbox(checked = selected, onCheckedChange = null)
                                Column(Modifier.padding(start = 12.dp)) {
                                    Text(st.label, style = MaterialTheme.typography.bodyLarge)
                                    Text(STYLE_TEXT.getValue(st), style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    SampleRow(previews[st])
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                        if (mode == StyleMode.MIX) {
                            Text(
                                "Each contact gets one of the ticked styles:",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(top = 12.dp),
                            )
                            SampleRow(mixPreview)
                        }
                    }
                }
            }
        },
        confirm = {
            if (mode == StyleMode.MIX) {
                TextButton(onClick = { Prefs.setMix(ticked); Prefs.setStyle(Style.MIX); onDismiss() }) { Text("Done") }
            } else {
                TextButton(onClick = onDismiss) { Text(if (mode == StyleMode.AUTO) "Done" else "Cancel") }
            }
        },
        dismiss = if (mode == StyleMode.MIX) ({ TextButton(onClick = onDismiss) { Text("Cancel") } }) else null,
    )
}
