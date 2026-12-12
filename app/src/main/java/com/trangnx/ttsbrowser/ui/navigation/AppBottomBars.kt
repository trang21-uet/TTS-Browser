package com.trangnx.ttsbrowser.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import com.trangnx.ttsbrowser.ui.common.BarsVisibility
import com.trangnx.ttsbrowser.ui.common.hidesWith
import com.trangnx.ttsbrowser.ui.player.MiniPlayerBar
import com.trangnx.ttsbrowser.ui.reader.ReaderViewModel
import com.trangnx.ttsbrowser.ui.theme.Hairline
import com.trangnx.ttsbrowser.ui.theme.Spacing
import com.trangnx.ttsbrowser.ui.theme.TabBarHeight
import com.trangnx.ttsbrowser.ui.theme.TabIndicatorHeight
import com.trangnx.ttsbrowser.ui.theme.TabIndicatorWidth
import com.trangnx.ttsbrowser.ui.common.MaxFontScale
import com.trangnx.ttsbrowser.ui.theme.FixedSpaceMaxFontScale
import com.trangnx.ttsbrowser.ui.update.UpdateBanner
import com.trangnx.ttsbrowser.update.UpdateController

/**
 * Everything below a tab's content, bottom up: the navigation-bar strip, the tab bar, the mini player
 * and the update banner. All but the strip hide together while [hidden] (browser page scrolled down).
 */
@Composable
internal fun AppBottomBars(
    updateController: UpdateController,
    readerViewModel: ReaderViewModel,
    navController: NavHostController,
    currentDestination: NavDestination?,
    bars: BarsVisibility,
    hidden: Boolean,
    onOpenReader: () -> Unit,
) {
    Column {
        AnimatedVisibility(visible = !hidden, enter = expandVertically(), exit = shrinkVertically()) {
            Column(Modifier.hidesWith(bars, "bottom")) {
                UpdateBanner(updateController)
                MiniPlayer(readerViewModel, onOpenReader)
                TabBar(navController, currentDestination)
            }
        }
        // The tab bar leaves the navigation bar area to this strip, so it stays when the bars hide.
        Spacer(
            Modifier
                .fillMaxWidth()
                .windowInsetsBottomHeight(WindowInsets.navigationBars)
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
        )
    }
}

/** Own scope: playback state changes every sentence and should only recompose the bar. */
@Composable
private fun MiniPlayer(viewModel: ReaderViewModel, onOpen: () -> Unit) {
    val loaded by viewModel.loaded.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val engine by viewModel.engine.collectAsStateWithLifecycle()
    loaded?.let { MiniPlayerBar(it, playback, engine, viewModel::toggleLoaded, onOpen) }
}

/** Flat tab bar on `surfaceContainerLow` under a hairline; the selected tab gets a pill behind its icon. */
@Composable
private fun TabBar(navController: NavHostController, currentDestination: NavDestination?) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow)) {
        HorizontalDivider(thickness = Hairline, color = MaterialTheme.colorScheme.outlineVariant)
        // The bar keeps its height, so labels stop growing past FixedSpaceMaxFontScale instead of wrapping.
        MaxFontScale(FixedSpaceMaxFontScale) {
            Row(Modifier.fillMaxWidth().height(TabBarHeight).selectableGroup()) {
                TopLevelRoute.entries.forEach { item ->
                    TabItem(
                        item = item,
                        selected = currentDestination?.hierarchy?.any { it.route == item.route } == true,
                        onClick = { navController.navigateToTab(item.route) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun TabItem(item: TopLevelRoute, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxHeight()
            .selectable(selected = selected, onClick = onClick, role = Role.Tab),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Spacing.xs, Alignment.CenterVertically),
    ) {
        Box(
            Modifier
                .size(TabIndicatorWidth, TabIndicatorHeight)
                .background(if (selected) colors.primaryContainer else colors.surfaceContainerLow, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(item.icon, contentDescription = null, tint = if (selected) colors.primary else colors.onSurfaceVariant)
        }
        Text(
            stringResource(item.label),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = if (selected) colors.onSurface else colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
