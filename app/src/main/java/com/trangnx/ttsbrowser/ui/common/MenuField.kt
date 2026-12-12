package com.trangnx.ttsbrowser.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.ui.theme.MenuMaxHeight
import com.trangnx.ttsbrowser.ui.theme.MinRowHeight
import com.trangnx.ttsbrowser.ui.theme.Spacing

/**
 * One choice of a [MenuField]. [title] is the first line ("Hoài My · Edge TTS"), [detail] the second
 * (speed, pitch or what the choice does), [tag] a short note in the menu such as "Giọng clone".
 */
data class MenuOption(val key: String, val title: String, val detail: String? = null, val tag: String? = null)

/** A titled block of options in the menu; [title] null for a group without heading. */
data class MenuGroup(val title: String?, val options: List<MenuOption>)

/**
 * Picks one option out of grouped ones when a radio list would make a dialog too long. The row
 * (≥ [MinRowHeight], tappable as a whole) shows the [selected] option on two lines and a chevron;
 * the menu drops down under it, groups have headings, and the selected option is tinted
 * primaryContainer with "Đang dùng" and bold. The menu is at most [MenuMaxHeight] tall and scrolls beyond.
 */
@Composable
fun MenuField(
    label: String,
    selected: MenuOption,
    groups: List<MenuGroup>,
    onSelect: (MenuOption) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    var rowWidth by remember { mutableIntStateOf(0) }
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinRowHeight)
                    .onSizeChanged { rowWidth = it.width }
                    .background(colors.surfaceContainerHighest, MaterialTheme.shapes.small)
                    .clickable(enabled = enabled, role = Role.DropdownList, onClickLabel = label) { expanded = true }
                    .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                OptionLines(selected, Modifier.weight(1f))
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = colors.onSurfaceVariant)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                // Capped like the mockup's menu: a long VieNeu voice list scrolls instead of filling the screen.
                modifier = Modifier
                    .width(with(LocalDensity.current) { rowWidth.toDp() })
                    .heightIn(max = MenuMaxHeight),
            ) {
                groups.forEach { group -> MenuGroupItems(group, selected.key) { expanded = false; onSelect(it) } }
            }
        }
    }
}

@Composable
private fun MenuGroupItems(group: MenuGroup, selectedKey: String, onSelect: (MenuOption) -> Unit) {
    val colors = MaterialTheme.colorScheme
    if (group.title != null) {
        Text(
            group.title,
            style = MaterialTheme.typography.labelMedium,
            color = colors.primary,
            modifier = Modifier
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
                .semantics { heading() },
        )
    }
    group.options.forEach { option ->
        val isSelected = option.key == selectedKey
        val badge = if (isSelected) stringResource(R.string.menu_field_current) else option.tag
        // The menu opens scrolled to the choice in use, which may sit below a capped menu's fold.
        val bringIntoView = remember { BringIntoViewRequester() }
        if (isSelected) LaunchedEffect(Unit) { bringIntoView.bringIntoView() }
        DropdownMenuItem(
            text = { OptionLines(option, bold = isSelected) },
            onClick = { onSelect(option) },
            trailingIcon = badge?.let {
                {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    )
                }
            },
            // Default 48 dp items, as in the mockup: the closed row stays MinRowHeight tall.
            modifier = Modifier
                .bringIntoViewRequester(bringIntoView)
                .then(if (isSelected) Modifier.background(colors.primaryContainer) else Modifier),
        )
    }
}

@Composable
private fun OptionLines(option: MenuOption, modifier: Modifier = Modifier, bold: Boolean = true) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            option.title,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (option.detail != null) {
            Text(
                option.detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
