package com.trangnx.ttsbrowser.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.repo.StoryEditions
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.download.ChapterDownloader
import com.trangnx.ttsbrowser.download.DownloadVoice
import com.trangnx.ttsbrowser.extraction.Edition
import com.trangnx.ttsbrowser.text.ChapterNumbers
import com.trangnx.ttsbrowser.tts.vieneu.VieneuVoice
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.AppTextField
import com.trangnx.ttsbrowser.ui.common.ClearFocusWhenImeHides
import com.trangnx.ttsbrowser.ui.common.MenuField
import com.trangnx.ttsbrowser.ui.common.MenuGroup
import com.trangnx.ttsbrowser.ui.common.MenuOption
import com.trangnx.ttsbrowser.ui.theme.NumberEntryWidth
import com.trangnx.ttsbrowser.ui.theme.Spacing

private const val DEFAULT_COUNT = 20
private const val MAX_DIGITS = 4

/** The typed chapter count when it is a number the downloader accepts, else null. */
internal fun downloadCountOf(text: String): Int? = text.toIntOrNull()?.takeIf { it in 1..ChapterDownloader.MAX_CHAPTERS }

/**
 * Asks how many chapters to download from [start], and which voice
 * makes their audio, and the edition when the story has several (starting with the one being read). The voice starts with the one playback uses, from [settings]; [downloaded] chapters of the
 * story are stored already and are not loaded again. [queues]: another download runs, this one will wait. A bottom sheet that stays above the keyboard.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadChaptersSheet(
    start: DownloadStart,
    downloaded: Int,
    settings: SpeechSettings,
    vieneuVoices: List<VieneuVoice>,
    editions: StoryEditions,
    queues: Boolean,
    onDismiss: () -> Unit,
    onDownload: (Int, DownloadVoice?, String?) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf((start.suggestedCount ?: DEFAULT_COUNT).toString()) }
    var voice by remember { mutableStateOf(DownloadVoice.from(settings)) }
    var edition by rememberSaveable { mutableStateOf(editions.current) }
    val count = downloadCountOf(text)
    val max = ChapterDownloader.MAX_CHAPTERS
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = MaterialTheme.shapes.large.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.xl, end = Spacing.xl, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            // The count is the only field here: closing the keyboard ends the edit and drops the outline.
            ClearFocusWhenImeHides()
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(R.string.download_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    startLine(start),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                FieldLabel(stringResource(R.string.download_count))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    AppTextField(
                        value = text,
                        onValueChange = { value -> text = value.filter(Char::isDigit).take(MAX_DIGITS) },
                        modifier = Modifier.width(NumberEntryWidth),
                        isError = count == null,
                        focusOutline = true,
                        textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    )
                    Text(
                        if (count == null) stringResource(R.string.download_count_invalid, max) else stringResource(R.string.download_count_hint, max),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (count == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (downloaded > 0) {
                    Text(
                        stringResource(R.string.download_existing, downloaded),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (editions.known.size > 1) EditionField(editions.known, edition) { edition = it }
            DownloadVoiceSection(voice, settings, vieneuVoices) { voice = it }
            AppButton(
                text = count?.let { stringResource(if (queues) R.string.download_enqueue else R.string.download_start, it) } ?: stringResource(R.string.download_start_empty),
                onClick = { count?.let { onDownload(it, voice, edition) } },
                enabled = count != null,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun EditionField(known: List<Edition>, selected: String?, onSelect: (String) -> Unit) {
    val options = known.map { MenuOption(it.path, it.label) }
    MenuField(
        label = stringResource(R.string.download_edition),
        selected = options.firstOrNull { it.key == selected } ?: MenuOption("", stringResource(R.string.download_edition_linked)),
        groups = listOf(MenuGroup(title = null, options = options)),
        onSelect = { onSelect(it.key) },
    )
}

/** "Thanh Vân kiếm khách · bắt đầu từ Ch. 476", or the chapter's title when it names no number. */
@Composable
private fun startLine(start: DownloadStart): String {
    val number = ChapterNumbers.of(start.chapterTitle, start.chapterUrl)
    return if (start.chapterTitle.isEmpty() && number == null) {
        stringResource(R.string.download_from_next, start.bookTitle)
    } else if (number != null) {
        stringResource(R.string.download_from, start.bookTitle, number)
    } else {
        stringResource(R.string.download_from_title, start.bookTitle, start.chapterTitle)
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
