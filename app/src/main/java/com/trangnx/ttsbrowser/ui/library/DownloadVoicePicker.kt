package com.trangnx.ttsbrowser.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.download.DownloadVoice
import com.trangnx.ttsbrowser.tts.TtsEngine
import com.trangnx.ttsbrowser.ui.settings.SpeechSlider

/**
 * Which voice the download makes audio with ([choice] null: text only). Speed and pitch show only for
 * voices that bake them into the audio; VieNeu voices show only when its server lists them.
 */
@Composable
fun DownloadVoicePicker(
    choice: DownloadVoice?,
    settings: SpeechSettings,
    vieneuVoices: List<String>,
    onChoice: (DownloadVoice?) -> Unit,
) {
    // Edge speed is per engine: keep playback's own when Edge is what plays, otherwise start at normal.
    val edgeRate = if (settings.engine == SpeechEngine.Edge) settings.rate else 1f
    val edgePitch = if (settings.engine == SpeechEngine.Edge) settings.pitch else 1f
    val vieneu = if (settings.engine == SpeechEngine.VieNeu) (listOf(settings.vieneuVoice) + vieneuVoices).distinct() else vieneuVoices
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.download_voice), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VoiceChip(stringResource(R.string.download_voice_none), choice == null) { onChoice(null) }
            SpeechSettings.EDGE_VOICES.zip(listOf(R.string.settings_voice_hoaimy, R.string.settings_voice_namminh)).forEach { (voice, label) ->
                VoiceChip(stringResource(label), choice?.engine == SpeechEngine.Edge && choice.voice == voice) {
                    val keep = choice?.takeIf { it.engine == SpeechEngine.Edge }
                    onChoice(DownloadVoice(SpeechEngine.Edge, voice, keep?.rate ?: edgeRate, keep?.pitch ?: edgePitch))
                }
            }
            vieneu.forEach { voice ->
                val label = if (voice.isBlank()) stringResource(R.string.download_voice_vieneu_default) else voice
                VoiceChip(label, choice?.engine == SpeechEngine.VieNeu && choice.voice == voice) {
                    onChoice(DownloadVoice(SpeechEngine.VieNeu, voice))
                }
            }
        }
        if (choice != null && choice.bakesSpeed) {
            SpeechSlider(choice.rate, choice.engine, true, TtsEngine.MIN_RATE..TtsEngine.MAX_RATE, R.string.reader_rate) {
                onChoice(choice.copy(rate = it))
            }
            SpeechSlider(choice.pitch, choice.engine, true, TtsEngine.MIN_PITCH..TtsEngine.MAX_PITCH, R.string.settings_pitch) {
                onChoice(choice.copy(pitch = it))
            }
        }
        val hint = when {
            choice == null -> R.string.download_voice_none_hint
            choice.matches(settings) -> R.string.download_voice_hint
            else -> R.string.download_voice_mismatch
        }
        Text(stringResource(hint), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun VoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}
