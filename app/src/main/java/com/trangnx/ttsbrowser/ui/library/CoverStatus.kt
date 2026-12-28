package com.trangnx.ttsbrowser.ui.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.download.UnseenChapters
import com.trangnx.ttsbrowser.ui.common.MaxFontScale
import com.trangnx.ttsbrowser.ui.theme.CoverTickSize
import com.trangnx.ttsbrowser.ui.theme.FixedSpaceMaxFontScale
import com.trangnx.ttsbrowser.ui.theme.Spacing

/**
 * The cover's top-left corner: a double tick on a [completed] story; otherwise how many chapters are new while there are any, else a green tick when the
 * newest chapter is read or downloaded. A story whose newest chapter is not known has the tick when it has
 * [downloaded] chapters.
 */
@Composable
internal fun CoverStatus(completed: Boolean, unseen: UnseenChapters?, downloaded: Int, modifier: Modifier = Modifier) {
    when {
        completed -> CompletedTick(modifier)
        unseen != null && unseen.count > 0 -> NewCountBadge(unseen, modifier)
        unseen?.upToDate == true -> CoverTick(stringResource(R.string.library_up_to_date), modifier)
        downloaded > 0 -> CoverTick(stringResource(R.string.library_has_downloads), modifier)
    }
}

/** "3" or "30+" on a pill as tall as the tick it stands in for. */
@Composable
private fun NewCountBadge(unseen: UnseenChapters, modifier: Modifier) {
    val description = newChaptersText(unseen)
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
    ) {
        Box(Modifier.defaultMinSize(CoverTickSize, CoverTickSize).padding(horizontal = Spacing.xs), contentAlignment = Alignment.Center) {
            MaxFontScale(FixedSpaceMaxFontScale) {
                Text(
                    if (unseen.atLeast) "${unseen.count}+" else "${unseen.count}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

/** Light on a filled disc: the thin double tick could not be made out straight on a busy cover. */
@Composable
private fun CompletedTick(modifier: Modifier) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiary, modifier = modifier) {
        Icon(
            Icons.Filled.DoneAll,
            contentDescription = stringResource(R.string.library_completed),
            tint = MaterialTheme.colorScheme.onTertiary,
            modifier = Modifier.padding(Spacing.xs).size(CoverTickSize - Spacing.xs),
        )
    }
}

@Composable
private fun CoverTick(description: String, modifier: Modifier) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, modifier = modifier) {
        Icon(
            Icons.Filled.CheckCircle,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(CoverTickSize),
        )
    }
}
