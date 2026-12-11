package com.trangnx.ttsbrowser.download

import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.data.settings.SpeechSettings

/**
 * The network voice a download makes its audio with. [rate] and [pitch] count only where they go into
 * the audio ([bakesSpeed]); otherwise the player applies them and they stay 1.
 */
data class DownloadVoice(val engine: SpeechEngine, val voice: String, val rate: Float = 1f, val pitch: Float = 1f) {
    init { require(engine != SpeechEngine.System) { "System speech is made on the phone, not ahead" } }

    val bakesSpeed: Boolean get() = engine == SpeechEngine.Edge

    /** True when playing with [settings] will use this audio instead of the network. */
    fun matches(settings: SpeechSettings): Boolean = this == from(settings)

    companion object {
        /** The voice playback uses now; null for system speech, which has no audio to make. */
        fun from(settings: SpeechSettings): DownloadVoice? = when (settings.engine) {
            SpeechEngine.System -> null
            SpeechEngine.Edge -> DownloadVoice(SpeechEngine.Edge, settings.edgeVoice, settings.rate, settings.pitch)
            SpeechEngine.VieNeu -> DownloadVoice(SpeechEngine.VieNeu, settings.vieneuVoice)
        }
    }
}
