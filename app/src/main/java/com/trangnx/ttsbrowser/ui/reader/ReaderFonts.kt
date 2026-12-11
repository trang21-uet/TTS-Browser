package com.trangnx.ttsbrowser.ui.reader

import androidx.compose.ui.text.font.FontFamily
import com.trangnx.ttsbrowser.data.settings.ReaderFont
import com.trangnx.ttsbrowser.ui.theme.BeVietnamPro
import com.trangnx.ttsbrowser.ui.theme.Literata
import com.trangnx.ttsbrowser.ui.theme.Lora

/** Typeface of [this]; the default is Literata, the Zen Paper reading serif. */
val ReaderFont.family: FontFamily
    get() = when (this) {
        ReaderFont.Default -> Literata
        ReaderFont.BeVietnamPro -> BeVietnamPro
        ReaderFont.Lora -> Lora
        ReaderFont.Serif -> FontFamily.Serif
        ReaderFont.Mono -> FontFamily.Monospace
    }
