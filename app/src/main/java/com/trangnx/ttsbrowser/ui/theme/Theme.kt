package com.trangnx.ttsbrowser.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

/**
 * App theme: the fixed Zen Paper palette (no dynamic color, so the app keeps its paper look on
 * every device), light or dark following the system. Tokens and rules live in DESIGN.md.
 */
@Composable
fun TtsBrowserTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = ZenPaperTypography,
        shapes = ZenPaperShapes,
        content = content,
    )
}
