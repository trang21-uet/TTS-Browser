package com.trangnx.ttsbrowser.ui.reader

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.LayersClear
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.ui.common.OptionsSheet
import com.trangnx.ttsbrowser.ui.common.OptionsSheetRow

/** What the reader's "Tùy chọn" sheet shows and does; a null action hides its row. */
internal class ReaderMenuContent(
    val saved: Boolean,
    val onSave: () -> Unit,
    /** Null while the story is not saved: downloads belong to a saved story. */
    val onDownload: (() -> Unit)?,
    val onOpenPage: () -> Unit,
    /** The edition being read, by name; null while the story has only one. */
    val edition: String?,
    val onEdition: () -> Unit,
    /** Only while the browser page shows this chapter, where picking happens. */
    val onPickOther: (() -> Unit)?,
    val onClearRule: (() -> Unit)?,
    val onVoice: () -> Unit,
)

/**
 * "Tùy chọn" of the reader: one evenly spaced list of label-only rows. Rows that act in place (save,
 * download, open page) have no chevron; rows that open another screen do. Every row closes the sheet first.
 */
@Composable
internal fun ReaderMenuSheet(content: ReaderMenuContent, onDismiss: () -> Unit) {
    val run: (() -> Unit) -> () -> Unit = { action -> { onDismiss(); action() } }
    OptionsSheet(stringResource(R.string.browser_menu), onDismiss) {
        if (content.saved) {
            OptionsSheetRow(stringResource(R.string.reader_saved_book), Icons.Outlined.BookmarkAdded, enabled = false) {}
        } else {
            OptionsSheetRow(stringResource(R.string.reader_save_book), Icons.Outlined.BookmarkBorder, onClick = run(content.onSave))
        }
        val download = content.onDownload
        OptionsSheetRow(stringResource(R.string.download_title), Icons.Outlined.Download, enabled = download != null, onClick = run(download ?: {}))
        OptionsSheetRow(stringResource(R.string.reader_open_page), Icons.Outlined.Public, onClick = run(content.onOpenPage))
        content.edition?.let {
            OptionsSheetRow(stringResource(R.string.reader_edition_row, it), Icons.Outlined.Translate, chevron = true, onClick = run(content.onEdition))
        }
        content.onPickOther?.let {
            OptionsSheetRow(stringResource(R.string.reader_menu_pick), Icons.Outlined.CropFree, chevron = true, onClick = run(it))
        }
        content.onClearRule?.let {
            OptionsSheetRow(stringResource(R.string.extract_clear_rule), Icons.Outlined.LayersClear, chevron = true, onClick = run(it))
        }
        OptionsSheetRow(stringResource(R.string.settings_voice_row), Icons.Outlined.Mic, chevron = true, onClick = run(content.onVoice))
    }
}
