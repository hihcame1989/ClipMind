package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.clipMindDataStore by preferencesDataStore(name = "clipmind_prefs")

class PreferencesRepository(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("preferred_language")
    private val keyDarkMode = booleanPreferencesKey("dark_mode_enabled")

    val languageFlow: Flow<AppLanguage> = context.clipMindDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[keyLanguage] ?: AppLanguage.AR.code)
    }

    val darkModeFlow: Flow<Boolean> = context.clipMindDataStore.data.map { prefs ->
        prefs[keyDarkMode] ?: true
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.clipMindDataStore.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.clipMindDataStore.edit { prefs ->
            prefs[keyDarkMode] = enabled
        }
    }
}
