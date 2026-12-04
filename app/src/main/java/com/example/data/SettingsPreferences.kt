package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "brick_dash_settings")

data class ArcadeSettings(
  val soundEnabled: Boolean = true,
  val hapticsEnabled: Boolean = true,
)

class SettingsPreferences(private val context: Context) {
  private val soundKey = booleanPreferencesKey("sound_enabled")
  private val hapticsKey = booleanPreferencesKey("haptics_enabled")

  val settings: Flow<ArcadeSettings> =
    context.settingsDataStore.data.map { prefs ->
      ArcadeSettings(
        soundEnabled = prefs[soundKey] ?: true,
        hapticsEnabled = prefs[hapticsKey] ?: true,
      )
    }

  suspend fun setSoundEnabled(enabled: Boolean) {
    context.settingsDataStore.edit { prefs -> prefs[soundKey] = enabled }
  }

  suspend fun setHapticsEnabled(enabled: Boolean) {
    context.settingsDataStore.edit { prefs -> prefs[hapticsKey] = enabled }
  }
}
