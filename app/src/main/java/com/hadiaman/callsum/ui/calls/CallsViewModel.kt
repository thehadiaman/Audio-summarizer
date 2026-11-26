package com.hadiaman.callsum.ui.calls

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hadiaman.callsum.data.repository.CallRepository
import com.hadiaman.callsum.data.settings.SettingsRepository
import com.hadiaman.callsum.domain.model.CallRecording
import com.hadiaman.callsum.work.SummaryQueue
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CallsUiState(
    val query: String = "",
    val calls: List<CallRecording> = emptyList(),
    val hasApiKey: Boolean = true,
    val loading: Boolean = true,
)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class CallsViewModel @Inject constructor(
    private val calls: CallRepository,
    private val queue: SummaryQueue,
    settings: SettingsRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")

    val uiState: StateFlow<CallsUiState> = combine(
        query,
        query.debounce(200).flatMapLatest { calls.observeCalls(it) },
        settings.settings,
    ) { query, results, prefs ->
        CallsUiState(query = query, calls = results, hasApiKey = prefs.hasApiKey, loading = false)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CallsUiState())

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun summarize(callId: Long) {
        viewModelScope.launch { queue.enqueue(callId, replace = true) }
    }
}
