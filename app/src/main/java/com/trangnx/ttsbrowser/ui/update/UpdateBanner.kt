package com.trangnx.ttsbrowser.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.theme.Hairline
import com.trangnx.ttsbrowser.ui.theme.Spacing
import com.trangnx.ttsbrowser.update.UpdateController
import com.trangnx.ttsbrowser.update.UpdateState

/** Slim strip for the download that outlives the dialog: progress while it runs, "Cài đặt" once done. */
@Composable
fun UpdateBanner(controller: UpdateController, modifier: Modifier = Modifier) {
    val state by controller.state.collectAsStateWithLifecycle()
    when (val current = state) {
        is UpdateState.Downloading -> {
            val progress by controller.progress.collectAsStateWithLifecycle()
            val version = current.release.version.toString()
            BannerStrip(
                message = progress?.let { stringResource(R.string.update_banner_downloading, version, (it * 100).toInt()) }
                    ?: stringResource(R.string.update_banner_downloading_unknown, version),
                progress = { progress },
                showProgress = true,
                actionLabel = stringResource(R.string.update_banner_cancel),
                actionVariant = ButtonVariant.Text,
                onAction = controller::cancelDownload,
                onDismiss = null,
                modifier = modifier,
            )
        }
        is UpdateState.Ready -> if (!current.bannerDismissed) {
            BannerStrip(
                message = stringResource(R.string.update_banner_ready, current.release.version.toString()),
                progress = { null },
                showProgress = false,
                actionLabel = stringResource(R.string.update_banner_install),
                actionVariant = ButtonVariant.Tonal,
                onAction = controller::install,
                onDismiss = controller::dismissBanner,
                modifier = modifier,
            )
        }
        else -> Unit
    }
}

/**
 * Strip in the mini player's place: the message, then an optional Text "Ẩn" and the action
 * ([actionVariant]: Tonal "Cài đặt", or Text "Hủy" while downloading); a progress line under it.
 */
@Composable
private fun BannerStrip(
    message: String,
    progress: () -> Float?,
    showProgress: Boolean,
    actionLabel: String,
    actionVariant: ButtonVariant,
    onAction: () -> Unit,
    onDismiss: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.secondaryContainer) {
        Column {
            HorizontalDivider(thickness = Hairline, color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.padding(start = Spacing.lg, end = Spacing.sm, top = Spacing.xs, bottom = Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                if (onDismiss != null) {
                    AppButton(stringResource(R.string.update_banner_hide), onDismiss, variant = ButtonVariant.Text)
                }
                AppButton(actionLabel, onAction, variant = actionVariant)
            }
            if (showProgress) {
                val value = progress()
                if (value == null) LinearProgressIndicator(Modifier.fillMaxWidth()) else LinearProgressIndicator(progress = { value }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
