package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.glowStudioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "glowstudio_prefs"
)

data class DeviceSettings(
    val lastDeviceAddress: String? = null,
    val lastDeviceName: String? = null,
    val autoReconnect: Boolean = true,
    val ledCount: Int = 60,
    val strandLines: Int = 1
)

class DevicePreferences(private val context: Context) {
    private object Keys {
        val LAST_DEVICE_ADDRESS = stringPreferencesKey("last_device_address")
        val LAST_DEVICE_NAME = stringPreferencesKey("last_device_name")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val LED_COUNT = intPreferencesKey("led_count")
        val STRAND_LINES = intPreferencesKey("strand_lines")
    }

    val settingsFlow: Flow<DeviceSettings> = context.glowStudioDataStore.data.map { prefs ->
        DeviceSettings(
            lastDeviceAddress = prefs[Keys.LAST_DEVICE_ADDRESS],
            lastDeviceName = prefs[Keys.LAST_DEVICE_NAME],
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            ledCount = (prefs[Keys.LED_COUNT] ?: 60).coerceIn(8, 300),
            strandLines = (prefs[Keys.STRAND_LINES] ?: 1).coerceIn(1, 16)
        )
    }

    suspend fun saveLastDevice(address: String, name: String) {
        context.glowStudioDataStore.edit { prefs ->
            prefs[Keys.LAST_DEVICE_ADDRESS] = address
            prefs[Keys.LAST_DEVICE_NAME] = name
        }
    }

    suspend fun clearLastDevice() {
        context.glowStudioDataStore.edit { prefs ->
            prefs.remove(Keys.LAST_DEVICE_ADDRESS)
            prefs.remove(Keys.LAST_DEVICE_NAME)
        }
    }

    suspend fun setAutoReconnect(enabled: Boolean) {
        context.glowStudioDataStore.edit { prefs ->
            prefs[Keys.AUTO_RECONNECT] = enabled
        }
    }

    suspend fun saveLedCount(count: Int) {
        context.glowStudioDataStore.edit { prefs ->
            prefs[Keys.LED_COUNT] = count.coerceIn(8, 300)
        }
    }

    suspend fun saveStrandLines(lines: Int) {
        context.glowStudioDataStore.edit { prefs ->
            prefs[Keys.STRAND_LINES] = lines.coerceIn(1, 16)
        }
    }
}
