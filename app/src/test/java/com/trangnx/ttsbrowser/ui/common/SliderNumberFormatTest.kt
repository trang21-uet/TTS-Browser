package com.trangnx.ttsbrowser.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SliderNumberFormatTest {
    private val rate = 0.5f..3.0f
    private val rateSteps = 24
    private val fontSize = 14f..30f
    private val fontSteps = 15

    @Test
    fun `formats with a decimal comma`() {
        assertEquals("1,0", SliderNumberFormat.format(1f, 1))
        assertEquals("1,2", SliderNumberFormat.format(0.5f + 0.1f * 7, 1))
        assertEquals("18", SliderNumberFormat.format(18f, 0))
    }

    @Test
    fun `formats the allowed range`() {
        assertEquals("0,5–3,0", SliderNumberFormat.formatRange(rate, 1))
        assertEquals("14–30", SliderNumberFormat.formatRange(fontSize, 0))
    }

    @Test
    fun `accepts a comma or a dot`() {
        assertEquals(1.5f, SliderNumberFormat.parse("1,5", rate, rateSteps, 1)!!, 0f)
        assertEquals(1.5f, SliderNumberFormat.parse(" 1.5 ", rate, rateSteps, 1)!!, 0f)
    }

    @Test
    fun `clamps values outside the range to its ends`() {
        assertEquals(3.0f, SliderNumberFormat.parse("3,5", rate, rateSteps, 1)!!, 0f)
        assertEquals(0.5f, SliderNumberFormat.parse("0", rate, rateSteps, 1)!!, 0f)
        assertEquals(30f, SliderNumberFormat.parse("99", fontSize, fontSteps, 0)!!, 0f)
    }

    @Test
    fun `snaps to the slider steps`() {
        assertEquals(1.2f, SliderNumberFormat.parse("1,23", rate, rateSteps, 1)!!, 0f)
        assertEquals(17f, SliderNumberFormat.parse("16,6", fontSize, fontSteps, 0)!!, 0f)
        assertEquals(1.2f, SliderNumberFormat.snap(1.1999999f, rate, rateSteps, 1), 0f)
    }

    @Test
    fun `rejects text that is not a number`() {
        assertNull(SliderNumberFormat.parse("", rate, rateSteps, 1))
        assertNull(SliderNumberFormat.parse("abc", rate, rateSteps, 1))
        assertNull(SliderNumberFormat.parse("1,2,3", rate, rateSteps, 1))
        assertNull(SliderNumberFormat.parse("NaN", rate, rateSteps, 1))
    }
}
