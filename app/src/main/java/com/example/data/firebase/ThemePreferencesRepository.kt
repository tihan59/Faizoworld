package com.example.data.firebase

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(name = "faizoworld_prefs")

class ThemePreferencesRepository(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")
    private val appLanguageKey = stringPreferencesKey("app_language")
    private val quietFocusKey = booleanPreferencesKey("quiet_focus_enabled")
    private val tempNoteTtlKey = longPreferencesKey("temp_note_ttl_seconds")
    private val appLockKey = booleanPreferencesKey("app_lock_enabled")
    private val screenshotProtectionKey = booleanPreferencesKey("screenshot_protection_enabled")
    private val lockedChatsKey = stringSetPreferencesKey("locked_conversation_ids")
    private val chatLockPinHashKey = stringPreferencesKey("chat_lock_pin_hash")
    private val shakeToHideKey = booleanPreferencesKey("shake_to_hide_enabled")
    private val instantBackgroundAlertsKey = booleanPreferencesKey("instant_background_alerts_enabled")
    private val batteryOptimizationPromptedKey = booleanPreferencesKey("battery_optimization_prompted")
    private val autoStartSetupCompletedKey = booleanPreferencesKey("autostart_setup_completed")
    private val autoStartPromptDismissedKey = booleanPreferencesKey("autostart_prompt_dismissed")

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

    val lockedConversationIds: Flow<Set<String>> = context.themeDataStore.data.map { prefs ->
        prefs[lockedChatsKey] ?: emptySet()
    }

    val chatLockPinHash: Flow<String?> = context.themeDataStore.data.map { prefs ->
        prefs[chatLockPinHashKey]?.takeIf { it.isNotBlank() }
    }

    val shakeToHideEnabled: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[shakeToHideKey] ?: false
    }

    val instantBackgroundAlertsEnabled: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[instantBackgroundAlertsKey] ?: true
    }

    val batteryOptimizationPrompted: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[batteryOptimizationPromptedKey] ?: false
    }

    val autoStartSetupCompleted: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[autoStartSetupCompletedKey] ?: false
    }

    val autoStartPromptDismissed: Flow<Boolean> = context.themeDataStore.data.map { prefs ->
        prefs[autoStartPromptDismissedKey] ?: false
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

    suspend fun setConversationLocked(conversationId: String, locked: Boolean) {
        if (conversationId.isBlank()) return
        context.themeDataStore.edit { prefs ->
            val current = prefs[lockedChatsKey]?.toMutableSet() ?: mutableSetOf()
            if (locked) current.add(conversationId) else current.remove(conversationId)
            prefs[lockedChatsKey] = current
        }
    }

    suspend fun setChatLockPin(pin: String) {
        if (!isValidPinFormat(pin)) return
        val hashed = hashChatPin(pin)
        context.themeDataStore.edit { prefs ->
            prefs[chatLockPinHashKey] = hashed
        }
    }

    suspend fun setShakeToHideEnabled(enabled: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[shakeToHideKey] = enabled
        }
    }

    suspend fun setInstantBackgroundAlertsEnabled(enabled: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[instantBackgroundAlertsKey] = enabled
        }
    }

    suspend fun setBatteryOptimizationPrompted(prompted: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[batteryOptimizationPromptedKey] = prompted
        }
    }

    suspend fun setAutoStartSetupCompleted(completed: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[autoStartSetupCompletedKey] = completed
        }
    }

    suspend fun setAutoStartPromptDismissed(dismissed: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[autoStartPromptDismissedKey] = dismissed
        }
    }

    companion object {
        fun isValidPinFormat(pin: String): Boolean =
            pin.length == 4 && pin.all { it.isDigit() }

        fun hashChatPin(pin: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(("faizo_chat_pin_v1:$pin").toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { byte -> "%02x".format(byte) }
        }
    }
}
