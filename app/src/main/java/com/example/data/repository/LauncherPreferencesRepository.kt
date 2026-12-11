package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppCategory
import com.example.data.model.BackdropTheme
import com.example.data.model.LauncherPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.launcherDataStore by preferencesDataStore(name = "lumina_tv_preferences")

class LauncherPreferencesRepository(private val context: Context) {

    private object Keys {
        val PINNED_ORDERED = stringPreferencesKey("pinned_ordered")
        val RECENT_ORDERED = stringPreferencesKey("recent_ordered")
        val HIDDEN_SET = stringSetPreferencesKey("hidden_set")
        val CUSTOM_CATEGORIES = stringPreferencesKey("custom_categories")
        val BACKDROP_ID = stringPreferencesKey("backdrop_id")
        val BACKDROP_DIMMING = floatPreferencesKey("backdrop_dimming")
        val USE_24H_CLOCK = booleanPreferencesKey("use_24h_clock")
        val SHOW_RECENT_ROW = booleanPreferencesKey("show_recent_row")
        val GROUP_BY_CATEGORY = booleanPreferencesKey("group_by_category")
        val SHOW_APP_LABELS = booleanPreferencesKey("show_app_labels")
        val COMPACT_TILES = booleanPreferencesKey("compact_tiles")
        val HAS_INIT_PINS = booleanPreferencesKey("has_init_pins")
    }

    val preferencesFlow: Flow<LauncherPreferences> = context.launcherDataStore.data.map { prefs ->
        LauncherPreferences(
            pinnedPackages = decodeOrderedList(prefs[Keys.PINNED_ORDERED]),
            recentPackages = decodeOrderedList(prefs[Keys.RECENT_ORDERED]),
            hiddenPackages = prefs[Keys.HIDDEN_SET] ?: emptySet(),
            customCategories = decodeCategoryMap(prefs[Keys.CUSTOM_CATEGORIES]),
            selectedBackdrop = BackdropTheme.fromId(prefs[Keys.BACKDROP_ID]),
            backdropDimming = (prefs[Keys.BACKDROP_DIMMING] ?: 0.45f).coerceIn(0.15f, 0.85f),
            use24HourClock = prefs[Keys.USE_24H_CLOCK] ?: false,
            showRecentRow = prefs[Keys.SHOW_RECENT_ROW] ?: true,
            groupByCategory = prefs[Keys.GROUP_BY_CATEGORY] ?: true,
            showAppLabels = prefs[Keys.SHOW_APP_LABELS] ?: true,
            compactTiles = prefs[Keys.COMPACT_TILES] ?: false,
            hasInitializedPins = prefs[Keys.HAS_INIT_PINS] ?: false,
        )
    }

    suspend fun initializeDefaultPinsIfNeeded(defaultPackages: List<String>) {
        context.launcherDataStore.edit { prefs ->
            val initialized = prefs[Keys.HAS_INIT_PINS] ?: false
            if (!initialized) {
                prefs[Keys.PINNED_ORDERED] = encodeOrderedList(defaultPackages)
                prefs[Keys.HAS_INIT_PINS] = true
            }
        }
    }

    suspend fun togglePin(packageName: String) {
        context.launcherDataStore.edit { prefs ->
            val current = decodeOrderedList(prefs[Keys.PINNED_ORDERED]).toMutableList()
            if (current.contains(packageName)) {
                current.remove(packageName)
            } else {
                current.add(packageName)
            }
            prefs[Keys.PINNED_ORDERED] = encodeOrderedList(current)
            prefs[Keys.HAS_INIT_PINS] = true
        }
    }

    suspend fun movePinned(packageName: String, delta: Int) {
        context.launcherDataStore.edit { prefs ->
            val current = decodeOrderedList(prefs[Keys.PINNED_ORDERED]).toMutableList()
            val index = current.indexOf(packageName)
            if (index == -1) return@edit
            val target = (index + delta).coerceIn(0, current.lastIndex)
            if (target != index) {
                current.removeAt(index)
                current.add(target, packageName)
                prefs[Keys.PINNED_ORDERED] = encodeOrderedList(current)
            }
        }
    }

    suspend fun recordLaunch(packageName: String) {
        context.launcherDataStore.edit { prefs ->
            val current = decodeOrderedList(prefs[Keys.RECENT_ORDERED]).toMutableList()
            current.remove(packageName)
            current.add(0, packageName)
            val trimmed = current.take(10)
            prefs[Keys.RECENT_ORDERED] = encodeOrderedList(trimmed)
        }
    }

    suspend fun setHidden(packageName: String, hidden: Boolean) {
        context.launcherDataStore.edit { prefs ->
            val current = (prefs[Keys.HIDDEN_SET] ?: emptySet()).toMutableSet()
            if (hidden) {
                current.add(packageName)
                val pinned = decodeOrderedList(prefs[Keys.PINNED_ORDERED]).toMutableList()
                if (pinned.remove(packageName)) {
                    prefs[Keys.PINNED_ORDERED] = encodeOrderedList(pinned)
                }
            } else {
                current.remove(packageName)
            }
            prefs[Keys.HIDDEN_SET] = current
        }
    }

    suspend fun setAppCategory(packageName: String, category: AppCategory?) {
        context.launcherDataStore.edit { prefs ->
            val current = decodeCategoryMap(prefs[Keys.CUSTOM_CATEGORIES]).toMutableMap()
            if (category == null) {
                current.remove(packageName)
            } else {
                current[packageName] = category
            }
            prefs[Keys.CUSTOM_CATEGORIES] = encodeCategoryMap(current)
        }
    }

    suspend fun setBackdrop(theme: BackdropTheme) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.BACKDROP_ID] = theme.id
        }
    }

    suspend fun setBackdropDimming(dimming: Float) {
        context.launcherDataStore.edit { prefs ->
            prefs[Keys.BACKDROP_DIMMING] = dimming.coerceIn(0.15f, 0.85f)
        }
    }

    suspend fun setUse24HourClock(enabled: Boolean) {
        context.launcherDataStore.edit { prefs -> prefs[Keys.USE_24H_CLOCK] = enabled }
    }

    suspend fun setShowRecentRow(enabled: Boolean) {
        context.launcherDataStore.edit { prefs -> prefs[Keys.SHOW_RECENT_ROW] = enabled }
    }

    suspend fun setGroupByCategory(enabled: Boolean) {
        context.launcherDataStore.edit { prefs -> prefs[Keys.GROUP_BY_CATEGORY] = enabled }
    }

    suspend fun setShowAppLabels(enabled: Boolean) {
        context.launcherDataStore.edit { prefs -> prefs[Keys.SHOW_APP_LABELS] = enabled }
    }

    suspend fun setCompactTiles(enabled: Boolean) {
        context.launcherDataStore.edit { prefs -> prefs[Keys.COMPACT_TILES] = enabled }
    }

    private fun encodeOrderedList(list: List<String>): String =
        list.filter { it.isNotBlank() }.distinct().joinToString("|")

    private fun decodeOrderedList(raw: String?): List<String> =
        if (raw.isNullOrBlank()) emptyList() else raw.split("|").filter { it.isNotBlank() }.distinct()

    private fun encodeCategoryMap(map: Map<String, AppCategory>): String =
        map.entries.joinToString("|") { "${it.key}=${it.value.name}" }

    private fun decodeCategoryMap(raw: String?): Map<String, AppCategory> {
        if (raw.isNullOrBlank()) return emptyMap()
        return raw.split("|").mapNotNull { entry ->
            val parts = entry.split("=")
            if (parts.size == 2) {
                val category = runCatching { AppCategory.valueOf(parts[1]) }.getOrNull()
                if (parts[0].isNotBlank() && category != null) parts[0] to category else null
            } else {
                null
            }
        }.toMap()
    }
}
