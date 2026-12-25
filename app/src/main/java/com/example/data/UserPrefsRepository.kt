package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "morphlab_prefs"
)

class UserPrefsRepository(private val context: Context) {
    private object Keys {
        val AI_WATERMARK = booleanPreferencesKey("ai_watermark_enabled")
        val CONSENT_ACCEPTED = booleanPreferencesKey("consent_accepted")
    }

    val aiWatermarkEnabled: Flow<Boolean> = context.userPrefsDataStore.data.map { prefs ->
        prefs[Keys.AI_WATERMARK] ?: true
    }

    val consentAccepted: Flow<Boolean> = context.userPrefsDataStore.data.map { prefs ->
        prefs[Keys.CONSENT_ACCEPTED] ?: false
    }

    suspend fun setAiWatermarkEnabled(enabled: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.AI_WATERMARK] = enabled
        }
    }

    suspend fun setConsentAccepted(accepted: Boolean) {
        context.userPrefsDataStore.edit { prefs ->
            prefs[Keys.CONSENT_ACCEPTED] = accepted
        }
    }
}
