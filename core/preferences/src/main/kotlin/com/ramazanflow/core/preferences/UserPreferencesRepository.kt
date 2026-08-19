package com.ramazanflow.core.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.terminalDataStore by preferencesDataStore(name = "terminal_settings")

data class UserPreferences(
    val whaleThresholdUsd: Long = 500_000L,
    val hapticsEnabled: Boolean = true,
    val backgroundMonitoring: Boolean = false,
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val WhaleThreshold = longPreferencesKey("whale_threshold_usd")
        val Haptics = booleanPreferencesKey("haptics_enabled")
        val Background = booleanPreferencesKey("background_monitoring")
    }

    val preferences: Flow<UserPreferences> = context.terminalDataStore.data.map { values ->
        UserPreferences(
            whaleThresholdUsd = values[Keys.WhaleThreshold] ?: 500_000L,
            hapticsEnabled = values[Keys.Haptics] ?: true,
            backgroundMonitoring = values[Keys.Background] ?: false,
        )
    }

    suspend fun setWhaleThreshold(value: Long) {
        context.terminalDataStore.edit { it[Keys.WhaleThreshold] = value.coerceIn(10_000L, 5_000_000L) }
    }

    suspend fun setHaptics(enabled: Boolean) {
        context.terminalDataStore.edit { it[Keys.Haptics] = enabled }
    }
}
