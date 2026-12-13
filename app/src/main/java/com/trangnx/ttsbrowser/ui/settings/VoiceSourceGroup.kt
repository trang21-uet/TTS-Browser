package com.trangnx.ttsbrowser.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.data.settings.SpeechSettings

/**
 * "Nguồn giọng đọc": only which TTS server reads, then one "Giọng đọc" row showing the voice in
 * use. Picking a voice happens on that source's own screen (Android TTS settings, the Edge
 * sub-screen, VieNeu), never spread out in Settings.
 */
@Composable
internal fun VoiceSourceGroup(
    settings: SpeechSettings,
    enabled: Boolean,
    onEngine: (SpeechEngine) -> Unit,
    onOpenEdge: () -> Unit,
    onOpenVieneu: () -> Unit,
    onSystemVoiceSettingsClosed: () -> Unit,
) {
    SettingsGroup(stringResource(R.string.settings_speech_engine)) {
        Column(Modifier.selectableGroup()) {
            EngineRow(R.string.settings_engine_system, R.string.settings_system_hint, SpeechEngine.System, settings, enabled, onEngine)
            EngineRow(R.string.settings_engine_edge, R.string.settings_edge_hint, SpeechEngine.Edge, settings, enabled, onEngine)
            EngineRow(R.string.settings_engine_vieneu, R.string.settings_vieneu_hint, SpeechEngine.VieNeu, settings, enabled, onEngine)
        }
        SettingsDivider()
        val label = stringResource(R.string.settings_voice_row)
        when (settings.engine) {
            SpeechEngine.System -> SystemVoiceSettingsRow(
                label, stringResource(R.string.settings_system_voice_hint), Icons.Outlined.Mic, onSystemVoiceSettingsClosed,
            )
            SpeechEngine.Edge -> SubScreenRow(label, edgeVoiceSummary(settings.edgeVoice), Icons.Outlined.Mic, onClick = onOpenEdge)
            SpeechEngine.VieNeu -> SubScreenRow(
                label,
                settings.vieneuVoice.ifBlank { stringResource(R.string.settings_vieneu_no_voice) },
                Icons.Outlined.Mic,
                onClick = onOpenVieneu,
            )
        }
    }
}

@Composable
private fun EngineRow(
    label: Int,
    hint: Int,
    engine: SpeechEngine,
    settings: SpeechSettings,
    enabled: Boolean,
    onEngine: (SpeechEngine) -> Unit,
) {
    ChoiceRow(stringResource(label), stringResource(hint), settings.engine == engine, enabled) { onEngine(engine) }
}

/** Short name of each source, for "Điều chỉnh giọng đọc · <nguồn>". */
internal fun SpeechEngine.shortLabel(): Int = when (this) {
    SpeechEngine.System -> R.string.settings_engine_system
    SpeechEngine.Edge -> R.string.settings_engine_edge_short
    SpeechEngine.VieNeu -> R.string.settings_engine_vieneu
}
