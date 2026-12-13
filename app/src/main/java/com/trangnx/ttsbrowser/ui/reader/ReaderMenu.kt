package com.trangnx.ttsbrowser.ui.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.LayersClear
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.ui.settings.SettingsDivider
import com.trangnx.ttsbrowser.ui.settings.SubScreenRow
import com.trangnx.ttsbrowser.ui.settings.edgeVoiceName
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** What the reader's "Tùy chọn" sheet shows and does; a null action hides its row. */
internal class ReaderMenuContent(
    val subtitle: String,
    val pageUrl: String,
    val saved: Boolean,
    val onSave: () -> Unit,
    /** Null while the story is not saved: downloads belong to a saved story. */
    val onDownload: (() -> Unit)?,
    val onOpenPage: () -> Unit,
    /** Only while the browser page shows this chapter, where picking happens. */
    val onPickOther: (() -> Unit)?,
    /** Whether this chapter came from a region picked by hand. */
    val usesPickedRegion: Boolean,
    val onClearRule: (() -> Unit)?,
    val speech: SpeechSettings?,
    val onVoice: () -> Unit,
    val onBackgroundGuide: () -> Unit,
)

/**
 * "Tùy chọn" of the reader: a bottom sheet in the app's colors, story and chapter under the title.
 * Rows that act in place (save, download, open page) come first; rows that open another screen
 * follow a hairline and carry a chevron. Every row closes the sheet first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderMenuSheet(content: ReaderMenuContent, onDismiss: () -> Unit) {
    val run: (() -> Unit) -> () -> Unit = { action -> { onDismiss(); action() } }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.large.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = Spacing.md, end = Spacing.md, bottom = Spacing.xl),
        ) {
            Column(Modifier.padding(horizontal = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(R.string.browser_menu),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(content.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (content.saved) {
                SubScreenRow(
                    stringResource(R.string.reader_saved_book), stringResource(R.string.reader_menu_saved_hint),
                    Icons.Outlined.BookmarkAdded, chevron = false, enabled = false,
                ) {}
            } else {
                SubScreenRow(
                    stringResource(R.string.reader_save_book), stringResource(R.string.reader_menu_save_hint),
                    Icons.Outlined.BookmarkBorder, chevron = false, onClick = run(content.onSave),
                )
            }
            val download = content.onDownload
            SubScreenRow(
                stringResource(R.string.download_title),
                stringResource(if (download != null) R.string.reader_menu_download_hint else R.string.reader_menu_download_need_save),
                Icons.Outlined.Download, chevron = false, enabled = download != null,
                onClick = run(download ?: {}),
            )
            SubScreenRow(
                stringResource(R.string.reader_open_page), content.pageUrl.substringAfter("://").removePrefix("www."), Icons.Outlined.Public,
                chevron = false, onClick = run(content.onOpenPage),
            )
            SettingsDivider()
            content.onPickOther?.let {
                val hint = if (content.usesPickedRegion) R.string.extract_source_selector else R.string.reader_menu_pick_hint
                SubScreenRow(stringResource(R.string.reader_menu_pick), stringResource(hint), Icons.Outlined.CropFree, onClick = run(it))
            }
            content.onClearRule?.let {
                SubScreenRow(
                    stringResource(R.string.extract_clear_rule), stringResource(R.string.reader_menu_clear_rule_hint),
                    Icons.Outlined.LayersClear, onClick = run(it),
                )
            }
            SubScreenRow(
                stringResource(R.string.settings_voice_row), voiceSummary(content.speech), Icons.Outlined.Mic,
                onClick = run(content.onVoice),
            )
            SubScreenRow(
                stringResource(R.string.background_guide_title), stringResource(R.string.background_guide_row_hint),
                Icons.Outlined.ScreenLockPortrait, onClick = run(content.onBackgroundGuide),
            )
        }
    }
}

/** "Edge TTS · Hoài My", "VieNeu · <giọng>" or "TTS hệ thống". */
@Composable
private fun voiceSummary(speech: SpeechSettings?): String? = when (speech?.engine) {
    null -> null
    SpeechEngine.System -> stringResource(R.string.settings_engine_system)
    SpeechEngine.Edge -> stringResource(
        R.string.settings_voice_summary, stringResource(R.string.settings_engine_edge_short), edgeVoiceName(speech.edgeVoice),
    )
    SpeechEngine.VieNeu -> stringResource(
        R.string.settings_voice_summary,
        stringResource(R.string.settings_engine_vieneu),
        speech.vieneuVoice.ifBlank { stringResource(R.string.settings_vieneu_no_voice) },
    )
}
