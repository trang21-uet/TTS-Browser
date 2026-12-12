package com.trangnx.ttsbrowser.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.ui.common.AppCard
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.common.EmptyState
import com.trangnx.ttsbrowser.ui.theme.Spacing
import com.trangnx.ttsbrowser.ui.theme.StepNumberSize

private val STEPS = listOf(R.string.library_empty_step_1, R.string.library_empty_step_2, R.string.library_empty_step_3)

/** No stories yet: what the library is for, the three steps to save one, and "Mở trình duyệt". */
@Composable
internal fun LibraryEmptyState(onOpenBrowser: () -> Unit, modifier: Modifier = Modifier) {
    EmptyState(
        message = stringResource(R.string.library_empty),
        modifier = modifier,
        title = stringResource(R.string.library_empty_title),
        icon = Icons.AutoMirrored.Outlined.MenuBook,
        actionLabel = stringResource(R.string.library_empty_action),
        onAction = onOpenBrowser,
        actionVariant = ButtonVariant.Primary,
    ) {
        AppCard(
            Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.md),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                STEPS.forEachIndexed { index, step -> StepRow(index + 1, stringResource(step)) }
            }
        }
    }
}

@Composable
private fun StepRow(number: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Box(
            Modifier.size(StepNumberSize).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                number.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
