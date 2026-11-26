package com.hadiaman.callsum.ui.calls

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hadiaman.callsum.R
import com.hadiaman.callsum.domain.model.CallRecording
import com.hadiaman.callsum.ui.components.EmptyState
import com.hadiaman.callsum.ui.util.Formatters
import java.time.LocalDate

/** MIME types offered by the "Import" file picker. */
val AUDIO_MIME_TYPES = arrayOf("audio/*", "application/ogg", "video/3gpp")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallsScreen(
    snackbarHostState: SnackbarHostState,
    onOpenCall: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onImport: (List<Uri>) -> Unit,
    viewModel: CallsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), onImport)
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings))
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { picker.launch(AUDIO_MIME_TYPES) },
                icon = { Icon(Icons.Rounded.UploadFile, contentDescription = null) },
                text = { Text(stringResource(R.string.import_calls)) },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        CallsList(
            state = state,
            contentPadding = padding,
            onQueryChange = viewModel::onQueryChange,
            onOpenCall = onOpenCall,
            onSummarize = viewModel::summarize,
            onOpenSettings = onOpenSettings,
            onImport = { picker.launch(AUDIO_MIME_TYPES) },
        )
    }
}

@Composable
private fun CallsList(
    state: CallsUiState,
    contentPadding: PaddingValues,
    onQueryChange: (String) -> Unit,
    onOpenCall: (Long) -> Unit,
    onSummarize: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onImport: () -> Unit,
) {
    val todayLabel = stringResource(R.string.today)
    val yesterdayLabel = stringResource(R.string.yesterday)
    val groups = remember(state.calls) { groupByDay(state.calls, todayLabel, yesterdayLabel) }
    val showSearch = state.calls.isNotEmpty() || state.query.isNotEmpty()
    // Nothing to show until the first query returns; composing early would anchor scroll to a placeholder.
    if (state.loading) return

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Always-present first item: LazyColumn keeps scroll anchored to it, so new calls appear
        // below the search field instead of pushing the view around.
        item(key = "header") {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!state.hasApiKey) ApiKeyBanner(onOpenSettings)
                if (showSearch) SearchField(state.query, onQueryChange)
            }
        }
        when {
            state.calls.isEmpty() && state.query.isEmpty() -> item(key = "empty") {
                EmptyState(
                    icon = Icons.Rounded.GraphicEq,
                    title = stringResource(R.string.empty_title),
                    body = stringResource(R.string.empty_body),
                    action = { Button(onClick = onImport) { Text(stringResource(R.string.empty_action)) } },
                )
            }
            state.calls.isEmpty() -> item(key = "no-results") {
                EmptyState(
                    icon = Icons.Rounded.SearchOff,
                    title = stringResource(R.string.no_results, state.query),
                    body = "",
                )
            }
        }
        groups.forEach { (label, calls) ->
            item(key = "day-$label") {
                Text(
                    label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 20.dp, top = 8.dp).animateItem(),
                )
            }
            items(calls, key = { it.id }) { call ->
                CallCard(
                    call = call,
                    onClick = { onOpenCall(call.id) },
                    onSummarize = { onSummarize(call.id) },
                    modifier = Modifier.padding(horizontal = 16.dp).animateItem(),
                )
            }
        }
        item(key = "fab-spacer") { Spacer(Modifier.height(80.dp)) }
    }
}

private fun groupByDay(calls: List<CallRecording>, today: String, yesterday: String): List<Pair<String, List<CallRecording>>> {
    val now = LocalDate.now()
    return calls
        .groupBy { Formatters.localDate(it.recordedAt) }
        .map { (date, items) -> Formatters.dayLabel(date, now, today, yesterday) to items }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(stringResource(R.string.search_calls), maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.clear_search))
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    )
}

@Composable
private fun ApiKeyBanner(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiary) {
                Icon(
                    Icons.Rounded.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiary,
                    modifier = Modifier.padding(8.dp),
                )
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(stringResource(R.string.api_key_banner_title), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.api_key_banner_body), style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.api_key_banner_action)) }
        }
    }
}
