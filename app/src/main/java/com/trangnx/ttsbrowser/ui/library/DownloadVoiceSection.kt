package com.trangnx.ttsbrowser.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.download.DownloadVoice
import com.trangnx.ttsbrowser.tts.TtsEngine
import com.trangnx.ttsbrowser.tts.vieneu.VieneuVoice
import com.trangnx.ttsbrowser.ui.common.MenuField
import com.trangnx.ttsbrowser.ui.common.NoticeCard
import com.trangnx.ttsbrowser.ui.common.SliderNumberFormat
import com.trangnx.ttsbrowser.ui.settings.SpeechSlider
import com.trangnx.ttsbrowser.ui.theme.Spacing

/**
 * Which voice the download makes audio with ([choice] null: text only), as a [MenuField]. Speed and
 * pitch show under it only for voices that bake them into the audio; a note says whether playback will
 * use this audio.
 */
@Composable
fun DownloadVoiceSection(
    choice: DownloadVoice?,
    settings: SpeechSettings,
    vieneuVoices: List<VieneuVoice>,
    onChoice: (DownloadVoice?) -> Unit,
) {
    val labels = downloadVoiceLabels()
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        MenuField(
            label = stringResource(R.string.download_voice),
            selected = downloadVoiceSelected(choice, vieneuVoices, labels),
            groups = downloadVoiceGroups(settings, vieneuVoices, choice, labels),
            onSelect = { onChoice(downloadVoiceFor(it.key, choice, settings)) },
        )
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
        NoticeCard(stringResource(hint), icon = null)
    }
}

@Composable
private fun downloadVoiceLabels(): DownloadVoiceLabels {
    val speedPitch = stringResource(R.string.download_voice_speed_pitch)
    return DownloadVoiceLabels(
        textOnlyGroup = stringResource(R.string.download_voice_group_none),
        textOnly = stringResource(R.string.download_voice_none),
        edgeGroup = stringResource(R.string.download_voice_group_edge),
        edgeSource = stringResource(R.string.download_voice_source_edge),
        vieneuGroup = stringResource(R.string.download_voice_group_vieneu),
        vieneuDefault = stringResource(R.string.download_voice_vieneu_default),
        cloned = stringResource(R.string.vieneu_voice_cloned),
        edgeNames = SpeechSettings.EDGE_VOICES.zip(
            listOf(stringResource(R.string.settings_voice_hoaimy), stringResource(R.string.settings_voice_namminh)),
        ).toMap(),
        speedPitch = { rate, pitch ->
            String.format(speedPitch, SliderNumberFormat.format(rate, 1), SliderNumberFormat.format(pitch, 1))
        },
    )
}
