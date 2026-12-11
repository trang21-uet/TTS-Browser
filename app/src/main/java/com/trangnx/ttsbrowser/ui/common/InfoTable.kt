package com.trangnx.ttsbrowser.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trangnx.ttsbrowser.ui.theme.Hairline
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** One row of an [InfoTable]: a short [label] and its [value]. */
data class InfoRow(val label: String, val value: String)

/**
 * Two-column label–value table for facts about one thing (a story's source and progress, a voice,
 * an app version). Label left in muted ink, value right-aligned; rows split by hairlines. Each row
 * is read by TalkBack as one item. For lists of many things use rows/cards, not this.
 */
@Composable
fun InfoTable(rows: List<InfoRow>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        rows.forEachIndexed { index, row ->
            if (index > 0) HorizontalDivider(thickness = Hairline, color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().padding(vertical = Spacing.md).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    row.label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.widthIn(max = 160.dp).padding(end = Spacing.lg),
                )
                Text(
                    row.value,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
