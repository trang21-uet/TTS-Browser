package com.trangnx.ttsbrowser.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.trangnx.ttsbrowser.ui.common.AppCard
import com.trangnx.ttsbrowser.ui.theme.Hairline
import com.trangnx.ttsbrowser.ui.theme.MinRowHeight
import com.trangnx.ttsbrowser.ui.theme.Spacing

/**
 * One settings group: a paper card with a heading (and an optional [hint] under it). Rows inside
 * reach to the card's inner edge so the selected row's tint and touch area span the full width.
 */
@Composable
internal fun SettingsGroup(title: String?, hint: String? = null, content: @Composable ColumnScope.() -> Unit) {
    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(Spacing.sm)) {
        if (title != null) {
            Column(Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs)) {
                SectionTitle(title)
                if (hint != null) HintText(hint)
            }
        }
        content()
    }
}

@Composable
internal fun SectionTitle(label: String) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.semantics { heading() },
    )
}

@Composable
internal fun HintText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Radio row; the selected one is tinted like a chosen chip. */
@Composable
internal fun ChoiceRow(
    label: String,
    hint: String?,
    selected: Boolean,
    enabled: Boolean,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    SettingsRow(
        Modifier
            .clip(MaterialTheme.shapes.small)
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick),
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled)
        RowText(label, hint)
        trailing?.invoke()
    }
}

/** Hairline between a group's choices and the row that opens a sub-screen. */
@Composable
internal fun SettingsDivider() {
    HorizontalDivider(Modifier.padding(vertical = Spacing.xs), thickness = Hairline, color = MaterialTheme.colorScheme.outlineVariant)
}

/**
 * A row that opens a sub-screen or a guide, e.g. the VieNeu settings. Without [chevron] it is an
 * action row that does its thing in place (the reader's "Lưu truyện").
 */
@Composable
internal fun SubScreenRow(
    label: String,
    hint: String?,
    icon: ImageVector? = null,
    chevron: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    SettingsRow(
        Modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else DISABLED_ALPHA),
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        RowText(label, hint)
        if (chevron) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Material's disabled content alpha. */
private const val DISABLED_ALPHA = 0.38f

/** On/off setting; the whole row toggles. */
@Composable
internal fun SwitchRow(label: String, hint: String?, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    SettingsRow(
        Modifier
            .clip(MaterialTheme.shapes.small)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
    ) {
        RowText(label, hint)
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun SettingsRow(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().heightIn(min = MinRowHeight).padding(horizontal = Spacing.sm, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        content = content,
    )
}

@Composable
private fun RowScope.RowText(label: String, hint: String?) {
    Column(Modifier.weight(1f)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        if (hint != null) HintText(hint)
    }
}
