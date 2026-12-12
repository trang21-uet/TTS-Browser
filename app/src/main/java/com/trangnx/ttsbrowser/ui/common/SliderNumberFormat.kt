package com.trangnx.ttsbrowser.ui.common

import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Number text for [SliderField]: shown with a decimal comma ("1,5"), typed with a comma or a dot,
 * clamped into the slider's range and snapped to its steps. Plain Kotlin so it is unit-tested.
 */
object SliderNumberFormat {

    fun format(value: Float, decimals: Int): String =
        String.format(Locale.ROOT, "%.${decimals}f", value).replace('.', ',')

    /** The allowed range as shown next to the field, "14–30" or "0,5–3,0". */
    fun formatRange(range: ClosedFloatingPointRange<Float>, decimals: Int): String =
        format(range.start, decimals) + "–" + format(range.endInclusive, decimals)

    /** Typed text to a value inside [range], or null when it is not a number (the field then reverts). */
    fun parse(text: String, range: ClosedFloatingPointRange<Float>, steps: Int, decimals: Int): Float? {
        val number = text.trim().replace(',', '.').toFloatOrNull() ?: return null
        if (number.isNaN() || number.isInfinite()) return null
        return snap(number, range, steps, decimals)
    }

    /**
     * Clamps into [range], then rounds to the nearest of the slider's [steps] (none: to [decimals]
     * places), so 0.5 + 0.1 × 7 reads 1.2 and not 1.1999999.
     */
    fun snap(value: Float, range: ClosedFloatingPointRange<Float>, steps: Int, decimals: Int): Float {
        val clamped = value.coerceIn(range.start, range.endInclusive)
        val stepped = if (steps > 0) {
            val step = (range.endInclusive - range.start) / (steps + 1)
            range.start + ((clamped - range.start) / step).roundToInt() * step
        } else {
            clamped
        }
        val scale = 10f.pow(decimals)
        return ((stepped * scale).roundToInt() / scale).coerceIn(range.start, range.endInclusive)
    }
}
