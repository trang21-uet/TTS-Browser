package com.trangnx.ttsbrowser.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.trangnx.ttsbrowser.R

/** Reading comfort: whether toolbars slide away while scrolling down. */
@Composable
fun ReadingSettingsSection(autoHideBars: Boolean, enabled: Boolean, onAutoHideBars: (Boolean) -> Unit) {
    SettingsGroup(stringResource(R.string.settings_reading_title)) {
        SwitchRow(
            stringResource(R.string.settings_auto_hide_bars),
            stringResource(R.string.settings_auto_hide_bars_hint),
            autoHideBars, enabled, onAutoHideBars,
        )
    }
}
