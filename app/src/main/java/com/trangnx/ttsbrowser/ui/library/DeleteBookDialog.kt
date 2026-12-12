package com.trangnx.ttsbrowser.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.db.BookWithProgress
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.downloads.sizeLabel
import com.trangnx.ttsbrowser.ui.theme.Spacing

/**
 * Asks before removing [item] from the library: names the story, says the saved position goes and the web
 * page stays, and, when [downloaded] chapters are stored, that they and their audio ([audioBytes]; null while
 * it is being measured) go too.
 */
@Composable
internal fun DeleteBookDialog(
    item: BookWithProgress,
    downloaded: Int,
    audioBytes: Long?,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.library_delete_title, item.book.title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(stringResource(R.string.library_delete_message), style = MaterialTheme.typography.bodyLarge)
                if (downloaded > 0) DownloadsWarning(downloadsText(downloaded, audioBytes))
            }
        },
        confirmButton = { AppButton(stringResource(R.string.library_delete_confirm), onClick = onDelete, variant = ButtonVariant.Destructive) },
        dismissButton = { AppButton(stringResource(R.string.action_keep), onClick = onDismiss, variant = ButtonVariant.Text) },
    )
}

@Composable
private fun downloadsText(downloaded: Int, audioBytes: Long?): String = when {
    audioBytes == null -> stringResource(R.string.library_delete_downloads_audio, downloaded, stringResource(R.string.library_delete_size_pending))
    audioBytes > 0 -> stringResource(R.string.library_delete_downloads_audio, downloaded, sizeLabel(LocalContext.current, audioBytes))
    else -> stringResource(R.string.library_delete_downloads, downloaded)
}

@Composable
private fun DownloadsWarning(text: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().background(colors.errorContainer, MaterialTheme.shapes.small).padding(horizontal = Spacing.md, vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = colors.onErrorContainer)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.onErrorContainer)
    }
}
