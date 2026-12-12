package com.trangnx.ttsbrowser.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import com.trangnx.ttsbrowser.R

/** Top-level destinations of the tab bar, in display order; the first one is where the app opens. */
internal enum class TopLevelRoute(val route: String, @StringRes val label: Int, val icon: ImageVector) {
    Library("library", R.string.nav_library, Icons.AutoMirrored.Outlined.LibraryBooks),
    Browser("browser", R.string.nav_browser, Icons.Outlined.Public),
    Settings("settings", R.string.nav_settings, Icons.Outlined.Settings),
}

/** Settings tab: the main list, and the Edge voice / VieNeu sub-screens above it inside the same tab. */
internal const val SETTINGS_MAIN_ROUTE = "settings/main"
internal const val SETTINGS_EDGE_ROUTE = "settings/edge"
internal const val SETTINGS_VIENEU_ROUTE = "settings/vieneu"

/** Library tab: the stories, and the downloads screen above them inside the same tab. */
internal const val LIBRARY_MAIN_ROUTE = "library/main"
internal const val LIBRARY_DOWNLOADS_ROUTE = "library/downloads"

/** Full screen, above the tabs; its own bars replace the tab bar and the mini player. */
internal const val READER_ROUTE = "reader"

internal fun NavHostController.openReader() = navigate(READER_ROUTE) { launchSingleTop = true }

/** Tab switch: the left tab's back stack is saved, the target's restored. */
internal fun NavHostController.navigateToTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
