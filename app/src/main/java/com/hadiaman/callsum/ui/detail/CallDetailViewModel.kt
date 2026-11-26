package com.hadiaman.callsum.ui.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.hadiaman.callsum.data.repository.CallRepository
import com.hadiaman.callsum.data.settings.SettingsRepository
import com.hadiaman.callsum.domain.model.CallRecording
import com.hadiaman.callsum.ui.navigation.CallRoute
import com.hadiaman.callsum.work.SummaryQueue
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface CallDetailUiState {
    data object Loading : CallDetailUiState
    data object Missing : CallDetailUiState
    data class Loaded(val call: CallRecording) : CallDetailUiState
}

@HiltViewModel
class CallDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val calls: CallRepository,
    private val queue: SummaryQueue,
    settings: SettingsRepository,
) : ViewModel() {

    private val callId = savedStateHandle.toRoute<CallRoute>().id

    val uiState: StateFlow<CallDetailUiState> = calls.observeCall(callId)
        .map { call -> if (call == null) CallDetailUiState.Missing else CallDetailUiState.Loaded(call) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CallDetailUiState.Loading)

    val defaultLanguage: StateFlow<String?> = settings.settings
        .map { it.summaryLanguage }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** (Re-)summarise; [language] overrides the Settings language for this call. */
    fun summarize(language: String? = null) {
        viewModelScope.launch { queue.enqueue(callId, replace = true, summaryLanguage = language) }
    }

    fun delete() {
        queue.cancel(callId)
        // The screen pops immediately, clearing viewModelScope; finish the delete regardless.
        viewModelScope.launch { withContext(NonCancellable) { calls.delete(callId) } }
    }
}
