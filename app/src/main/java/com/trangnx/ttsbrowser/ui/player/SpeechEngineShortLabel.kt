package com.trangnx.ttsbrowser.ui.player

import androidx.annotation.StringRes
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechEngine

/** Short name of the voice source, for the reader's TTS bar and the mini player. */
@get:StringRes
internal val SpeechEngine.shortLabel: Int
    get() = when (this) {
        SpeechEngine.System -> R.string.reader_engine_system
        SpeechEngine.Edge -> R.string.reader_engine_edge
        SpeechEngine.VieNeu -> R.string.reader_engine_vieneu
    }
