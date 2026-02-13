package com.gomoku.client.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gomoku.client.presentation.ui.theme.AppTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gomoku_preferences")

@Singleton
class PreferencesManager @Inject constructor(
    private val context: Context
) {
    companion object {
        private val KEY_THEME = stringPreferencesKey("app_theme")
        private val KEY_USER_NICKNAME = stringPreferencesKey("user_nickname")
        private const val DEFAULT_SERVER_URL = "ws://107.172.252.250:8765/ws"
        private val DEFAULT_THEME = AppTheme.CLASSIC.name
    }

    val serverUrl: Flow<String> = context.dataStore.data.map {
        DEFAULT_SERVER_URL
    }

    val userNickname: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[KEY_USER_NICKNAME] ?: ""
    }

    val appTheme: Flow<AppTheme> = context.dataStore.data.map { preferences ->
        try {
            AppTheme.valueOf(preferences[KEY_THEME] ?: DEFAULT_THEME)
        } catch (e: Exception) {
            AppTheme.CLASSIC
        }
    }

    suspend fun setAppTheme(theme: AppTheme) {
        context.dataStore.edit { preferences ->
            preferences[KEY_THEME] = theme.name
        }
    }

    suspend fun setUserNickname(nickname: String) {
        context.dataStore.edit { preferences ->
            preferences[KEY_USER_NICKNAME] = nickname
        }
    }
}
