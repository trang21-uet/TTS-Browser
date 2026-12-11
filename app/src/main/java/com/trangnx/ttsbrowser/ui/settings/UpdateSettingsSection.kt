package com.trangnx.ttsbrowser.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.theme.Spacing
import com.trangnx.ttsbrowser.update.AppVersion
import com.trangnx.ttsbrowser.update.UpdateState

/** Installed version, the launch-check switch and the manual check / download / install button. */
@Composable
fun UpdateSettingsSection(
    installed: AppVersion,
    state: UpdateState,
    autoCheck: Boolean,
    enabled: Boolean,
    onAutoCheck: (Boolean) -> Unit,
    onAction: () -> Unit,
) {
    SettingsGroup(
        stringResource(R.string.update_section_title),
        stringResource(R.string.update_current_version, installed.toString()),
    ) {
        SwitchRow(stringResource(R.string.update_auto_check), null, autoCheck, enabled, onAutoCheck)
        AppButton(
            text = when (state) {
                UpdateState.Idle -> stringResource(R.string.update_action_check)
                UpdateState.Checking -> stringResource(R.string.update_action_checking)
                is UpdateState.Available -> stringResource(R.string.update_action_available, state.release.version.toString())
                is UpdateState.Downloading -> stringResource(R.string.update_action_downloading, state.release.version.toString())
                is UpdateState.Ready -> stringResource(R.string.update_action_install, state.release.version.toString())
            },
            onClick = onAction,
            variant = ButtonVariant.Secondary,
            enabled = state !is UpdateState.Checking && state !is UpdateState.Downloading,
            modifier = Modifier.fillMaxWidth().padding(Spacing.sm),
        )
    }
}
