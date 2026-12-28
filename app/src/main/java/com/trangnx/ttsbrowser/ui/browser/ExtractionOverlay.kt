package com.trangnx.ttsbrowser.ui.browser

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import com.trangnx.ttsbrowser.extraction.PageScriptRunner
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.theme.Spacing
import kotlinx.coroutines.delay

private const val PICK_POLL_MS = 500L

/** Progress can read 100 before the page is done, or a redirect can follow: wait for loading to stay finished. */
private const val LOAD_SETTLE_MS = 700L

/**
 * "Đọc" pill over the page plus what it opens: picker bar, failure dialog (a successful extraction
 * opens the reader, see [ExtractionViewModel.openReader]). Also runs requests the reader left for this page.
 */
@Composable
fun BoxScope.ExtractionOverlay(
    viewModel: ExtractionViewModel,
    runner: PageScriptRunner,
    pageUrl: String,
    isLoading: Boolean,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val request by viewModel.request.collectAsStateWithLifecycle()

    LaunchedEffect(pageUrl) { viewModel.onPageUrlChanged(runner, pageUrl) }
    LaunchedEffect(request, pageUrl, isLoading) {
        // Restarted (so cancelled) whenever loading resumes or the URL changes during the wait.
        if (request is PageRequest.Pick && !isLoading) delay(LOAD_SETTLE_MS)
        viewModel.handleRequest(runner, pageUrl, isLoading)
    }

    when (val current = state) {
        is ExtractionUiState.Picking -> {
            LaunchedEffect(Unit) {
                // Sequential: the next poll starts only after the previous one returned.
                while (true) {
                    delay(PICK_POLL_MS)
                    viewModel.pollPick(runner)
                }
            }
            ElementPickerBar(
                state = current,
                onScope = viewModel::setPickScope,
                onExpand = { viewModel.expandPick(runner) },
                onExclude = { viewModel.excludePick(runner, pageUrl) },
                onTake = { viewModel.confirmPick(runner, pageUrl) },
                onClose = { if (current.excluded > 0) viewModel.finishPicking(runner, pageUrl) else viewModel.cancelPick(runner) },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
        else -> ReadFab(
            extracting = current == ExtractionUiState.Extracting,
            onClick = { viewModel.extract(runner, pageUrl) },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = Spacing.md),
        )
    }

    (state as? ExtractionUiState.Failed)?.let { failed ->
        ExtractionFailedDialog(
            reason = failed.reason,
            onPick = { viewModel.startPicking(runner, pageUrl) },
            onDismiss = viewModel::dismiss,
        )
    }
}

/** Floating pill just above the address bar; spins in place while the page is being read. */
@Composable
private fun ReadFab(extracting: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AppButton(
        text = stringResource(R.string.extract_read),
        onClick = onClick,
        modifier = modifier,
        variant = ButtonVariant.Tonal,
        icon = Icons.Outlined.AutoStories,
        loading = extracting,
    )
}

@Composable
private fun ExtractionFailedDialog(reason: ExtractionResult.Reason, onPick: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.extract_failed_title)) },
        text = { Text(stringResource(reason.message) + "\n\n" + stringResource(R.string.extract_failed_hint)) },
        confirmButton = { TextButton(onClick = onPick) { Text(stringResource(R.string.extract_pick_manual)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}
