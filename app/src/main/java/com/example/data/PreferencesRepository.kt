package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "catat_lembur_prefs")

class PreferencesRepository(private val context: Context) {
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val activeWorkspaceIdKey = stringPreferencesKey("active_workspace_id")
    private val showPayEstimateKey = booleanPreferencesKey("show_pay_estimate")

    val themeMode: Flow<AppThemeMode> = context.dataStore.data.map { prefs ->
        AppThemeMode.fromRaw(prefs[themeModeKey])
    }

    val activeWorkspaceId: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[activeWorkspaceIdKey]?.takeIf { it.isNotBlank() }
    }

    // Defaults to true so whenever an hourly rate > 0 is configured, Rupiah estimate displays automatically,
    // and stays hidden automatically when hourly rate == 0.
    val showPayEstimate: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[showPayEstimateKey] ?: true
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[themeModeKey] = mode.name
        }
    }

    suspend fun setActiveWorkspaceId(workspaceId: String?) {
        context.dataStore.edit { prefs ->
            if (workspaceId.isNullOrBlank()) {
                prefs.remove(activeWorkspaceIdKey)
            } else {
                prefs[activeWorkspaceIdKey] = workspaceId
            }
        }
    }

    suspend fun setShowPayEstimate(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[showPayEstimateKey] = enabled
        }
    }
}
