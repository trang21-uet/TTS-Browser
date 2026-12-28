package com.trangnx.ttsbrowser.ui.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.extraction.RuleScope
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.rules.RuleScopeChips
import com.trangnx.ttsbrowser.ui.theme.Hairline
import com.trangnx.ttsbrowser.ui.theme.Spacing

/**
 * Bottom bar shown while picking on the page: the outlined block can be taken as the chapter ([onTake], ends
 * picking) or left out ([onExclude], goes on), for the chapters of the chosen scope.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ElementPickerBar(
    state: ExtractionUiState.Picking,
    onScope: (RuleScope) -> Unit,
    onExpand: () -> Unit,
    onExclude: () -> Unit,
    onTake: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val picked = state.picked
    Surface(modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        HorizontalDivider(thickness = Hairline, color = MaterialTheme.colorScheme.outlineVariant)
        Column(Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when {
                        state.error != null -> stringResource(state.error.message)
                        picked != null -> stringResource(R.string.picker_picked, picked.label, picked.textLength)
                        state.excluded > 0 -> stringResource(R.string.picker_excluded, state.excluded)
                        else -> stringResource(R.string.picker_hint)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    maxLines = if (state.error != null) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                AppButton(
                    stringResource(if (state.excluded > 0) R.string.picker_done else R.string.picker_cancel),
                    onClose,
                    variant = ButtonVariant.Text,
                )
            }
            // One line in landscape, where the page needs the height.
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                RuleScopeChips(state.scope, onScope)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    AppButton(stringResource(R.string.picker_expand), onExpand, variant = ButtonVariant.Secondary, enabled = picked != null)
                    AppButton(stringResource(R.string.picker_exclude), onExclude, variant = ButtonVariant.Secondary, enabled = picked != null)
                    AppButton(stringResource(R.string.picker_take), onTake, enabled = picked != null)
                }
            }
        }
    }
}

private val PickError.message: Int
    get() = when (this) {
        PickError.NoSelector -> R.string.picker_selector_failed
        PickError.NothingDistinct -> R.string.picker_nothing_distinct
        PickError.CannotSave -> R.string.picker_cannot_save
    }
