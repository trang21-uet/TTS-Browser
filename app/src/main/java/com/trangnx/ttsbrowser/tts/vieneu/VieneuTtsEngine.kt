package com.trangnx.ttsbrowser.tts.vieneu

import android.content.Context
import com.trangnx.ttsbrowser.tts.TtsEngine
import com.trangnx.ttsbrowser.tts.stream.SentenceSynthesizer
import com.trangnx.ttsbrowser.tts.stream.StreamingAudioConfig
import com.trangnx.ttsbrowser.tts.stream.StreamingTtsEngine

/**
 * Cloned voices from the user's own VieNeu server. VieNeu has no SSML, so ExoPlayer applies
 * rate and pitch and the same cached audio serves every speed.
 */
class VieneuTtsEngine private constructor(engine: StreamingTtsEngine) : TtsEngine by engine {
    constructor(context: Context, client: VieneuTtsClient, voice: String) : this(
        StreamingTtsEngine(context, voice, CONFIG, VieneuSynthesizer(client, voice)),
    )

    private class VieneuSynthesizer(private val client: VieneuTtsClient, private val voice: String) : SentenceSynthesizer {
        override suspend fun synthesize(text: String, rate: Float, pitch: Float) = client.synthesize(text, voice)
        override fun errorCode(error: Throwable) = ttsErrorCode(error)
    }

    private companion object {
        val CONFIG = StreamingAudioConfig(
            // Each GPU stream runs near RTF 0.4 and streams run in parallel: prefetch wide.
            prefetchCount = 6,
            fileExtension = "wav",
            // 24 kHz 16-bit mono is ~48 KB/s: a 10 s sentence is ~0.5 MB.
            cacheBytes = 16 * 1024 * 1024,
            playerAppliesSpeed = true,
        )
    }
}
