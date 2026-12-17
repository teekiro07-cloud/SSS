package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppLanguage
import com.example.domain.model.PrintSettings
import com.example.domain.model.ThemeMode
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.yaseenDataStore: DataStore<Preferences> by preferencesDataStore(name = "yaseen_prefs")

class AppPreferencesRepository(private val context: Context) {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val printSettingsAdapter = moshi.adapter(PrintSettings::class.java)

    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val GLOBAL_PRINT_SETTINGS = stringPreferencesKey("global_print_settings")
    }

    val languageFlow: Flow<AppLanguage> = context.yaseenDataStore.data.map { prefs ->
        val raw = prefs[Keys.LANGUAGE]
        AppLanguage.entries.firstOrNull { it.tag == raw } ?: AppLanguage.ARABIC
    }

    val themeModeFlow: Flow<ThemeMode> = context.yaseenDataStore.data.map { prefs ->
        val raw = prefs[Keys.THEME_MODE]
        runCatching { if (raw != null) ThemeMode.valueOf(raw) else ThemeMode.SYSTEM }
            .getOrDefault(ThemeMode.SYSTEM)
    }

    val globalPrintSettingsFlow: Flow<PrintSettings> = context.yaseenDataStore.data.map { prefs ->
        val json = prefs[Keys.GLOBAL_PRINT_SETTINGS]
        if (json.isNullOrBlank()) {
            PrintSettings()
        } else {
            runCatching { printSettingsAdapter.fromJson(json) }.getOrNull() ?: PrintSettings()
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.yaseenDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.tag
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.yaseenDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun saveGlobalPrintSettings(settings: PrintSettings) {
        val json = printSettingsAdapter.toJson(settings)
        context.yaseenDataStore.edit { prefs ->
            prefs[Keys.GLOBAL_PRINT_SETTINGS] = json
        }
    }

    suspend fun resetGlobalPrintSettings() {
        saveGlobalPrintSettings(PrintSettings())
    }

    suspend fun getLanguageOnce(): AppLanguage = languageFlow.first()
    suspend fun getThemeModeOnce(): ThemeMode = themeModeFlow.first()
    suspend fun getGlobalPrintSettingsOnce(): PrintSettings = globalPrintSettingsFlow.first()
}
