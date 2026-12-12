package com.trangnx.ttsbrowser.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.trangnx.ttsbrowser.ui.theme.SliderThumbSize
import com.trangnx.ttsbrowser.ui.theme.SliderTrackHeight

/** Disabled parts fade to the usual Material disabled alpha. */
private const val DisabledAlpha = 0.38f

/** Small round thumb (mockup: a plain range input), instead of the tall Material 3 bar. */
@Composable
internal fun SliderThumb(enabled: Boolean) {
    val color = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(SliderThumbSize)
            .background(if (enabled) color else color.copy(alpha = DisabledAlpha), CircleShape),
    )
}

/** Thin rounded track: filled up to the value, plain after it; no step dots and no gap at the thumb. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SliderTrack(state: SliderState, enabled: Boolean) {
    val colors = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else DisabledAlpha
    val active = colors.primary.copy(alpha = alpha)
    val inactive = colors.outlineVariant.copy(alpha = alpha)
    val range = state.valueRange
    val span = range.endInclusive - range.start
    val fraction = if (span > 0f) ((state.value - range.start) / span).coerceIn(0f, 1f) else 0f
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.fillMaxWidth().height(SliderTrackHeight)) {
        val y = size.height / 2
        val stroke = size.height
        // Round caps stick out by half the stroke, so the line starts and ends that far inside.
        val startX = stroke / 2
        val endX = size.width - stroke / 2
        val split = startX + (endX - startX) * (if (rtl) 1f - fraction else fraction)
        drawLine(inactive, Offset(startX, y), Offset(endX, y), stroke, StrokeCap.Round)
        if (rtl) {
            drawLine(active, Offset(split, y), Offset(endX, y), stroke, StrokeCap.Round)
        } else {
            drawLine(active, Offset(startX, y), Offset(split, y), stroke, StrokeCap.Round)
        }
    }
}
