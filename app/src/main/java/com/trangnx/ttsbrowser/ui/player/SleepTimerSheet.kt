package com.trangnx.ttsbrowser.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.playback.SleepTimerState
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.theme.Hairline
import com.trangnx.ttsbrowser.ui.theme.MinRowHeight
import com.trangnx.ttsbrowser.ui.theme.Spacing
import com.trangnx.ttsbrowser.ui.theme.TimerCellHeight

private val DURATIONS_MIN = listOf(15, 30, 45, 60)

/**
 * Picks the sleep timer: a status line (time left, and how it ends), a grid of 15/30/45/60 minutes,
 * "Hết chương" with its description, and "Tắt hẹn giờ" while one runs. A pick closes the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepTimerSheet(
    state: SleepTimerState,
    onMinutes: (Int) -> Unit,
    onEndOfChapter: () -> Unit,
    onOff: () -> Unit,
    onDismiss: () -> Unit,
) {
    val pick: (() -> Unit) -> () -> Unit = { action -> { action(); onDismiss() } }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = MaterialTheme.shapes.large.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.xl, end = Spacing.xl, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    stringResource(R.string.sleep_timer),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    statusLine(state),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val chosen = (state as? SleepTimerState.Countdown)?.minutes
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                DURATIONS_MIN.forEach { minutes ->
                    TimerChoice(
                        selected = chosen == minutes,
                        onClick = pick { onMinutes(minutes) },
                        modifier = Modifier.weight(1f).heightIn(min = TimerCellHeight),
                    ) {
                        // "15" over "phút": stays whole at large system font sizes.
                        Column(
                            Modifier.fillMaxWidth().wrapContentHeight().padding(Spacing.xs),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(minutes.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(stringResource(R.string.sleep_timer_minute_unit), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
            val endOfChapter = state == SleepTimerState.EndOfChapter
            TimerChoice(
                selected = endOfChapter,
                onClick = pick(onEndOfChapter),
                modifier = Modifier.fillMaxWidth().heightIn(min = MinRowHeight),
            ) {
                Row(
                    Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.sleep_timer_end_of_chapter),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            stringResource(R.string.sleep_timer_end_of_chapter_description),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (endOfChapter) Icon(Icons.Filled.Check, contentDescription = null)
                }
            }
            if (state != SleepTimerState.Off) {
                AppButton(
                    text = stringResource(R.string.sleep_timer_off),
                    onClick = pick(onOff),
                    variant = ButtonVariant.Text,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

@Composable
private fun statusLine(state: SleepTimerState): String = when (state) {
    SleepTimerState.Off -> stringResource(R.string.sleep_timer_how_it_ends)
    is SleepTimerState.Countdown -> stringResource(R.string.sleep_timer_status_remaining, rememberMinutesLeft(state))
    SleepTimerState.EndOfChapter -> stringResource(R.string.sleep_timer_status_end_of_chapter)
}

/** A choice of the sheet: `primaryContainer` when it is the running timer, else paper with a hairline. */
@Composable
private fun TimerChoice(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.semantics { role = Role.RadioButton },
        shape = MaterialTheme.shapes.medium,
        color = if (selected) colors.primaryContainer else colors.surfaceContainerLow,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        border = if (selected) null else BorderStroke(Hairline, colors.outlineVariant),
        content = content,
    )
}
