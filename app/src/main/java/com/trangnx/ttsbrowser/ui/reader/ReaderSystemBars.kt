package com.trangnx.ttsbrowser.ui.reader

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.trangnx.ttsbrowser.ui.theme.LocalDarkTheme

/**
 * Status and navigation bar icons readable on the reader's [paper] (dark icons on Sepia even when the
 * app is dark, light ones on Đen when it is light); the app's choice comes back when the reader closes.
 */
@Composable
internal fun SystemBarIconsFor(paper: Color) {
    val view = LocalView.current
    if (view.isInEditMode) return
    val appDark = LocalDarkTheme.current
    val lightPaper = paper.luminance() > 0.5f
    DisposableEffect(view, lightPaper, appDark) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.isAppearanceLightStatusBars = lightPaper
        controller?.isAppearanceLightNavigationBars = lightPaper
        onDispose {
            controller?.isAppearanceLightStatusBars = !appDark
            controller?.isAppearanceLightNavigationBars = !appDark
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
