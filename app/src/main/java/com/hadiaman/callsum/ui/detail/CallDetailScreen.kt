package com.hadiaman.callsum.ui.detail

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hadiaman.callsum.R
import com.hadiaman.callsum.domain.model.CallRecording
import com.hadiaman.callsum.domain.model.CallStatus
import com.hadiaman.callsum.domain.model.SummaryLanguages
import com.hadiaman.callsum.ui.components.EmptyState
import com.hadiaman.callsum.ui.util.Formatters
import com.hadiaman.callsum.ui.util.toShareText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallDetailScreen(
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    viewModel: CallDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val defaultLanguage by viewModel.defaultLanguage.collectAsStateWithLifecycle()
    val call = (state as? CallDetailUiState.Loaded)?.call
    var showDelete by remember { mutableStateOf(false) }
    var showLanguages by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            DetailTopBar(
                call = call,
                onBack = onBack,
                onSummariseAgain = { showLanguages = true },
                onDelete = { showDelete = true },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                CallDetailUiState.Loading -> Unit
                CallDetailUiState.Missing -> EmptyState(
                    icon = Icons.Rounded.Delete,
                    title = stringResource(R.string.call_not_found),
                    body = "",
                )
                is CallDetailUiState.Loaded -> CallDetailContent(call!!, onSummarise = { viewModel.summarize() })
            }
        }
    }

    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            icon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
            title = { Text(stringResource(R.string.delete_call_title)) },
            text = { Text(stringResource(R.string.delete_call_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showDelete = false
                    viewModel.delete()
                    onBack()
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (showLanguages) {
        LanguageDialog(
            initial = call?.summary?.summaryLanguage ?: defaultLanguage ?: SummaryLanguages.DEFAULT,
            onDismiss = { showLanguages = false },
            onConfirm = { language ->
                showLanguages = false
                viewModel.summarize(language)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DetailTopBar(
    call: CallRecording?,
    onBack: () -> Unit,
    onSummariseAgain: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    val keyPointsLabel = stringResource(R.string.share_key_points)
    val actionItemsLabel = stringResource(R.string.share_action_items)
    val footer = stringResource(R.string.share_footer)
    val shareTitle = stringResource(R.string.share_summary)

    TopAppBar(
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
            }
        },
        title = {
            if (call != null) {
                Column {
                    Text(call.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(Formatters.dateTime(call.recordedAt), call.durationMs?.let(Formatters::duration))
                            .joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        actions = {
            val summary = call?.summary
            if (summary != null) {
                IconButton(onClick = {
                    val text = summary.toShareText(keyPointsLabel, actionItemsLabel, footer)
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
                    context.startActivity(Intent.createChooser(send, shareTitle))
                }) { Icon(Icons.Rounded.Share, contentDescription = shareTitle) }
            }
            if (call != null) {
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.more_options))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.summarise_again)) },
                            leadingIcon = { Icon(Icons.Rounded.Translate, contentDescription = null) },
                            enabled = !call.status.isInProgress,
                            onClick = {
                                menuOpen = false
                                onSummariseAgain()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete_call)) },
                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun CallDetailContent(call: CallRecording, onSummarise: () -> Unit) {
    val player = rememberAudioPlayer(call.localPath, call.durationMs)
    val summary = call.summary
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    val activeLine = if (summary != null && player.hasStarted) {
        activeLineIndex(summary.transcript, player.positionMs)
    } else {
        -1
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        item(key = "player") { AudioPlayerCard(player, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }
        item(key = "status") { StatusPanel(call, onSummarise, Modifier.padding(horizontal = 16.dp)) }
        if (summary != null) {
            stickyHeader(key = "tabs") {
                Column {
                    val selected = MaterialTheme.colorScheme.primary
                    val unselected = MaterialTheme.colorScheme.onSurfaceVariant
                    PrimaryTabRow(selectedTabIndex = tab) {
                        Tab(
                            selected = tab == 0,
                            onClick = { tab = 0 },
                            text = { Text(stringResource(R.string.tab_summary)) },
                            selectedContentColor = selected,
                            unselectedContentColor = unselected,
                        )
                        Tab(
                            selected = tab == 1,
                            onClick = { tab = 1 },
                            text = { Text(stringResource(R.string.tab_transcript, summary.transcript.size)) },
                            selectedContentColor = selected,
                            unselectedContentColor = unselected,
                        )
                    }
                    HorizontalDivider()
                }
            }
            if (tab == 0) {
                summaryItems(summary)
            } else {
                transcriptItems(summary.transcript, activeLine, onSeek = { ms -> player.seekTo(ms, play = true) })
            }
        }
    }
}

@Composable
private fun StatusPanel(call: CallRecording, onSummarise: () -> Unit, modifier: Modifier = Modifier) {
    val retrying = call.status == CallStatus.QUEUED && call.errorMessage != null
    when {
        call.status.isInProgress -> Card(modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    when {
                        retrying -> stringResource(R.string.progress_retrying, call.errorMessage.orEmpty())
                        call.status == CallStatus.UPLOADING -> stringResource(R.string.progress_uploading)
                        call.status == CallStatus.ANALYZING -> stringResource(R.string.progress_analyzing)
                        else -> stringResource(R.string.progress_queued)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        call.status == CallStatus.FAILED -> Card(
            modifier.fillMaxWidth().padding(vertical = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(stringResource(R.string.summary_failed), style = MaterialTheme.typography.titleSmall)
                    Text(call.errorMessage.orEmpty(), style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = onSummarise) { Text(stringResource(R.string.retry)) }
            }
        }
        call.summary == null -> Card(modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.not_summarised_title), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.not_summarised_body), style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onSummarise) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                    Text(stringResource(R.string.summarise), Modifier.padding(start = 8.dp))
                }
            }
        }
    }
}

@Composable
private fun LanguageDialog(initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var selected by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.summarise_again)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                items(SummaryLanguages.OPTIONS) { language ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = language == selected, role = Role.RadioButton) { selected = language }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = language == selected, onClick = null)
                        Text(language, Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(selected) }) { Text(stringResource(R.string.summarise)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
