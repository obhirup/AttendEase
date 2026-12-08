package com.obhirup.attendease.widget

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

private val Context.widgetConfigDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "attendease_widget_configs",
)

/**
 * Device-local DataStore repository persisting per-`appWidgetId` [WidgetConfig] instances,
 * strictly isolated from attendance JSON backup/restore.
 */
class WidgetConfigStore(
    private val dataStore: DataStore<Preferences>,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    suspend fun getConfig(appWidgetId: Int): WidgetConfig {
        val prefs = dataStore.data.first()
        return decodeOrDefault(prefs[keyFor(appWidgetId)])
    }

    suspend fun getAllConfigs(appWidgetIds: IntArray): Map<Int, WidgetConfig> {
        if (appWidgetIds.isEmpty()) return emptyMap()
        val prefs = dataStore.data.first()
        return appWidgetIds.associateWith { id ->
            decodeOrDefault(prefs[keyFor(id)])
        }
    }

    suspend fun saveConfig(appWidgetId: Int, config: WidgetConfig) {
        val normalized = config.normalized()
        val encoded = json.encodeToString(WidgetConfig.serializer(), normalized)
        dataStore.edit { prefs ->
            prefs[keyFor(appWidgetId)] = encoded
        }
    }

    suspend fun updateConfig(
        appWidgetId: Int,
        transform: (WidgetConfig) -> WidgetConfig,
    ): WidgetConfig {
        var updated = WidgetConfig()
        dataStore.edit { prefs ->
            val current = decodeOrDefault(prefs[keyFor(appWidgetId)])
            val next = transform(current).normalized()
            updated = next
            prefs[keyFor(appWidgetId)] = json.encodeToString(WidgetConfig.serializer(), next)
        }
        return updated
    }

    suspend fun deleteConfigs(appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        dataStore.edit { prefs ->
            for (id in appWidgetIds) {
                prefs.remove(keyFor(id))
            }
        }
    }

    private fun decodeOrDefault(raw: String?): WidgetConfig {
        if (raw.isNullOrBlank()) return WidgetConfig()
        return runCatching {
            json.decodeFromString(WidgetConfig.serializer(), raw).normalized()
        }.getOrDefault(WidgetConfig())
    }

    private fun keyFor(appWidgetId: Int): Preferences.Key<String> =
        stringPreferencesKey("widget_config_$appWidgetId")

    companion object {
        fun create(context: Context): WidgetConfigStore =
            WidgetConfigStore(context.applicationContext.widgetConfigDataStore)
    }
}
