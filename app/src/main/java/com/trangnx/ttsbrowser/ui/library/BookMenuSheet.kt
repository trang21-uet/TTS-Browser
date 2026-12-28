package com.trangnx.ttsbrowser.ui.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.db.BookWithProgress
import com.trangnx.ttsbrowser.ui.common.OptionsSheet
import com.trangnx.ttsbrowser.ui.common.OptionsSheetRow

/**
 * A story's menu in the library, laid out like the reader's "Tùy chọn": the story's title as the
 * heading, then label-only rows that act in place. Every row closes the sheet first.
 */
@Composable
internal fun BookMenuSheet(item: BookWithProgress, actions: BookActions, onDismiss: () -> Unit) {
    val run: (() -> Unit) -> () -> Unit = { action -> { onDismiss(); action() } }
    OptionsSheet(item.book.title, onDismiss) {
        if (item.progress != null) {
            val label = if (actions.hasNew) R.string.library_download_new else R.string.download_title
            OptionsSheetRow(stringResource(label), Icons.Outlined.Download, onClick = run(actions.onDownload))
        }
        actions.onDeleteDownloads?.let {
            OptionsSheetRow(stringResource(R.string.download_delete), Icons.Outlined.DeleteSweep, onClick = run(it))
        }
        if (item.book.completed) {
            OptionsSheetRow(stringResource(R.string.library_unmark_completed), Icons.Outlined.RemoveDone, onClick = run(actions.onToggleCompleted))
        } else {
            OptionsSheetRow(stringResource(R.string.library_mark_completed), Icons.Outlined.DoneAll, onClick = run(actions.onToggleCompleted))
        }
        OptionsSheetRow(stringResource(R.string.library_cover_change), Icons.Outlined.Image, onClick = run(actions.onChangeCover))
        if (item.book.coverFile != null) {
            OptionsSheetRow(stringResource(R.string.library_cover_clear), Icons.Outlined.HideImage, onClick = run(actions.onClearCover))
        }
        OptionsSheetRow(stringResource(R.string.library_delete_confirm), Icons.Outlined.Delete, onClick = run(actions.onDelete))
    }
}
