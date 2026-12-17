package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.amalDataStore: DataStore<Preferences> by preferencesDataStore(name = "amal_prefs")

enum class AppLanguage(val code: String, val label: String) {
    ENGLISH("en", "EN"),
    AMHARIC("am", "አማ"),
    AFAAN_OROMO("om", "OM");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

data class LocalUserPrefs(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val lowBandwidthMode: Boolean = false,
)

class UserPreferencesRepository(private val context: Context) {
    private val langKey = stringPreferencesKey("preferred_language")
    private val lowBandwidthKey = booleanPreferencesKey("low_bandwidth_mode")

    val prefsFlow: Flow<LocalUserPrefs> = context.amalDataStore.data.map { prefs ->
        LocalUserPrefs(
            language = AppLanguage.fromCode(prefs[langKey]),
            lowBandwidthMode = prefs[lowBandwidthKey] ?: false,
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.amalDataStore.edit { prefs ->
            prefs[langKey] = language.code
        }
    }

    suspend fun setLowBandwidthMode(enabled: Boolean) {
        context.amalDataStore.edit { prefs ->
            prefs[lowBandwidthKey] = enabled
        }
    }
}
