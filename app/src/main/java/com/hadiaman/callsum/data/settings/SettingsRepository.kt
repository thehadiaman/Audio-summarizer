package com.hadiaman.callsum.data.settings

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.hadiaman.callsum.domain.model.AppSettings
import com.hadiaman.callsum.domain.model.GeminiModels
import com.hadiaman.callsum.domain.model.SummaryLanguages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val cipher: SecretCipher,
) {
    /** Never exposes the API key itself — only whether one is set. */
    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            hasApiKey = prefs[Keys.API_KEY] != null,
            model = prefs[Keys.MODEL] ?: GeminiModels.DEFAULT,
            summaryLanguage = prefs[Keys.SUMMARY_LANGUAGE] ?: SummaryLanguages.DEFAULT,
            autoSummarize = prefs[Keys.AUTO_SUMMARIZE] ?: true,
            watchedFolderUri = prefs[Keys.WATCHED_FOLDER],
            watchedFolderSince = prefs[Keys.WATCHED_FOLDER_SINCE] ?: 0,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun apiKey(): String? {
        val stored = dataStore.data.first()[Keys.API_KEY] ?: return null
        return withContext(Dispatchers.IO) { cipher.decrypt(stored) }
    }

    suspend fun setApiKey(key: String) {
        val encrypted = withContext(Dispatchers.IO) { cipher.encrypt(key.trim()) }
        dataStore.edit { it[Keys.API_KEY] = encrypted }
    }

    suspend fun clearApiKey() {
        dataStore.edit { it.remove(Keys.API_KEY) }
    }

    suspend fun setModel(model: String) {
        dataStore.edit { it[Keys.MODEL] = model.trim() }
    }

    suspend fun setSummaryLanguage(language: String) {
        dataStore.edit { it[Keys.SUMMARY_LANGUAGE] = language }
    }

    suspend fun setAutoSummarize(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_SUMMARIZE] = enabled }
    }

    suspend fun setWatchedFolder(uri: String?, linkedAt: Long) {
        dataStore.edit {
            if (uri == null) {
                it.remove(Keys.WATCHED_FOLDER)
                it.remove(Keys.WATCHED_FOLDER_SINCE)
            } else {
                it[Keys.WATCHED_FOLDER] = uri
                it[Keys.WATCHED_FOLDER_SINCE] = linkedAt
            }
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    private object Keys {
        val API_KEY = stringPreferencesKey("api_key_encrypted")
        val MODEL = stringPreferencesKey("model")
        val SUMMARY_LANGUAGE = stringPreferencesKey("summary_language")
        val AUTO_SUMMARIZE = booleanPreferencesKey("auto_summarize")
        val WATCHED_FOLDER = stringPreferencesKey("watched_folder_uri")
        val WATCHED_FOLDER_SINCE = longPreferencesKey("watched_folder_since")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    }
}
