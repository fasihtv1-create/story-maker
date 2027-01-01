package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.storyPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "story_maker_prefs"
)

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultLanguage: String = "English",
    val fontSize: StoryFontSize = StoryFontSize.MEDIUM,
    val autoSaveEnabled: Boolean = true
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_LANGUAGE = stringPreferencesKey("default_language")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val AUTO_SAVE = booleanPreferencesKey("auto_save_enabled")
    }

    val preferences: Flow<UserPreferences> = context.storyPreferencesDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs ->
            val themeRaw = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
            val langRaw = prefs[Keys.DEFAULT_LANGUAGE] ?: "English"
            val fontRaw = prefs[Keys.FONT_SIZE] ?: StoryFontSize.MEDIUM.name
            val autoSave = prefs[Keys.AUTO_SAVE] ?: true
            UserPreferences(
                themeMode = ThemeMode.entries.firstOrNull { it.name == themeRaw } ?: ThemeMode.SYSTEM,
                defaultLanguage = if (langRaw in SUPPORTED_LANGUAGES) langRaw else "English",
                fontSize = StoryFontSize.fromRaw(fontRaw),
                autoSaveEnabled = autoSave
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.storyPreferencesDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDefaultLanguage(language: String) {
        context.storyPreferencesDataStore.edit { it[Keys.DEFAULT_LANGUAGE] = language }
    }

    suspend fun setFontSize(size: StoryFontSize) {
        context.storyPreferencesDataStore.edit { it[Keys.FONT_SIZE] = size.name }
    }

    suspend fun setAutoSaveEnabled(enabled: Boolean) {
        context.storyPreferencesDataStore.edit { it[Keys.AUTO_SAVE] = enabled }
    }
}
