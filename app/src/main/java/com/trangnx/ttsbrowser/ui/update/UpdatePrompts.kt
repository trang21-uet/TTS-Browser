package com.trangnx.ttsbrowser.ui.update

import androidx.annotation.StringRes
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.update.UpdateController
import com.trangnx.ttsbrowser.update.UpdateEvent
import com.trangnx.ttsbrowser.update.UpdateState

/** Launch-time check, the "new version" dialog and the snackbar for update outcomes. */
@Composable
fun UpdatePrompts(controller: UpdateController, snackbar: SnackbarHostState) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val state by controller.state.collectAsStateWithLifecycle()
    val dialogVisible by controller.dialogVisible.collectAsStateWithLifecycle()
    val messages = UpdateEvent.entries.associateWith { stringResource(it.message) }
    LaunchedEffect(controller) { controller.checkOnLaunch() }
    LaunchedEffect(controller, lifecycle, messages) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            controller.events.collect { snackbar.showSnackbar(messages.getValue(it)) }
        }
    }
    val available = state as? UpdateState.Available
    if (dialogVisible && available != null) {
        UpdateDialog(available.release, onDownload = controller::download, onDismiss = controller::dismissDialog)
    }
}

@get:StringRes
private val UpdateEvent.message: Int
    get() = when (this) {
        UpdateEvent.UpToDate -> R.string.update_up_to_date
        UpdateEvent.CheckFailed -> R.string.update_check_failed
        UpdateEvent.DownloadFailed -> R.string.update_download_failed
        UpdateEvent.InstallNeedsPermission -> R.string.update_install_needs_permission
        UpdateEvent.InstallFailed -> R.string.update_install_failed
    }
