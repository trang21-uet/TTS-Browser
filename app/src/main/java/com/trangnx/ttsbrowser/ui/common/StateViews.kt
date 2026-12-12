package com.trangnx.ttsbrowser.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.ui.theme.EmptyStateBadgeSize
import com.trangnx.ttsbrowser.ui.theme.EmptyStateIconSize
import com.trangnx.ttsbrowser.ui.theme.ProgressLineMedium
import com.trangnx.ttsbrowser.ui.theme.Spacing

/*
 * Full-area states shared by every screen: centered, max 320 dp wide so lines stay short, icon in
 * muted ink, title in the serif, message in sans. For a small inline wait (inside a row or button)
 * use a 24 dp CircularProgressIndicator directly, or AppButton(loading = true).
 */

/** Waiting for content that fills the area. [message] only when the wait is long enough to explain. */
@Composable
fun LoadingState(modifier: Modifier = Modifier, message: String? = null) {
    StateLayout(modifier) {
        CircularProgressIndicator(Modifier.size(Spacing.xxxl), strokeWidth = ProgressLineMedium)
        Text(
            message ?: stringResource(R.string.state_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Nothing here yet: an invitation, not an apology. [icon] sits in a round paper badge; [message] says how
 * to fill the space; [content] (steps, for example) goes below it; [actionLabel] with [onAction] offers the
 * first step, as [actionVariant] (Primary when it is the screen's main action).
 */
@Composable
fun EmptyState(
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionVariant: ButtonVariant = ButtonVariant.Tonal,
    content: (@Composable () -> Unit)? = null,
) {
    StateLayout(modifier) {
        if (icon != null) EmptyBadge(icon)
        if (title != null) Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        StateMessage(message)
        content?.invoke()
        if (actionLabel != null && onAction != null) {
            AppButton(actionLabel, onAction, variant = actionVariant)
        }
    }
}

@Composable
private fun EmptyBadge(icon: ImageVector) {
    Box(
        Modifier.size(EmptyStateBadgeSize).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(EmptyStateIconSize))
    }
}

/** Something failed: [message] says what happened and what to do; [onRetry] adds "Thử lại". */
@Composable
fun ErrorState(message: String, modifier: Modifier = Modifier, title: String? = null, onRetry: (() -> Unit)? = null) {
    StateLayout(modifier) {
        StateIcon(Icons.Outlined.ErrorOutline, MaterialTheme.colorScheme.error)
        if (title != null) Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        StateMessage(message)
        if (onRetry != null) {
            AppButton(stringResource(R.string.state_retry), onRetry, variant = ButtonVariant.Secondary, icon = Icons.Outlined.Refresh)
        }
    }
}

@Composable
private fun StateLayout(modifier: Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxSize().padding(Spacing.xxxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.md, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.widthIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { content() }
    }
}

@Composable
private fun StateIcon(icon: ImageVector, tint: Color) {
    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(EmptyStateIconSize))
}

@Composable
private fun StateMessage(message: String) {
    Text(
        message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}
