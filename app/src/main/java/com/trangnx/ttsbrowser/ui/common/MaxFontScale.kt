package com.trangnx.ttsbrowser.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/**
 * Lets [content] follow the system font size only up to [max]. For text inside a fixed space (tab bar
 * labels, a badge on a cover) that would otherwise wrap or lose its digits at the largest sizes.
 */
@Composable
fun MaxFontScale(max: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, minOf(density.fontScale, max)), content = content)
}
