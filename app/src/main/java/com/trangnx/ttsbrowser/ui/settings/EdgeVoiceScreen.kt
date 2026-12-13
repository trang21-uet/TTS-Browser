package com.trangnx.ttsbrowser.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.ui.common.LoadingState
import com.trangnx.ttsbrowser.ui.common.NoticeCard
import com.trangnx.ttsbrowser.ui.common.SubScreenTopBar
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** One Edge voice: its id in [SpeechSettings.EDGE_VOICES], display name and gender. */
private data class EdgeVoiceOption(val id: String, @StringRes val name: Int, @StringRes val gender: Int)

private val EDGE_VOICE_OPTIONS = listOf(
    EdgeVoiceOption(SpeechSettings.EDGE_VOICES[0], R.string.settings_voice_hoaimy, R.string.settings_voice_female),
    EdgeVoiceOption(SpeechSettings.EDGE_VOICES[1], R.string.settings_voice_namminh, R.string.settings_voice_male),
)

/** "Hoài My · giọng nữ" for the Settings "Giọng đọc" row. */
@Composable
internal fun edgeVoiceSummary(voice: String): String {
    val option = edgeVoiceOption(voice)
    return stringResource(R.string.settings_voice_summary, stringResource(option.name), stringResource(option.gender).lowercase())
}

/** "Hoài My": the voice's name alone, for "Edge TTS · Hoài My" in the reader's menu. */
@Composable
internal fun edgeVoiceName(voice: String): String = stringResource(edgeVoiceOption(voice).name)

private fun edgeVoiceOption(voice: String) = EDGE_VOICE_OPTIONS.firstOrNull { it.id == voice } ?: EDGE_VOICE_OPTIONS.first()

/**
 * Sub-screen of Settings for the Edge voice: where the text goes, then the Vietnamese voices.
 * Saving locks the rows; a failed save shows a snackbar. The reader picks the new voice up on
 * its next sentence through the settings flow.
 */
@Composable
fun EdgeVoiceScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val saveError = stringResource(R.string.settings_save_error)
    LaunchedEffect(viewModel, saveError) {
        viewModel.saveFailures.collect { snackbar.showSnackbar(saveError) }
    }
    Scaffold(
        // The parent tab's padding already covers the system bars.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            SubScreenTopBar(stringResource(R.string.settings_voice_row), onBack, subtitle = stringResource(R.string.settings_engine_edge))
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val current = settings
        if (current == null) {
            LoadingState(Modifier.padding(padding))
        } else {
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                    .padding(horizontal = Spacing.lg, vertical = Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                NoticeCard(stringResource(R.string.settings_edge_privacy), icon = Icons.Outlined.Shield)
                SettingsGroup(stringResource(R.string.settings_edge_voice)) {
                    Column(Modifier.selectableGroup()) {
                        EDGE_VOICE_OPTIONS.forEach { option ->
                            ChoiceRow(
                                stringResource(option.name), stringResource(option.gender),
                                selected = current.edgeVoice == option.id, enabled = !saving,
                            ) { viewModel.setVoice(option.id) }
                        }
                    }
                }
            }
        }
    }
}
