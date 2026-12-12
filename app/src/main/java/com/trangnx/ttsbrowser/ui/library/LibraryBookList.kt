package com.trangnx.ttsbrowser.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.db.BookWithProgress
import com.trangnx.ttsbrowser.data.settings.LibraryLayout
import com.trangnx.ttsbrowser.ui.theme.GridCoverMinWidth
import com.trangnx.ttsbrowser.ui.theme.Spacing
import java.io.File

/** What the grid and the list need to show each story. */
internal class BookListContent(
    val list: List<BookWithProgress>,
    val opening: Long?,
    val coverOf: (BookWithProgress) -> File?,
    val downloadedOf: (BookWithProgress) -> Int,
    val actionsOf: (BookWithProgress) -> BookActions,
    val onOpen: (BookWithProgress) -> Unit,
)

/**
 * The stories as a three-column grid or a list, after the "Nghe tiếp" card ([continueCard], null when no
 * story has a saved position) and the "Tất cả truyện · N" heading, all scrolling together.
 */
@Composable
internal fun LibraryBookList(layout: LibraryLayout, content: BookListContent, continueCard: (@Composable () -> Unit)?) {
    val top: @Composable () -> Unit = {
        Column(Modifier.padding(top = Spacing.sm, bottom = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xl)) {
            continueCard?.invoke()
            Text(
                stringResource(R.string.library_all_books, content.list.size),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
        }
    }
    if (layout == LibraryLayout.Grid) GridContent(content, top) else ListContent(content, top)
}

@Composable
private fun GridContent(content: BookListContent, top: @Composable () -> Unit) {
    LazyVerticalGrid(
        // Three columns on a phone held upright, more when it is turned sideways.
        columns = GridCells.Adaptive(GridCoverMinWidth),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        item(key = TOP_KEY, span = { GridItemSpan(maxLineSpan) }) { top() }
        items(content.list, key = { it.book.id }) { item ->
            BookCard(item, content.coverOf(item), content.downloadedOf(item), content.opening == item.book.id, content.actionsOf(item)) { content.onOpen(item) }
        }
    }
}

@Composable
private fun ListContent(content: BookListContent, top: @Composable () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = Spacing.lg)) {
        item(key = TOP_KEY) { Column(Modifier.padding(horizontal = Spacing.lg)) { top() } }
        items(content.list, key = { it.book.id }) { item ->
            BookRow(item, content.coverOf(item), content.downloadedOf(item), content.opening == item.book.id, content.actionsOf(item)) { content.onOpen(item) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** Book ids are positive, so this key never collides with a story's. */
private const val TOP_KEY = -1L
