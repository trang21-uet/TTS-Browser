package com.trangnx.ttsbrowser.tts.vieneu

import org.junit.Assert.assertEquals
import org.junit.Test

class VieneuShortFragmentPausesTest {
    @Test fun `short fragments end with an ellipsis`() {
        assertEquals("Ầm... Ầm... Ầm... Cánh cửa rung lên.", vieneuSpokenText("Ầm! Ầm! Ầm! Cánh cửa rung lên."))
        assertEquals("Ầm... Ầm...", vieneuSpokenText("Ầm! Ầm!"))
    }

    @Test fun `closing quotes stay after the ellipsis`() {
        assertEquals("\"Hả...\" Hắn quay lại nhìn.", vieneuSpokenText("\"Hả?\" Hắn quay lại nhìn."))
    }

    @Test fun `long fragments, single fragments and decimals are kept`() {
        assertEquals("Trời đã tối. Hắn vẫn ngồi đó!", vieneuSpokenText("Trời đã tối. Hắn vẫn ngồi đó!"))
        assertEquals("Bùm!", vieneuSpokenText("Bùm!"))
        assertEquals("Giá 3.5 lượng bạc.", vieneuSpokenText("Giá 3.5 lượng bạc."))
    }
}
