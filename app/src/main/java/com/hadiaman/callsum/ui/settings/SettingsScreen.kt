package com.hadiaman.callsum.ui.settings

import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hadiaman.callsum.BuildConfig
import com.hadiaman.callsum.R
import com.hadiaman.callsum.domain.model.AppSettings
import com.hadiaman.callsum.domain.model.GeminiModels
import com.hadiaman.callsum.domain.model.SummaryLanguages

private const val AI_STUDIO_KEYS_URL = "https://aistudio.google.com/apikey"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val settings by viewModel.state.collectAsStateWithLifecycle()
    val keyCheck by viewModel.keyCheck.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        val prefs = settings ?: return@Scaffold
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
        ) {
            SectionTitle(R.string.settings_gemini)
            ApiKeyCard(prefs.hasApiKey, keyCheck, viewModel::saveApiKey, viewModel::clearApiKey)
            ModelField(prefs.model, viewModel::setModel)
            LanguageField(prefs.summaryLanguage, viewModel::setSummaryLanguage)

            SectionTitle(R.string.settings_import)
            ListItem(
                supportingContent = { Text(stringResource(R.string.auto_summarise_hint)) },
                trailingContent = { Switch(checked = prefs.autoSummarize, onCheckedChange = viewModel::setAutoSummarize) },
            ) { Text(stringResource(R.string.auto_summarise)) }
            FolderItem(prefs, viewModel)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SectionTitle(R.string.settings_appearance)
                ListItem(
                    trailingContent = { Switch(checked = prefs.dynamicColor, onCheckedChange = viewModel::setDynamicColor) },
                ) { Text(stringResource(R.string.dynamic_color)) }
            }

            SectionTitle(R.string.settings_privacy)
            ListItem(leadingContent = { Icon(Icons.Rounded.Lock, contentDescription = null) }) {
                Text(stringResource(R.string.privacy_body), style = MaterialTheme.typography.bodyMedium)
            }
            Text(
                stringResource(R.string.version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun SectionTitle(title: Int) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp),
    )
}

@Composable
private fun ApiKeyCard(hasKey: Boolean, keyCheck: KeyCheck, onSave: (String) -> Unit, onClear: () -> Unit) {
    val keyState = rememberTextFieldState()
    val key = keyState.text.toString().trim()
    var visible by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val uriHandler = LocalUriHandler.current
    val save = {
        onSave(key)
        keyState.clearText()
        focus.clearFocus()
    }

    OutlinedCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.api_key), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(if (hasKey) R.string.api_key_saved else R.string.api_key_missing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (hasKey) TextButton(onClick = onClear) { Text(stringResource(R.string.remove)) }
            }
            OutlinedSecureTextField(
                state = keyState,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(stringResource(R.string.api_key_hint)) },
                textObfuscationMode = if (visible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onKeyboardAction = { if (key.isNotBlank()) save() },
                trailingIcon = {
                    IconButton(onClick = { visible = !visible }) {
                        Icon(
                            if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = stringResource(if (visible) R.string.api_key_hide else R.string.api_key_show),
                        )
                    }
                },
            )
            KeyCheckLine(keyCheck)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = save, enabled = key.isNotBlank()) { Text(stringResource(R.string.save)) }
                OutlinedButton(onClick = { uriHandler.openUri(AI_STUDIO_KEYS_URL) }) {
                    Text(stringResource(R.string.get_api_key))
                    Icon(
                        Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.padding(start = 6.dp).size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyCheckLine(keyCheck: KeyCheck) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        when (keyCheck) {
            KeyCheck.Idle -> return@Row
            KeyCheck.Checking -> {
                CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.key_checking), style = MaterialTheme.typography.bodySmall)
            }
            KeyCheck.Valid -> {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                Text(stringResource(R.string.key_valid), style = MaterialTheme.typography.bodySmall, color = colors.primary)
            }
            is KeyCheck.Invalid -> {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = colors.error, modifier = Modifier.size(18.dp))
                Text(
                    stringResource(R.string.key_invalid, keyCheck.message),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.error,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelField(model: String, onModelChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var text by remember(model) { mutableStateOf(model) }
    val focus = LocalFocusManager.current

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(stringResource(R.string.model)) },
            supportingText = { Text(stringResource(R.string.model_hint)) },
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                onModelChange(text)
                focus.clearFocus()
                expanded = false
            }),
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            GeminiModels.SUGGESTED.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        text = option
                        onModelChange(option)
                        expanded = false
                        focus.clearFocus()
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageField(language: String, onLanguageChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        OutlinedTextField(
            value = language,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.summary_language)) },
            supportingText = { Text(stringResource(R.string.summary_language_hint)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            SummaryLanguages.OPTIONS.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onLanguageChange(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun FolderItem(prefs: AppSettings, viewModel: SettingsViewModel) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        uri?.let(viewModel::linkFolder)
    }
    val folderName = prefs.watchedFolderUri?.let { folderLabel(it) }
    ListItem(
        leadingContent = { Icon(Icons.Rounded.Folder, contentDescription = null) },
        supportingContent = {
            Column {
                Text(folderName ?: stringResource(R.string.recorder_folder_none), color = MaterialTheme.colorScheme.primary)
                Text(stringResource(R.string.recorder_folder_hint), style = MaterialTheme.typography.bodySmall)
            }
        },
    ) { Text(stringResource(R.string.recorder_folder)) }
    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { picker.launch(null) }) { Text(stringResource(R.string.choose_folder)) }
        if (folderName != null) TextButton(onClick = viewModel::unlinkFolder) { Text(stringResource(R.string.unlink_folder)) }
    }
}

/** "content://…/tree/primary%3ARecordings%2FCall" → "Recordings/Call". */
private fun folderLabel(uri: String): String =
    runCatching { DocumentsContract.getTreeDocumentId(uri.toUri()).substringAfter(':').ifEmpty { "/" } }
        .getOrDefault(uri)

