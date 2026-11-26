package com.hadiaman.callsum.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hadiaman.callsum.data.remote.GeminiClient
import com.hadiaman.callsum.data.remote.GeminiException
import com.hadiaman.callsum.data.settings.SettingsRepository
import com.hadiaman.callsum.domain.model.AppSettings
import com.hadiaman.callsum.work.FolderWatch
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

sealed interface KeyCheck {
    data object Idle : KeyCheck
    data object Checking : KeyCheck
    data object Valid : KeyCheck
    data class Invalid(val message: String) : KeyCheck
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val folderWatch: FolderWatch,
    private val gemini: GeminiClient,
    private val clock: Clock,
) : ViewModel() {

    val state: StateFlow<AppSettings?> =
        settings.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _keyCheck = MutableStateFlow<KeyCheck>(KeyCheck.Idle)
    val keyCheck: StateFlow<KeyCheck> = _keyCheck.asStateFlow()

    /** Saves the key (encrypted) right away, then checks it with a cheap API call. */
    fun saveApiKey(key: String) {
        if (key.isBlank()) return
        viewModelScope.launch {
            settings.setApiKey(key)
            _keyCheck.value = KeyCheck.Checking
            _keyCheck.value = try {
                gemini.verifyKey(key.trim())
                KeyCheck.Valid
            } catch (e: GeminiException) {
                KeyCheck.Invalid(e.message.orEmpty())
            }
        }
    }

    fun clearApiKey() {
        _keyCheck.value = KeyCheck.Idle
        viewModelScope.launch { settings.clearApiKey() }
    }

    fun setModel(model: String) {
        if (model.isNotBlank()) viewModelScope.launch { settings.setModel(model) }
    }

    fun setSummaryLanguage(language: String) = viewModelScope.launch { settings.setSummaryLanguage(language) }

    fun setAutoSummarize(enabled: Boolean) = viewModelScope.launch { settings.setAutoSummarize(enabled) }

    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { settings.setDynamicColor(enabled) }

    /** Keeps read access to the folder across reboots, then starts watching it. */
    fun linkFolder(uri: Uri) {
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        viewModelScope.launch {
            settings.current().watchedFolderUri?.let { releaseFolder(it) }
            settings.setWatchedFolder(uri.toString(), clock.millis())
            folderWatch.start()
        }
    }

    fun unlinkFolder() {
        viewModelScope.launch {
            folderWatch.stop()
            settings.current().watchedFolderUri?.let { releaseFolder(it) }
            settings.setWatchedFolder(null, 0)
        }
    }

    private fun releaseFolder(uri: String) {
        runCatching {
            context.contentResolver.releasePersistableUriPermission(uri.toUri(), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
