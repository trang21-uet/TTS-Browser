package com.trangnx.ttsbrowser.ui.common

import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import com.trangnx.ttsbrowser.ui.theme.Hairline
import com.trangnx.ttsbrowser.ui.theme.NumberFieldHeight
import com.trangnx.ttsbrowser.ui.theme.NumberFieldWidth
import com.trangnx.ttsbrowser.ui.theme.Spacing

/**
 * A slider with a number box: the label, the allowed range and the box sit above the slider. Dragging
 * moves the number; a typed number is applied on IME Done or when the box loses focus, clamped into
 * [range] and snapped to [steps]; text that is not a number puts the old value back.
 *
 * [onValueChange] runs while dragging and once for a typed number; [onValueChangeFinished] runs on
 * release and after a typed number, with the final value, which is when callers save.
 * [suffix] is "×" for multipliers. [decimals] decides how the number shows (decimal comma).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SliderField(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    decimals: Int = 0,
    suffix: String? = null,
    enabled: Boolean = true,
    onValueChangeFinished: (Float) -> Unit = {},
) {
    var dragged by remember { mutableFloatStateOf(value) }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            Text(
                SliderNumberFormat.formatRange(range, decimals),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            NumberBox(label, value, range, steps, decimals, suffix, enabled) { typed ->
                if (typed != value) {
                    onValueChange(typed)
                    onValueChangeFinished(typed)
                }
            }
        }
        Slider(
            value = value,
            onValueChange = {
                dragged = SliderNumberFormat.snap(it, range, steps, decimals)
                onValueChange(dragged)
            },
            onValueChangeFinished = { onValueChangeFinished(dragged) },
            valueRange = range,
            steps = steps,
            enabled = enabled,
            // Mockup: a plain range input, so a small round thumb on a thin track with no step dots.
            thumb = { SliderThumb(enabled) },
            track = { state -> SliderTrack(state, enabled) },
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
    }
}

/**
 * 64×40 box, bold centered number, [suffix] after the box. Shows the live value unless focused, when
 * it holds what is being typed; losing focus (Done, Back, another field) applies it.
 */
@Composable
private fun NumberBox(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    decimals: Int,
    suffix: String?,
    enabled: Boolean,
    onCommit: (Float) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    if (focused) ClearFocusWhenImeHides()
    val colors = MaterialTheme.colorScheme
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = colors.onSurface,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        BasicTextField(
            value = if (focused) text else SliderNumberFormat.format(value, decimals),
            onValueChange = { text = it },
            enabled = enabled,
            singleLine = true,
            textStyle = textStyle,
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = KeyboardOptions(
                keyboardType = if (decimals > 0) KeyboardType.Decimal else KeyboardType.Number,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            modifier = Modifier
                .size(NumberFieldWidth, NumberFieldHeight)
                .background(colors.surfaceContainerHighest, MaterialTheme.shapes.small)
                .border(Hairline, if (focused) colors.primary else colors.outline, MaterialTheme.shapes.small)
                .semantics { contentDescription = label }
                .onFocusChanged { state ->
                    if (state.isFocused && !focused) {
                        text = SliderNumberFormat.format(value, decimals)
                    } else if (!state.isFocused && focused) {
                        SliderNumberFormat.parse(text, range, steps, decimals)?.let(onCommit)
                    }
                    focused = state.isFocused
                },
            decorationBox = { inner ->
                Box(Modifier.fillMaxSize().padding(horizontal = Spacing.xs), contentAlignment = Alignment.Center) { inner() }
            },
        )
        if (suffix != null) {
            Text(suffix, style = textStyle.copy(color = colors.onSurfaceVariant), modifier = Modifier.clearAndSetSemantics {})
        }
    }
}
