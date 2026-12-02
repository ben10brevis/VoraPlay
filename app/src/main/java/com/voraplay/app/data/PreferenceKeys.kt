package com.voraplay.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.voraDataStore by preferencesDataStore(name = "voraplay_settings")

data class AppearancePreferences(
    val theme: String = "Liquid Glass",
    val accent: String = "Ice Blue",
    val blurEnabled: Boolean = true,
    val motionEnabled: Boolean = true,
    val compactCards: Boolean = false,
    val posterSize: String = "Balanced",
    val gridColumns: String = "Adaptive",
    val defaultCatalogue: String = "Popular",
    val preferredQuality: String = "Auto",
    val defaultPlayer: String = "Built-in"
)

/** Persistent, non-secret UI preferences. API keys should not be stored in plain preferences. */
class PreferenceStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme")
    private val accentKey = stringPreferencesKey("accent")
    private val blurKey = booleanPreferencesKey("blur_enabled")
    private val motionKey = booleanPreferencesKey("motion_enabled")
    private val compactKey = booleanPreferencesKey("compact_cards")
    private val posterSizeKey = stringPreferencesKey("poster_size")
    private val gridColumnsKey = stringPreferencesKey("grid_columns")
    private val catalogueKey = stringPreferencesKey("default_catalogue")
    private val qualityKey = stringPreferencesKey("preferred_quality")
    private val playerKey = stringPreferencesKey("default_player")

    val appearance: Flow<AppearancePreferences> = context.voraDataStore.data.map { prefs ->
        AppearancePreferences(
            theme = prefs[themeKey] ?: "Liquid Glass",
            accent = prefs[accentKey] ?: "Ice Blue",
            blurEnabled = prefs[blurKey] ?: true,
            motionEnabled = prefs[motionKey] ?: true,
            compactCards = prefs[compactKey] ?: false,
            posterSize = prefs[posterSizeKey] ?: "Balanced",
            gridColumns = prefs[gridColumnsKey] ?: "Adaptive",
            defaultCatalogue = prefs[catalogueKey] ?: "Popular",
            preferredQuality = prefs[qualityKey] ?: "Auto",
            defaultPlayer = prefs[playerKey] ?: "Built-in"
        )
    }

    suspend fun update(transform: (AppearancePreferences) -> AppearancePreferences) {
        context.voraDataStore.edit { prefs ->
            val current = AppearancePreferences(
                theme = prefs[themeKey] ?: "Liquid Glass",
                accent = prefs[accentKey] ?: "Ice Blue",
                blurEnabled = prefs[blurKey] ?: true,
                motionEnabled = prefs[motionKey] ?: true,
                compactCards = prefs[compactKey] ?: false,
                posterSize = prefs[posterSizeKey] ?: "Balanced",
                gridColumns = prefs[gridColumnsKey] ?: "Adaptive",
                defaultCatalogue = prefs[catalogueKey] ?: "Popular",
                preferredQuality = prefs[qualityKey] ?: "Auto",
                defaultPlayer = prefs[playerKey] ?: "Built-in"
            )
            val next = transform(current)
            prefs[themeKey] = next.theme
            prefs[accentKey] = next.accent
            prefs[blurKey] = next.blurEnabled
            prefs[motionKey] = next.motionEnabled
            prefs[compactKey] = next.compactCards
            prefs[posterSizeKey] = next.posterSize
            prefs[gridColumnsKey] = next.gridColumns
            prefs[catalogueKey] = next.defaultCatalogue
            prefs[qualityKey] = next.preferredQuality
            prefs[playerKey] = next.defaultPlayer
        }
    }
}
