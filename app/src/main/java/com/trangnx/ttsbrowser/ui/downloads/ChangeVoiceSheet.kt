package com.trangnx.ttsbrowser.ui.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.download.ChapterStep
import com.trangnx.ttsbrowser.download.DownloadRun
import com.trangnx.ttsbrowser.download.DownloadVoice
import com.trangnx.ttsbrowser.tts.vieneu.VieneuVoice
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ClearFocusWhenImeHides
import com.trangnx.ttsbrowser.ui.common.OptionsSheet
import com.trangnx.ttsbrowser.ui.library.DownloadVoiceSection
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** Asks which voice [run], stopped while making audio, goes on with; [onContinue] gets it (null: text only). */
@Composable
fun ChangeVoiceSheet(
    run: DownloadRun,
    settings: SpeechSettings,
    vieneuVoices: List<VieneuVoice>,
    onDismiss: () -> Unit,
    onContinue: (DownloadVoice?) -> Unit,
) {
    var voice by remember { mutableStateOf(run.voice) }
    val done = run.chapters.count { it.step == ChapterStep.Done }
    OptionsSheet(stringResource(R.string.download_change_voice), onDismiss) {
        ClearFocusWhenImeHides()
        Column(Modifier.padding(horizontal = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            Text(
                if (done > 0) stringResource(R.string.download_change_voice_kept, run.bookTitle, done) else run.bookTitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DownloadVoiceSection(voice, settings, vieneuVoices) { voice = it }
            AppButton(stringResource(R.string.download_continue), { onContinue(voice) }, Modifier.fillMaxWidth())
        }
    }
}
