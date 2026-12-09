package io.github.stephenjoy98.mycopi.data

import android.content.Context
import android.content.SharedPreferences
import io.github.stephenjoy98.mycopi.engine.Letters
import io.github.stephenjoy98.mycopi.engine.Micopi6
import io.github.stephenjoy98.mycopi.engine.PictureOptions
import io.github.stephenjoy98.mycopi.engine.Style
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONObject

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Which releases the updater offers: every build, stable ones, or stable ones with new features only. */
enum class UpdateFrequency { BETA, STABLE, STABLE_FEATURES }

/** What Mycopi remembers about a picture it set: which version and options, and the photo it became. */
data class MadePicture(
    val version: Int,
    val style: Style,
    val letters: Letters,
    /** The styles a [Style.MIX] picked from when it was made. */
    val mix: Set<Style>,
    /** The contact's PHOTO_FILE_ID (or PHOTO_ID) right after setting it; if it changes, someone replaced it. */
    val photoKey: Long,
    val time: Long,
)

/** App settings as StateFlows, saved in SharedPreferences. Call [init] once from the Application. */
object Prefs {
    private lateinit var prefs: SharedPreferences

    private val _theme = MutableStateFlow(ThemeMode.SYSTEM)
    val theme: StateFlow<ThemeMode> = _theme
    private val _dynamicColor = MutableStateFlow(false)
    val dynamicColor: StateFlow<Boolean> = _dynamicColor
    private val _expressive = MutableStateFlow(true)
    val expressive: StateFlow<Boolean> = _expressive
    private val _style = MutableStateFlow(Style.AUTO)
    val style: StateFlow<Style> = _style
    private val _letters = MutableStateFlow(Letters.FIRST)
    val letters: StateFlow<Letters> = _letters
    private val _mix = MutableStateFlow(Micopi6.ORDER.toSet())
    val mix: StateFlow<Set<Style>> = _mix
    private val _size = MutableStateFlow(1080)
    val size: StateFlow<Int> = _size
    private val _backups = MutableStateFlow(true)
    val backups: StateFlow<Boolean> = _backups
    private val _made = MutableStateFlow<Map<Long, MadePicture>>(emptyMap())
    val made: StateFlow<Map<Long, MadePicture>> = _made

    // Updates (see update/Updater): off by default, as in heat-map; the sheet offers each new version instead.
    private val _autoUpdate = MutableStateFlow(false)
    val autoUpdate: StateFlow<Boolean> = _autoUpdate
    private val _updateWifiOnly = MutableStateFlow(true)
    val updateWifiOnly: StateFlow<Boolean> = _updateWifiOnly
    private val _updateFrequency = MutableStateFlow(UpdateFrequency.STABLE)
    val updateFrequency: StateFlow<UpdateFrequency> = _updateFrequency

    /** Picture sizes offered in Settings. */
    val SIZES = listOf(720, 1080, 1440)

    fun init(context: Context) {
        prefs = context.getSharedPreferences("mycopi", Context.MODE_PRIVATE)
        _theme.value = enumOr(prefs.getString("theme", null), ThemeMode.SYSTEM)
        _dynamicColor.value = prefs.getBoolean("dynamic_color", false)
        _expressive.value = prefs.getBoolean("expressive", true)
        _style.value = enumOr(prefs.getString("style", null), Style.AUTO)
        // 1.2.0 replaced the "Show the first letter" switch: on means First, off means None.
        _letters.value = enumOr(prefs.getString("letters", null), if (prefs.getBoolean("show_letter", true)) Letters.FIRST else Letters.NONE)
        _mix.value = readMix(prefs.getString("style_mix", null))
        _size.value = prefs.getInt("size", 1080).takeIf { it in SIZES } ?: 1080
        _backups.value = prefs.getBoolean("backups", true)
        _made.value = readMade(prefs.getString("made", null))
        _autoUpdate.value = prefs.getBoolean("auto_update", false)
        _updateWifiOnly.value = prefs.getBoolean("update_wifi_only", true)
        _updateFrequency.value = enumOr(prefs.getString("update_frequency", null), UpdateFrequency.STABLE)
    }

    private inline fun <reified E : Enum<E>> enumOr(name: String?, fallback: E): E =
        enumValues<E>().firstOrNull { it.name == name } ?: fallback

    fun setTheme(v: ThemeMode) { _theme.value = v; prefs.edit().putString("theme", v.name).apply() }
    fun setDynamicColor(v: Boolean) { _dynamicColor.value = v; prefs.edit().putBoolean("dynamic_color", v).apply() }
    fun setExpressive(v: Boolean) { _expressive.value = v; prefs.edit().putBoolean("expressive", v).apply() }
    fun setStyle(v: Style) { _style.value = v; prefs.edit().putString("style", v.name).apply() }
    fun setLetters(v: Letters) { _letters.value = v; prefs.edit().putString("letters", v.name).apply() }
    fun setMix(v: Set<Style>) {
        val clean = Micopi6.ORDER.filter { it in v }.toSet()
        if (clean.isEmpty()) return
        _mix.value = clean
        prefs.edit().putString("style_mix", clean.joinToString(",") { it.name }).apply()
    }

    private fun readMix(text: String?): Set<Style> =
        text?.split(",")?.mapNotNull { n -> Micopi6.ORDER.firstOrNull { it.name == n } }?.toSet()?.ifEmpty { null } ?: Micopi6.ORDER.toSet()
    fun setSize(v: Int) { _size.value = v; prefs.edit().putInt("size", v).apply() }
    fun setBackups(v: Boolean) { _backups.value = v; prefs.edit().putBoolean("backups", v).apply() }
    fun setAutoUpdate(v: Boolean) { _autoUpdate.value = v; prefs.edit().putBoolean("auto_update", v).apply() }
    fun setUpdateWifiOnly(v: Boolean) { _updateWifiOnly.value = v; prefs.edit().putBoolean("update_wifi_only", v).apply() }
    fun setUpdateFrequency(v: UpdateFrequency) { _updateFrequency.value = v; prefs.edit().putString("update_frequency", v.name).apply() }

    /** The release (label + build) last announced in a notification, so each is announced once. */
    var lastUpdateNotified: String?
        get() = prefs.getString("update_notified", null)
        set(v) { prefs.edit().putString("update_notified", v).apply() }

    /** Default options for new pictures. */
    fun pictureOptions() = PictureOptions(style.value, letters.value, size.value, mix.value)

    // "What's new": the version the user last saw, and whether this is the first run.
    var lastSeenVersion: String?
        get() = prefs.getString("last_seen_version", null)
        set(v) { prefs.edit().putString("last_seen_version", v).apply() }

    @Synchronized
    fun setMade(contactId: Long, picture: MadePicture?) {
        val next = _made.value.toMutableMap()
        if (picture == null) next.remove(contactId) else next[contactId] = picture
        _made.value = next
        prefs.edit().putString("made", writeMade(next)).apply()
    }

    private fun readMade(json: String?): Map<Long, MadePicture> {
        if (json.isNullOrEmpty()) return emptyMap()
        return runCatching {
            val o = JSONObject(json)
            o.keys().asSequence().associate { key ->
                val p = o.getJSONObject(key)
                key.toLong() to MadePicture(
                    version = p.optInt("v"),
                    style = enumOr(p.optString("s"), Style.AUTO),
                    letters = enumOr(p.optString("lt").ifEmpty { null }, if (p.optBoolean("l", true)) Letters.FIRST else Letters.NONE),
                    mix = readMix(p.optString("m").ifEmpty { null }),
                    photoKey = p.optLong("p", -1),
                    time = p.optLong("t"),
                )
            }
        }.getOrDefault(emptyMap())
    }

    private fun writeMade(map: Map<Long, MadePicture>): String {
        val o = JSONObject()
        for ((id, p) in map) {
            o.put(id.toString(), JSONObject().put("v", p.version).put("s", p.style.name).put("l", p.letters != Letters.NONE).put("lt", p.letters.name)
                .put("m", p.mix.joinToString(",") { it.name })
                .put("p", p.photoKey).put("t", p.time))
        }
        return o.toString()
    }
}
