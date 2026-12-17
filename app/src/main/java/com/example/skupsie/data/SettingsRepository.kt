package com.example.skupsie.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.focusSettings by preferencesDataStore(name = "focus_settings")
data class AppSettings(val studyMinutes: Int = 25, val breakMinutes: Int = 5,
    val strict: Boolean = false, val sound: Boolean = true)
class SettingsRepository(context: Context) {
    private val store = context.applicationContext.focusSettings
    val darkTheme = store.data.map { it[booleanPreferencesKey("dark_theme")] ?: true }
    suspend fun setDarkTheme(dark: Boolean) { store.edit { it[booleanPreferencesKey("dark_theme")] = dark } }
    fun observe(uid: String) = store.data.map {
        AppSettings(it[intPreferencesKey("$uid.study")] ?: 25, it[intPreferencesKey("$uid.break")] ?: 5,
            it[booleanPreferencesKey("$uid.strict")] ?: false, it[booleanPreferencesKey("$uid.sound")] ?: true)
    }
    suspend fun save(uid: String, settings: AppSettings) {
        require(uid.isNotBlank() && settings.studyMinutes in 1..1440 && settings.breakMinutes in 0..1440)
        store.edit {
            it[intPreferencesKey("$uid.study")] = settings.studyMinutes
            it[intPreferencesKey("$uid.break")] = settings.breakMinutes
            it[booleanPreferencesKey("$uid.strict")] = settings.strict
            it[booleanPreferencesKey("$uid.sound")] = settings.sound
        }
    }
}
