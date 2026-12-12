package com.trangnx.ttsbrowser.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.trangnx.ttsbrowser.BuildConfig
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.theme.Spacing
import com.trangnx.ttsbrowser.update.GithubRelease

/** "A newer version exists". Downloading continues in [UpdateBanner] after the dialog closes. */
@Composable
fun UpdateDialog(release: GithubRelease, onDownload: () -> Unit, onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val notes = GithubRelease.displayNotes(release.notes)
    val version = release.version.toString()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.update_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                Text(
                    release.apkSize?.let { stringResource(R.string.update_dialog_version_size, version, it / BYTES_PER_MB, BuildConfig.VERSION_NAME) }
                        ?: stringResource(R.string.update_dialog_version, version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (notes.isNotEmpty()) {
                    // Only the notes scroll, so the buttons stay on screen whatever the changelog length.
                    Text(
                        notes,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
                            .heightIn(max = NOTES_MAX_HEIGHT)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = Spacing.md, vertical = Spacing.md),
                    )
                }
            }
        },
        confirmButton = {
            if (release.apkUrl != null) {
                AppButton(stringResource(R.string.update_dialog_download), onDownload)
            } else {
                AppButton(stringResource(R.string.update_dialog_open_page), onClick = {
                    uriHandler.openUri(release.pageUrl)
                    onDismiss()
                })
            }
        },
        dismissButton = { AppButton(stringResource(R.string.update_dialog_later), onDismiss, variant = ButtonVariant.Text) },
    )
}

private const val BYTES_PER_MB = 1024f * 1024f
private val NOTES_MAX_HEIGHT = 220.dp
