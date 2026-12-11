package com.trangnx.ttsbrowser.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.AppTheme

/**
 * Light, dark, or following the device; applies to the whole app at once. Radio rows rather than a
 * segmented control so the labels never get cut at large font sizes.
 */
@Composable
fun AppearanceSettingsSection(theme: AppTheme, enabled: Boolean, onTheme: (AppTheme) -> Unit) {
    SettingsGroup(stringResource(R.string.settings_appearance_title)) {
        Column(Modifier.selectableGroup()) {
            AppTheme.entries.forEach { option ->
                ChoiceRow(stringResource(option.label), null, option == theme, enabled) { onTheme(option) }
            }
        }
    }
}

private val AppTheme.label: Int
    get() = when (this) {
        AppTheme.System -> R.string.settings_theme_system
        AppTheme.Light -> R.string.settings_theme_light
        AppTheme.Dark -> R.string.settings_theme_dark
    }
