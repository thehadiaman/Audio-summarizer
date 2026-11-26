package com.hadiaman.callsum.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hadiaman.callsum.data.importer.CallImporter
import com.hadiaman.callsum.data.importer.ImportResult
import com.hadiaman.callsum.data.settings.SettingsRepository
import com.hadiaman.callsum.domain.model.AppSettings
import com.hadiaman.callsum.work.FolderWatch
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface MainEvent {
    data class ImportFinished(val results: List<ImportResult>) : MainEvent
    data class OpenCall(val callId: Long) : MainEvent
}

/** Activity-scoped: handles shared/opened audio and app-wide one-off events. */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val importer: CallImporter,
    private val folderWatch: FolderWatch,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    val settings: StateFlow<AppSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _events = Channel<MainEvent>(Channel.BUFFERED)
    val events: Flow<MainEvent> = _events.receiveAsFlow()

    init {
        // Pick up recordings made since the app was last opened, without waiting for the periodic scan.
        viewModelScope.launch { if (settingsRepository.current().watchedFolderUri != null) folderWatch.scanNow() }
    }

    fun import(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val results = uris.map { importer.import(it) }
            _events.send(MainEvent.ImportFinished(results))
            when (val single = results.singleOrNull()) {
                is ImportResult.Imported -> _events.send(MainEvent.OpenCall(single.id))
                is ImportResult.Duplicate -> _events.send(MainEvent.OpenCall(single.id))
                else -> Unit
            }
        }
    }

    fun openCall(callId: Long) {
        viewModelScope.launch { _events.send(MainEvent.OpenCall(callId)) }
    }
}
