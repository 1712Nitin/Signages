package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.SlideshowConfig
import com.example.data.model.SortOrder
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kinsfolkDataStore: DataStore<Preferences> by preferencesDataStore(name = "kinsfolk_ui_prefs")

/**
 * Stores strictly non-sensitive device-local UI preferences.
 * NEVER stores Google OAuth access tokens or credentials.
 */
class PreferencesStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val SLIDESHOW_INTERVAL = intPreferencesKey("slideshow_interval_sec")
        val SLIDESHOW_SHUFFLE = booleanPreferencesKey("slideshow_shuffle")
        val SLIDESHOW_REPEAT = booleanPreferencesKey("slideshow_repeat")
        val RECENTLY_VIEWED = stringPreferencesKey("recently_viewed_ids")
    }

    val themeMode: Flow<ThemeMode> = context.kinsfolkDataStore.data.map { prefs ->
        ThemeMode.fromStored(prefs[Keys.THEME_MODE])
    }

    val sortOrder: Flow<SortOrder> = context.kinsfolkDataStore.data.map { prefs ->
        SortOrder.fromStored(prefs[Keys.SORT_ORDER])
    }

    val slideshowConfig: Flow<SlideshowConfig> = context.kinsfolkDataStore.data.map { prefs ->
        SlideshowConfig(
            intervalSeconds = (prefs[Keys.SLIDESHOW_INTERVAL] ?: 5).coerceIn(2, 30),
            shuffle = prefs[Keys.SLIDESHOW_SHUFFLE] ?: false,
            repeat = prefs[Keys.SLIDESHOW_REPEAT] ?: true,
        )
    }

    val recentlyViewedIds: Flow<List<String>> = context.kinsfolkDataStore.data.map { prefs ->
        prefs[Keys.RECENTLY_VIEWED]
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.kinsfolkDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setSortOrder(order: SortOrder) {
        context.kinsfolkDataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setSlideshowConfig(config: SlideshowConfig) {
        context.kinsfolkDataStore.edit {
            it[Keys.SLIDESHOW_INTERVAL] = config.intervalSeconds.coerceIn(2, 30)
            it[Keys.SLIDESHOW_SHUFFLE] = config.shuffle
            it[Keys.SLIDESHOW_REPEAT] = config.repeat
        }
    }

    suspend fun recordViewedItem(itemId: String) {
        if (itemId.isBlank()) return
        context.kinsfolkDataStore.edit { prefs ->
            val current = prefs[Keys.RECENTLY_VIEWED]
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() && it != itemId }
                ?: emptyList()
            val updated = (listOf(itemId) + current).take(60)
            prefs[Keys.RECENTLY_VIEWED] = updated.joinToString(",")
        }
    }
}
