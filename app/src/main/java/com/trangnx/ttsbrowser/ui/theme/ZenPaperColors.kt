package com.trangnx.ttsbrowser.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/*
 * Zen Paper palette (see DESIGN.md). Light is warm paper with charcoal-brown ink and an earth-brown
 * accent; dark is the same paper at night. primaryContainer doubles as the reading highlight, so the
 * sentence being read and selected chips share one soft cream-yellow.
 */

/** Warm paper by day. */
internal val LightColors = lightColorScheme(
    primary = Color(0xFF8C5E3C),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF5E4C3),
    onPrimaryContainer = Color(0xFF231F1E),
    inversePrimary = Color(0xFFDDB08A),
    secondary = Color(0xFF6F625A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEFE7DC),
    onSecondaryContainer = Color(0xFF2E2622),
    tertiary = Color(0xFF4F7A55),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCEBD8),
    onTertiaryContainer = Color(0xFF16301B),
    background = Color(0xFFFBF8F3),
    onBackground = Color(0xFF231F1E),
    surface = Color(0xFFFBF8F3),
    onSurface = Color(0xFF231F1E),
    surfaceVariant = Color(0xFFEFE9E1),
    onSurfaceVariant = Color(0xFF6B625C),
    surfaceTint = Color(0xFF8C5E3C),
    inverseSurface = Color(0xFF35302C),
    inverseOnSurface = Color(0xFFF6F0E8),
    error = Color(0xFFA8402F),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF7DED7),
    onErrorContainer = Color(0xFF4A1409),
    outline = Color(0xFFCFC6BC),
    outlineVariant = Color(0xFFE6DFD6),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFBF8F3),
    surfaceDim = Color(0xFFE4DDD3),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F3EC),
    surfaceContainer = Color(0xFFF3EEE6),
    surfaceContainerHigh = Color(0xFFEEE8DF),
    surfaceContainerHighest = Color(0xFFE8E1D7),
)

/** The same paper under a reading lamp. */
internal val DarkColors = darkColorScheme(
    primary = Color(0xFFDDB08A),
    onPrimary = Color(0xFF46280F),
    primaryContainer = Color(0xFF4E3B24),
    onPrimaryContainer = Color(0xFFF3E6CC),
    inversePrimary = Color(0xFF8C5E3C),
    secondary = Color(0xFFD3C4B7),
    onSecondary = Color(0xFF392E27),
    secondaryContainer = Color(0xFF3A322C),
    onSecondaryContainer = Color(0xFFEFE0D3),
    tertiary = Color(0xFFA9C6A2),
    onTertiary = Color(0xFF173118),
    tertiaryContainer = Color(0xFF30472F),
    onTertiaryContainer = Color(0xFFDCEBD8),
    background = Color(0xFF1B1715),
    onBackground = Color(0xFFECE3D8),
    surface = Color(0xFF1B1715),
    onSurface = Color(0xFFECE3D8),
    surfaceVariant = Color(0xFF3A332E),
    onSurfaceVariant = Color(0xFFC2B6AA),
    surfaceTint = Color(0xFFDDB08A),
    inverseSurface = Color(0xFFECE3D8),
    inverseOnSurface = Color(0xFF35302C),
    error = Color(0xFFF2B8A8),
    onError = Color(0xFF5F1A0C),
    errorContainer = Color(0xFF7D2C1C),
    onErrorContainer = Color(0xFFFFDAD1),
    outline = Color(0xFF8C8076),
    outlineVariant = Color(0xFF4A423C),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF423A35),
    surfaceDim = Color(0xFF1B1715),
    surfaceContainerLowest = Color(0xFF151210),
    surfaceContainerLow = Color(0xFF221D1A),
    surfaceContainer = Color(0xFF26211E),
    surfaceContainerHigh = Color(0xFF302A26),
    surfaceContainerHighest = Color(0xFF3B3430),
)
