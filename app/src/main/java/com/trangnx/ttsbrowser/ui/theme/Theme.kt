package com.trangnx.ttsbrowser.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

/** Whether the app is drawn dark: the user's Light/Dark choice, or the system's when it follows it. */
val LocalDarkTheme = staticCompositionLocalOf { false }

/**
 * App theme: the fixed Zen Paper palette (no dynamic color, so the app keeps its paper look on
 * every device), light or dark as [darkTheme] says (the system's by default). Tokens and rules live in DESIGN.md.
 */
@Composable
fun TtsBrowserTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = ZenPaperTypography,
            shapes = ZenPaperShapes,
            content = content,
        )
    }
}
