package com.ramazanflow.core.preferences

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ramazanflow.core.model.InterfaceDensity
import com.ramazanflow.core.model.MotionPreference
import com.ramazanflow.core.model.UiPreferences
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.terminalDataStore by preferencesDataStore(name = "terminal_settings")

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val WhaleThreshold = longPreferencesKey("whale_threshold_usd")
        val Haptics = booleanPreferencesKey("haptics_enabled")
        val Background = booleanPreferencesKey("background_monitoring")
        val Motion = stringPreferencesKey("motion_preference")
        val Density = stringPreferencesKey("interface_density")
        val SignificantOnly = booleanPreferencesKey("significant_updates_only")
    }

    val preferences: Flow<UiPreferences> = context.terminalDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map(::toPreferences)

    suspend fun setWhaleThreshold(value: Long) {
        context.terminalDataStore.edit { it[Keys.WhaleThreshold] = value.coerceIn(10_000L, 5_000_000L) }
    }

    suspend fun setHaptics(enabled: Boolean) {
        context.terminalDataStore.edit { it[Keys.Haptics] = enabled }
    }

    suspend fun setMotion(value: MotionPreference) {
        context.terminalDataStore.edit { it[Keys.Motion] = value.name }
    }

    suspend fun setDensity(value: InterfaceDensity) {
        context.terminalDataStore.edit { it[Keys.Density] = value.name }
    }

    suspend fun setSignificantUpdatesOnly(enabled: Boolean) {
        context.terminalDataStore.edit { it[Keys.SignificantOnly] = enabled }
    }

    suspend fun reset() {
        context.terminalDataStore.edit { it.clear() }
    }

    private fun toPreferences(values: Preferences): UiPreferences = UiPreferences(
        whaleThresholdUsd = values[Keys.WhaleThreshold] ?: 500_000L,
        hapticsEnabled = values[Keys.Haptics] ?: true,
        backgroundMonitoring = values[Keys.Background] ?: false,
        motion = values[Keys.Motion].toEnumOrDefault(MotionPreference.SYSTEM),
        density = values[Keys.Density].toEnumOrDefault(InterfaceDensity.COMFORTABLE),
        significantUpdatesOnly = values[Keys.SignificantOnly] ?: true,
    )

    private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T =
        this?.let { raw -> enumValues<T>().firstOrNull { it.name == raw } } ?: default
}
