package com.trangnx.ttsbrowser.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechSettings

/** Server address, token, voice list and cloning; shown only while VieNeu is the voice source. */
@Composable
internal fun VieneuSettingsSection(
    settings: SpeechSettings,
    enabled: Boolean,
    viewModel: VieneuSettingsViewModel = viewModel(factory = VieneuSettingsViewModel.Factory),
) {
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val voices by viewModel.voices.collectAsStateWithLifecycle()
    var showClone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(settings.vieneuServer) { viewModel.refreshVoices() }

    Card(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.settings_vieneu_privacy), Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
    }
    ServerFields(settings, enabled && connection != ConnectionState.Checking, viewModel::saveAndCheck)
    when (val state = connection) {
        ConnectionState.Idle -> Unit
        ConnectionState.Checking -> LinearProgressIndicator(Modifier.fillMaxWidth())
        is ConnectionState.Connected -> StatusText(stringResource(R.string.vieneu_connected, state.backend))
        is ConnectionState.Failed -> StatusText(state.message.text(), isError = true)
    }
    Column(Modifier.selectableGroup()) {
        SectionTitle(stringResource(R.string.settings_vieneu_voice))
        when (val state = voices) {
            VoiceListState.Idle -> StatusText(stringResource(R.string.vieneu_voices_need_server))
            VoiceListState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 8.dp))
            // The connection check above already shows the same failure.
            is VoiceListState.Failed -> if (connection !is ConnectionState.Failed) StatusText(state.message.text(), isError = true)
            is VoiceListState.Loaded -> state.voices.forEach { voice ->
                val hint = if (voice.cloned) stringResource(R.string.vieneu_voice_cloned) else voice.description
                ChoiceRow(voice.name, hint, settings.vieneuVoice == voice.name, enabled) { viewModel.selectVoice(voice.name) }
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { showClone = true }, enabled = enabled && voices is VoiceListState.Loaded) {
            Text(stringResource(R.string.vieneu_clone_open))
        }
        TextButton(onClick = viewModel::refreshVoices, enabled = voices != VoiceListState.Loading) {
            Text(stringResource(R.string.vieneu_voices_refresh))
        }
    }
    if (showClone) {
        VieneuCloneDialog(viewModel, onClose = { showClone = false })
    }
}

@Composable
private fun ServerFields(settings: SpeechSettings, enabled: Boolean, onSave: (String, String) -> Unit) {
    var url by rememberSaveable(settings.vieneuServer.baseUrl) { mutableStateOf(settings.vieneuServer.baseUrl) }
    var token by rememberSaveable(settings.vieneuServer.token) { mutableStateOf(settings.vieneuServer.token) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionTitle(stringResource(R.string.settings_vieneu_server))
        OutlinedTextField(
            value = url, onValueChange = { url = it }, enabled = enabled, singleLine = true,
            label = { Text(stringResource(R.string.vieneu_url_label)) },
            placeholder = { Text(stringResource(R.string.vieneu_url_placeholder)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = token, onValueChange = { token = it }, enabled = enabled, singleLine = true,
            label = { Text(stringResource(R.string.vieneu_token_label)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(onClick = { onSave(url, token) }, enabled = enabled && url.isNotBlank()) {
            Text(stringResource(R.string.vieneu_check))
        }
    }
}

@Composable
internal fun StatusText(text: String, isError: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun VieneuMessage.text(): String = serverText ?: stringResource(res)
