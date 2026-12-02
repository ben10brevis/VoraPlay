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
    val compactCards: Boolean = false
)

/** Persistent, non-secret UI preferences. API keys should not be stored in plain preferences. */
class PreferenceStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme")
    private val accentKey = stringPreferencesKey("accent")
    private val blurKey = booleanPreferencesKey("blur_enabled")
    private val motionKey = booleanPreferencesKey("motion_enabled")
    private val compactKey = booleanPreferencesKey("compact_cards")

    val appearance: Flow<AppearancePreferences> = context.voraDataStore.data.map { prefs ->
        AppearancePreferences(
            theme = prefs[themeKey] ?: "Liquid Glass",
            accent = prefs[accentKey] ?: "Ice Blue",
            blurEnabled = prefs[blurKey] ?: true,
            motionEnabled = prefs[motionKey] ?: true,
            compactCards = prefs[compactKey] ?: false
        )
    }

    suspend fun update(transform: (AppearancePreferences) -> AppearancePreferences) {
        context.voraDataStore.edit { prefs ->
            val current = AppearancePreferences(
                theme = prefs[themeKey] ?: "Liquid Glass",
                accent = prefs[accentKey] ?: "Ice Blue",
                blurEnabled = prefs[blurKey] ?: true,
                motionEnabled = prefs[motionKey] ?: true,
                compactCards = prefs[compactKey] ?: false
            )
            val next = transform(current)
            prefs[themeKey] = next.theme
            prefs[accentKey] = next.accent
            prefs[blurKey] = next.blurEnabled
            prefs[motionKey] = next.motionEnabled
            prefs[compactKey] = next.compactCards
        }
    }
}
