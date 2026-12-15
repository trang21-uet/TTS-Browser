package com.trangnx.ttsbrowser.ui.library

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.LibraryLayout
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerSize
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerStroke
import com.trangnx.ttsbrowser.ui.theme.Spacing
import com.trangnx.ttsbrowser.ui.theme.TopBarHeight

/** "Thư viện" in the serif, the downloads button and, with stories ([layout] not null), the grid/list toggle. */
@Composable
internal fun LibraryHeader(
    layout: LibraryLayout?,
    scanning: Boolean,
    onRescan: (() -> Unit)?,
    onChangeLayout: (LibraryLayout) -> Unit,
    onOpenDownloads: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = TopBarHeight).padding(start = Spacing.lg, end = Spacing.xs, top = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.library_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        val iconTint = MaterialTheme.colorScheme.onSurfaceVariant
        if (onRescan != null) {
            if (scanning) {
                CircularProgressIndicator(Modifier.padding(Spacing.md).size(InlineSpinnerSize), strokeWidth = InlineSpinnerStroke)
            } else {
                IconButton(onClick = onRescan) { Icon(Icons.Outlined.Refresh, stringResource(R.string.library_rescan), tint = iconTint) }
            }
        }
        IconButton(onClick = onOpenDownloads) { Icon(Icons.Outlined.Download, stringResource(R.string.downloads_open), tint = iconTint) }
        if (layout != null) {
            val toGrid = layout == LibraryLayout.List
            IconButton(onClick = { onChangeLayout(if (toGrid) LibraryLayout.Grid else LibraryLayout.List) }) {
                if (toGrid) {
                    Icon(Icons.Outlined.GridView, stringResource(R.string.library_layout_grid), tint = iconTint)
                } else {
                    Icon(Icons.AutoMirrored.Outlined.ViewList, stringResource(R.string.library_layout_list), tint = iconTint)
                }
            }
        }
    }
}
