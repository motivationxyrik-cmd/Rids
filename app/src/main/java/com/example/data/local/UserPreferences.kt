package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val offlineOnlyMode: Boolean = false,
    val isLiveStreamEnabled: Boolean = false,
    val streamQuery: String = "Android Developer",
    val streamIntervalMinutes: Int = 5,
    val lastStreamSyncAt: Long = 0L,
    val lastStreamMatchCount: Int = 0
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "careerpilot_prefs")

class UserPreferences(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val OFFLINE_ONLY_MODE = booleanPreferencesKey("offline_only_mode")
        val LIVE_STREAM_ENABLED = booleanPreferencesKey("live_stream_enabled")
        val STREAM_QUERY = stringPreferencesKey("stream_query")
        val STREAM_INTERVAL_MINUTES = intPreferencesKey("stream_interval_minutes")
        val LAST_STREAM_SYNC_AT = longPreferencesKey("last_stream_sync_at")
        val LAST_STREAM_MATCH_COUNT = intPreferencesKey("last_stream_match_count")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val theme = ThemeMode.entries.firstOrNull { it.name == themeStr } ?: ThemeMode.SYSTEM
        UserSettings(
            themeMode = theme,
            offlineOnlyMode = prefs[Keys.OFFLINE_ONLY_MODE] ?: false,
            isLiveStreamEnabled = prefs[Keys.LIVE_STREAM_ENABLED] ?: false,
            streamQuery = prefs[Keys.STREAM_QUERY] ?: "Android Developer",
            streamIntervalMinutes = prefs[Keys.STREAM_INTERVAL_MINUTES] ?: 5,
            lastStreamSyncAt = prefs[Keys.LAST_STREAM_SYNC_AT] ?: 0L,
            lastStreamMatchCount = prefs[Keys.LAST_STREAM_MATCH_COUNT] ?: 0
        )
    }

    suspend fun getSettingsOnce(): UserSettings = settingsFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setOfflineOnlyMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OFFLINE_ONLY_MODE] = enabled }
    }

    suspend fun setLiveStreamEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LIVE_STREAM_ENABLED] = enabled }
    }

    suspend fun setStreamConfig(query: String, intervalMinutes: Int) {
        context.dataStore.edit {
            it[Keys.STREAM_QUERY] = query.ifBlank { "Software" }
            it[Keys.STREAM_INTERVAL_MINUTES] = intervalMinutes.coerceIn(1, 60)
        }
    }

    suspend fun recordStreamSync(timestamp: Long, newMatches: Int) {
        context.dataStore.edit {
            it[Keys.LAST_STREAM_SYNC_AT] = timestamp
            it[Keys.LAST_STREAM_MATCH_COUNT] = newMatches
        }
    }
}
