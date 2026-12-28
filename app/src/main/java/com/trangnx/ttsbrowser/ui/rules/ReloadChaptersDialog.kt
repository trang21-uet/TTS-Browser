package com.trangnx.ttsbrowser.ui.rules

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ButtonVariant

/** Page rules changed: asks whether to read the [count] downloaded chapters they are for again. */
@Composable
internal fun ReloadChaptersDialog(count: Int, onReload: () -> Unit, onKeep: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.rules_reload_title, count)) },
        text = { Text(stringResource(R.string.rules_reload_message)) },
        confirmButton = { AppButton(stringResource(R.string.rules_reload), onReload) },
        dismissButton = { AppButton(stringResource(R.string.rules_reload_keep), onKeep, variant = ButtonVariant.Text) },
    )
}
