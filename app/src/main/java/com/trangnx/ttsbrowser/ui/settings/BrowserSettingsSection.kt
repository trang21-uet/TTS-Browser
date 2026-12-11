package com.trangnx.ttsbrowser.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.trangnx.ttsbrowser.R

/** Browser options: blocking requests to ad and tracker hosts. */
@Composable
fun BrowserSettingsSection(adBlockEnabled: Boolean, enabled: Boolean, onAdBlockEnabled: (Boolean) -> Unit) {
    SettingsGroup(stringResource(R.string.settings_browser_title)) {
        SwitchRow(
            stringResource(R.string.settings_ad_block),
            stringResource(R.string.settings_ad_block_hint),
            adBlockEnabled, enabled, onAdBlockEnabled,
        )
    }
}
