package com.trangnx.ttsbrowser.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.trangnx.ttsbrowser.ui.theme.Hairline
import com.trangnx.ttsbrowser.ui.theme.Spacing

/**
 * A flat sheet of paper: surfaceContainerLow with a hairline outline, no shadow. Group related
 * content in one card; for long lists use plain rows with dividers instead of a card per row.
 * With [onClick] the whole card is one touch target.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(Spacing.lg),
    content: @Composable ColumnScope.() -> Unit,
) {
    val color = MaterialTheme.colorScheme.surfaceContainerLow
    val border = BorderStroke(Hairline, MaterialTheme.colorScheme.outlineVariant)
    val shape = MaterialTheme.shapes.medium
    val body: @Composable () -> Unit = { Column(Modifier.padding(contentPadding), content = content) }
    if (onClick == null) {
        Surface(modifier, shape = shape, color = color, border = border, content = body)
    } else {
        Surface(onClick, modifier, shape = shape, color = color, border = border, content = body)
    }
}
