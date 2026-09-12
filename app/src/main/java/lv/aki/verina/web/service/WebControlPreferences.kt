package lv.aki.verina.web.service

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.webControlDataStore by preferencesDataStore(name = "web_control")

class WebControlPreferences(context: Context) {
    private val dataStore = context.applicationContext.webControlDataStore

    val enabled: Flow<Boolean> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences -> preferences[ENABLED] ?: false }

    val eventMonitorEnabled: Flow<Boolean> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences -> preferences[EVENT_MONITOR_ENABLED] ?: false }

    suspend fun setEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[ENABLED] = enabled }
    }

    suspend fun setEventMonitorEnabled(enabled: Boolean) {
        dataStore.edit { preferences -> preferences[EVENT_MONITOR_ENABLED] = enabled }
    }

    companion object {
        private val ENABLED = booleanPreferencesKey("enabled")
        private val EVENT_MONITOR_ENABLED = booleanPreferencesKey("event_monitor_enabled")
    }
}
