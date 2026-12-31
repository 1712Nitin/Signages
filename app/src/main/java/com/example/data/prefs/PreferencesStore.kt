package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AudioRepeatMode
import com.example.data.model.SetizenConfig
import com.example.data.model.SlideshowConfig
import com.example.data.model.SortOrder
import com.example.data.update.UpdateSettings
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
        val SLIDESHOW_FADE_DURATION = intPreferencesKey("slideshow_fade_duration_ms")
        val SLIDESHOW_FADE_COLOR = longPreferencesKey("slideshow_fade_color_hex")
        val SLIDESHOW_SHUFFLE = booleanPreferencesKey("slideshow_shuffle")
        val SLIDESHOW_REPEAT = booleanPreferencesKey("slideshow_repeat")
        val SLIDESHOW_KEN_BURNS = booleanPreferencesKey("slideshow_ken_burns")
        val SLIDESHOW_SHOW_CAPTIONS = booleanPreferencesKey("slideshow_show_captions")
        val SLIDESHOW_MUSIC_ENABLED = booleanPreferencesKey("slideshow_music_enabled")
        val SLIDESHOW_MUSIC_FOLDER_ID = stringPreferencesKey("slideshow_music_folder_id")
        val SLIDESHOW_MUSIC_SHUFFLE = booleanPreferencesKey("slideshow_music_shuffle")
        val SLIDESHOW_MUSIC_REPEAT = stringPreferencesKey("slideshow_music_repeat")
        val SLIDESHOW_MUSIC_VOLUME = floatPreferencesKey("slideshow_music_volume")
        val SETIZEN_WALLPAPER_PRESET = stringPreferencesKey("setizen_wallpaper_preset")
        val SETIZEN_CUSTOM_WALLPAPER = stringPreferencesKey("setizen_custom_wallpaper_path")
        val SETIZEN_DIM_OPACITY = floatPreferencesKey("setizen_dim_opacity")
        val SETIZEN_BLUR_RADIUS = floatPreferencesKey("setizen_blur_radius_dp")
        val SETIZEN_AMBIENT_MOTION = booleanPreferencesKey("setizen_ambient_motion")
        val UPDATE_USE_CUSTOM_REPO = booleanPreferencesKey("update_use_custom_repo")
        val UPDATE_CUSTOM_REPO_SLUG = stringPreferencesKey("update_custom_repo_slug")
        val UPDATE_AUTO_CHECK = booleanPreferencesKey("update_auto_check")
        val UPDATE_LAST_CHECKED_MS = longPreferencesKey("update_last_checked_ms")
        val UPDATE_LATEST_TAG = stringPreferencesKey("update_latest_known_tag")
        val RECENTLY_VIEWED = stringPreferencesKey("recently_viewed_ids")
        val GRID_COLUMN_OVERRIDE = intPreferencesKey("grid_column_override")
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
            fadeDurationMs = (prefs[Keys.SLIDESHOW_FADE_DURATION] ?: 600).coerceIn(0, 1500),
            fadeColorHex = prefs[Keys.SLIDESHOW_FADE_COLOR] ?: 0xFF000000L,
            shuffle = prefs[Keys.SLIDESHOW_SHUFFLE] ?: false,
            repeat = prefs[Keys.SLIDESHOW_REPEAT] ?: true,
            kenBurnsEnabled = prefs[Keys.SLIDESHOW_KEN_BURNS] ?: true,
            showCaptions = prefs[Keys.SLIDESHOW_SHOW_CAPTIONS] ?: true,
            musicEnabled = prefs[Keys.SLIDESHOW_MUSIC_ENABLED] ?: false,
            musicFolderId = prefs[Keys.SLIDESHOW_MUSIC_FOLDER_ID]?.takeIf { it.isNotBlank() },
            musicShuffle = prefs[Keys.SLIDESHOW_MUSIC_SHUFFLE] ?: false,
            musicRepeatMode = AudioRepeatMode.fromStored(prefs[Keys.SLIDESHOW_MUSIC_REPEAT]),
            musicVolume = (prefs[Keys.SLIDESHOW_MUSIC_VOLUME] ?: 0.85f).coerceIn(0f, 1f),
        )
    }

    val updateSettings: Flow<UpdateSettings> = context.kinsfolkDataStore.data.map { prefs ->
        UpdateSettings(
            useCustomRepo = prefs[Keys.UPDATE_USE_CUSTOM_REPO] ?: false,
            customRepoSlug = prefs[Keys.UPDATE_CUSTOM_REPO_SLUG].orEmpty(),
            autoCheckUpdates = prefs[Keys.UPDATE_AUTO_CHECK] ?: true,
            lastCheckedAtMs = prefs[Keys.UPDATE_LAST_CHECKED_MS] ?: 0L,
            latestKnownTag = prefs[Keys.UPDATE_LATEST_TAG]?.takeIf { it.isNotBlank() },
        )
    }

    val setizenConfig: Flow<SetizenConfig> = context.kinsfolkDataStore.data.map { prefs ->
        SetizenConfig(
            wallpaperPresetId = prefs[Keys.SETIZEN_WALLPAPER_PRESET]?.takeIf { it.isNotBlank() } ?: "neon_city",
            customWallpaperPath = prefs[Keys.SETIZEN_CUSTOM_WALLPAPER]?.takeIf { it.isNotBlank() },
            dimOpacity = (prefs[Keys.SETIZEN_DIM_OPACITY] ?: 0.56f).coerceIn(0.2f, 0.85f),
            blurRadiusDp = (prefs[Keys.SETIZEN_BLUR_RADIUS] ?: 18f).coerceIn(4f, 32f),
            ambientMotionEnabled = prefs[Keys.SETIZEN_AMBIENT_MOTION] ?: true,
        )
    }

    val recentlyViewedIds: Flow<List<String>> = context.kinsfolkDataStore.data.map { prefs ->
        prefs[Keys.RECENTLY_VIEWED]
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()
    }

    val gridColumnOverride: Flow<Int> = context.kinsfolkDataStore.data.map { prefs ->
        (prefs[Keys.GRID_COLUMN_OVERRIDE] ?: 0).let { if (it == 0) 0 else it.coerceIn(2, 10) }
    }

    suspend fun setGridColumnOverride(columns: Int) {
        context.kinsfolkDataStore.edit {
            it[Keys.GRID_COLUMN_OVERRIDE] = if (columns <= 0) 0 else columns.coerceIn(2, 10)
        }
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
            it[Keys.SLIDESHOW_FADE_DURATION] = config.fadeDurationMs.coerceIn(0, 1500)
            it[Keys.SLIDESHOW_FADE_COLOR] = config.fadeColorHex
            it[Keys.SLIDESHOW_SHUFFLE] = config.shuffle
            it[Keys.SLIDESHOW_REPEAT] = config.repeat
            it[Keys.SLIDESHOW_KEN_BURNS] = config.kenBurnsEnabled
            it[Keys.SLIDESHOW_SHOW_CAPTIONS] = config.showCaptions
            it[Keys.SLIDESHOW_MUSIC_ENABLED] = config.musicEnabled
            if (config.musicFolderId.isNullOrBlank()) {
                it.remove(Keys.SLIDESHOW_MUSIC_FOLDER_ID)
            } else {
                it[Keys.SLIDESHOW_MUSIC_FOLDER_ID] = config.musicFolderId
            }
            it[Keys.SLIDESHOW_MUSIC_SHUFFLE] = config.musicShuffle
            it[Keys.SLIDESHOW_MUSIC_REPEAT] = config.musicRepeatMode.name
            it[Keys.SLIDESHOW_MUSIC_VOLUME] = config.musicVolume.coerceIn(0f, 1f)
        }
    }

    suspend fun setUpdateSettings(settings: UpdateSettings) {
        context.kinsfolkDataStore.edit {
            it[Keys.UPDATE_USE_CUSTOM_REPO] = settings.useCustomRepo
            it[Keys.UPDATE_CUSTOM_REPO_SLUG] = settings.customRepoSlug.trim()
            it[Keys.UPDATE_AUTO_CHECK] = settings.autoCheckUpdates
            it[Keys.UPDATE_LAST_CHECKED_MS] = settings.lastCheckedAtMs
            if (settings.latestKnownTag.isNullOrBlank()) {
                it.remove(Keys.UPDATE_LATEST_TAG)
            } else {
                it[Keys.UPDATE_LATEST_TAG] = settings.latestKnownTag
            }
        }
    }

    suspend fun setSetizenConfig(config: SetizenConfig) {
        context.kinsfolkDataStore.edit {
            it[Keys.SETIZEN_WALLPAPER_PRESET] = config.wallpaperPresetId
            if (config.customWallpaperPath.isNullOrBlank()) {
                it.remove(Keys.SETIZEN_CUSTOM_WALLPAPER)
            } else {
                it[Keys.SETIZEN_CUSTOM_WALLPAPER] = config.customWallpaperPath
            }
            it[Keys.SETIZEN_DIM_OPACITY] = config.dimOpacity.coerceIn(0.2f, 0.85f)
            it[Keys.SETIZEN_BLUR_RADIUS] = config.blurRadiusDp.coerceIn(4f, 32f)
            it[Keys.SETIZEN_AMBIENT_MOTION] = config.ambientMotionEnabled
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
