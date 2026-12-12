package com.trangnx.ttsbrowser.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.common.NoticeCard
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerSize
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerStroke
import com.trangnx.ttsbrowser.ui.theme.MinTouchTarget
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** Pairing with the PC, voice list with demos and cloning; the body of [VieneuSettingsScreen]. */
@Composable
internal fun VieneuSettingsSection(
    settings: SpeechSettings,
    enabled: Boolean,
    viewModel: VieneuSettingsViewModel = viewModel(factory = VieneuSettingsViewModel.Factory),
) {
    val connection by viewModel.connection.collectAsStateWithLifecycle()
    val voices by viewModel.voices.collectAsStateWithLifecycle()
    val demo by viewModel.demo.collectAsStateWithLifecycle()
    var showClone by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(settings.vieneuServer) { viewModel.refreshVoices() }

    NoticeCard(stringResource(R.string.settings_vieneu_privacy))
    SettingsGroup(stringResource(R.string.settings_vieneu_server)) {
        ServerFields(settings, connection, enabled, viewModel::connect, viewModel::cancelConnect)
    }
    SettingsGroup(stringResource(R.string.settings_vieneu_voice)) {
        Column(Modifier.selectableGroup()) {
            when (val state = voices) {
                VoiceListState.Idle -> PaddedStatus(stringResource(R.string.vieneu_voices_need_server))
                VoiceListState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(Spacing.sm))
                // The connection check above already shows the same failure.
                is VoiceListState.Failed ->
                    if (connection !is ConnectionState.Failed) PaddedStatus(state.message.text(), isError = true)
                is VoiceListState.Loaded -> state.voices.forEach { voice ->
                    val hint = if (voice.cloned) stringResource(R.string.vieneu_voice_cloned) else voice.description
                    ChoiceRow(
                        voice.name, hint, settings.vieneuVoice == voice.name, enabled,
                        trailing = { DemoButton(voice.name, demo, viewModel::playDemo) },
                    ) { viewModel.selectVoice(voice.name) }
                    (demo as? DemoState.Failed)?.takeIf { it.voice == voice.name }?.let {
                        PaddedStatus(it.message.text(), isError = true)
                    }
                }
            }
        }
        FlowRow(
            Modifier.padding(Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            AppButton(
                stringResource(R.string.vieneu_clone_open),
                onClick = { showClone = true },
                variant = ButtonVariant.Secondary,
                icon = Icons.Outlined.Add,
                enabled = enabled && voices is VoiceListState.Loaded,
            )
            AppButton(
                stringResource(R.string.vieneu_voices_refresh),
                onClick = viewModel::refreshVoices,
                variant = ButtonVariant.Text,
                icon = Icons.Outlined.Refresh,
                enabled = voices != VoiceListState.Loading,
            )
        }
    }
    if (showClone) {
        VieneuCloneDialog(viewModel, onClose = { showClone = false })
    }
}

@Composable
private fun PaddedStatus(text: String, isError: Boolean = false) {
    Box(Modifier.padding(Spacing.sm)) { StatusText(text, isError) }
}

@Composable
private fun DemoButton(voice: String, demo: DemoState, onPlay: (String) -> Unit) {
    val label = stringResource(R.string.vieneu_demo_play, voice)
    if (demo is DemoState.Loading && demo.voice == voice) {
        Box(Modifier.size(MinTouchTarget).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(InlineSpinnerSize), strokeWidth = InlineSpinnerStroke)
        }
    } else {
        IconButton(onClick = { onPlay(voice) }) { Icon(Icons.Outlined.PlayCircle, contentDescription = label) }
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
