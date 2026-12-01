package com.example.data.firebase

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "faizoworld_prefs")

class ThemePreferencesRepository(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val appLanguageKey = stringPreferencesKey("app_language")
    private val quietFocusKey = booleanPreferencesKey("quiet_focus_enabled")
    private val tempNoteTtlKey = longPreferencesKey("temp_note_ttl_seconds")
    private val appLockKey = booleanPreferencesKey("app_lock_enabled")
    private val screenshotProtectionKey = booleanPreferencesKey("screenshot_protection_enabled")

    val themeMode: Flow<ThemeMode> = context.themeDataStore.data.map { prefs ->
        val raw = prefs[themeKey]
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    val appLanguage: Flow<AppLanguage> = context.themeDataStore.data.map { prefs ->
        val raw = prefs[appLanguageKey]
        AppLanguage.entries.firstOrNull { it.name == raw } ?: AppLanguage.ENGLISH
    }

    val quietFocusEnabled: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[quietFocusKey] ?: false
    }

    val tempNoteTtlSeconds: Flow<Long> = context.themeDataStore.data.map { prefs ->
        (prefs[tempNoteTtlKey] ?: 300L).coerceIn(30L, 3600L)
    }

    val appLockEnabled: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[appLockKey] ?: false
    }

    val screenshotProtectionEnabled: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[screenshotProtectionKey] ?: false
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.themeDataStore.edit { prefs ->
            prefs[themeKey] = mode.name
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.themeDataStore.edit { prefs ->
            prefs[appLanguageKey] = language.name
        }
    }

    suspend fun setQuietFocusEnabled(enabled: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[quietFocusKey] = enabled
        }
    }

    suspend fun setTempNoteTtlSeconds(seconds: Long) {
        context.themeDataStore.edit { prefs ->
            prefs[tempNoteTtlKey] = seconds.coerceIn(30L, 3600L)
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[appLockKey] = enabled
        }
    }

    suspend fun setScreenshotProtectionEnabled(enabled: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[screenshotProtectionKey] = enabled
        }
    }
}
