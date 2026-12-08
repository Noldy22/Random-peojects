package com.nolx.launcher.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject

class SettingsRepository(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("nolx_settings", Context.MODE_PRIVATE)
    private val usagePrefs: SharedPreferences = context.getSharedPreferences("nolx_usage", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<LauncherSettings> = _settings.asStateFlow()

    private val _usage = MutableStateFlow(loadUsage())
    val usage: StateFlow<Map<String, Int>> = _usage.asStateFlow()

    val current: LauncherSettings get() = _settings.value

    private fun load(): LauncherSettings {
        val raw = prefs.getString(KEY, null) ?: return LauncherSettings()
        return decode(raw) ?: LauncherSettings()
    }

    fun update(transform: (LauncherSettings) -> LauncherSettings) {
        _settings.update { old ->
            val new = try { transform(old) } catch (_: Exception) { old }
            if (new != old) save(new)
            new
        }
    }

    private fun save(s: LauncherSettings) {
        try {
            prefs.edit().putString(KEY, json.encodeToString(LauncherSettings.serializer(), s)).apply()
        } catch (_: Exception) {
        }
    }

    fun exportJson(): String = json.encodeToString(LauncherSettings.serializer(), current)

    /** Returns true if the backup could be read. */
    fun importJson(raw: String): Boolean {
        val s = decode(raw) ?: return false
        _settings.value = s
        save(s)
        return true
    }

    fun resetToDefaults() {
        backupCurrent()
        val fresh = LauncherSettings(onboarded = true)
        _settings.value = fresh
        save(fresh)
    }

    /** Keeps a copy of the current settings (used before a reset or after repeated crashes). */
    fun backupCurrent() {
        prefs.getString(KEY, null)?.let { prefs.edit().putString(KEY_BACKUP, it).apply() }
    }

    fun hasBackup(): Boolean = prefs.contains(KEY_BACKUP)

    fun restoreBackup(): Boolean {
        val raw = prefs.getString(KEY_BACKUP, null) ?: return false
        return importJson(raw)
    }

    // ---- Usage counts (for "most used" sorting and suggestions) ----

    private fun loadUsage(): Map<String, Int> = try {
        usagePrefs.all.mapNotNull { (k, v) -> (v as? Int)?.let { k to it } }.toMap()
    } catch (_: Exception) {
        emptyMap()
    }

    fun recordLaunch(appKey: String) {
        val count = (_usage.value[appKey] ?: 0) + 1
        _usage.value = _usage.value + (appKey to count)
        usagePrefs.edit().putInt(appKey, count).apply()
    }

    companion object {
        private const val KEY = "settings_json"
        private const val KEY_BACKUP = "settings_backup_json"

        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            encodeDefaults = true
            isLenient = true
            explicitNulls = false
        }

        fun decode(raw: String): LauncherSettings? = try {
            val s = json.decodeFromString(LauncherSettings.serializer(), raw)
            // Settings saved by v1.6 or older have no phoneGridMigrated key yet.
            val obj = json.parseToJsonElement(raw).jsonObject
            val legacy = !obj.containsKey("phoneGridMigrated")
            // Saved by v1.7 or older: the iPhone and Galaxy styles get their own control panel once.
            val noPanelYet = (obj["overlays"] as? kotlinx.serialization.json.JsonObject)?.containsKey("controlPanel") != true
            var out = if (legacy) s.copy(phoneGridMigrated = false) else s
            if (noPanelYet) out = out.copy(overlays = out.overlays.copy(controlPanel = when (out.styleId) {
                "island" -> "ios"; "oneui" -> "oneui"; else -> out.overlays.controlPanel
            }))
            out.sanitized()
        } catch (_: Exception) {
            null
        }
    }
}

/** Clamp numbers into safe ranges so a bad value can never break layout. */
fun LauncherSettings.sanitized(): LauncherSettings = copy(
    wallpaperDim = wallpaperDim.coerceIn(0f, 1f),
    uiScale = uiScale.coerceIn(0.7f, 1.4f),
    iconSize = iconSize.coerceIn(32, 80),
    homePaddingDp = homePaddingDp.coerceIn(0, 48),
    drawer = drawer.copy(
        columns = drawer.columns.coerceIn(3, 7),
        rows = drawer.rows.coerceIn(3, 9),
        backgroundAlpha = drawer.backgroundAlpha.coerceIn(0f, 1f),
    ),
    overlays = overlays.copy(
        panelY = overlays.panelY.coerceIn(0.05f, 0.85f),
        controlPanel = overlays.controlPanel.takeIf { it in ControlPanelStyles.ids } ?: "",
    ),
    phoneGrid = (if (!phoneGridMigrated) {
        // v1.6 and older: the iPhone and Galaxy styles had no measured grid yet.
        when (styleId) { "island" -> "iphone"; "oneui" -> "galaxy"; else -> phoneGrid }
    } else phoneGrid).takeIf { PhoneGrids.of(it) != null } ?: "",
    iconShape = if (!phoneGridMigrated && iconShape == "squircle") {
        when (styleId) { "island" -> "ios"; "oneui" -> "oneui"; else -> iconShape }
    } else iconShape,
    phoneGridMigrated = true,
    pages = pages.copy(
        appPages = pages.appPages.coerceIn(0, 8),
        columns = pages.columns.coerceIn(3, 6),
        rows = pages.rows.coerceIn(3, 8),
    ),
    homeBlocks = migrateIphoneGap().map { it.clamped() }.distinctBy { it.id },
    todayBlocks = todayBlocks.map { it.clamped() }.distinctBy { it.id }.filter { b -> homeBlocks.none { it.id == b.id } },
)

/** v1.6 and older: the iPhone widgets now take two full icon rows themselves, so the gap under them goes. */
private fun LauncherSettings.migrateIphoneGap(): List<HomeBlock> =
    if (phoneGridMigrated || styleId != "island") homeBlocks
    else homeBlocks.mapIndexed { i, b ->
        val prev = homeBlocks.getOrNull(i - 1)
        if (b.type == BlockType.SPACER && b.heightDp == 18 && prev?.type == BlockType.CLOCK && prev.style == "pair") b.copy(heightDp = 0) else b
    }

private fun HomeBlock.clamped() = copy(
    columns = columns.coerceIn(1, 7),
    rows = rows.coerceIn(1, 8),
    scale = scale.coerceIn(0.5f, 2.5f),
    heightDp = heightDp.coerceIn(0, 600),
)
