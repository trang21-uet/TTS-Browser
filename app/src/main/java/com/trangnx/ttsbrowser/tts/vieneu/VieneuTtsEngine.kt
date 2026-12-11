package com.trangnx.ttsbrowser.tts.vieneu

import android.content.Context
import com.trangnx.ttsbrowser.tts.TtsEngine
import com.trangnx.ttsbrowser.tts.stream.AudioDiskStore
import com.trangnx.ttsbrowser.tts.stream.NetworkVoice
import com.trangnx.ttsbrowser.tts.stream.SentenceSynthesizer
import com.trangnx.ttsbrowser.tts.stream.StreamingAudioConfig
import com.trangnx.ttsbrowser.tts.stream.StreamingTtsEngine

/**
 * Cloned voices from the user's own VieNeu server. VieNeu has no SSML, so ExoPlayer applies
 * rate and pitch and the same cached audio serves every speed.
 */
class VieneuTtsEngine private constructor(engine: StreamingTtsEngine) : TtsEngine by engine {
    constructor(context: Context, client: VieneuTtsClient, voice: String, disk: AudioDiskStore? = null) :
        this(StreamingTtsEngine(context, voice(client, voice), disk))

    private class VieneuSynthesizer(private val client: VieneuTtsClient, private val voice: String) : SentenceSynthesizer {
        override suspend fun synthesize(text: String, rate: Float, pitch: Float) = client.synthesize(vieneuSpokenText(text), voice)
        override fun errorCode(error: Throwable) = ttsErrorCode(error)
    }

    companion object {
        private val CONFIG = StreamingAudioConfig(
            // Each GPU stream runs near RTF 0.4 and streams run in parallel: prefetch wide.
            prefetchCount = 6,
            fileExtension = "wav",
            // 24 kHz 16-bit mono is ~48 KB/s: a 10 s sentence is ~0.5 MB.
            cacheBytes = 16 * 1024 * 1024,
            playerAppliesSpeed = true,
            // VieNeu batches up to 16 streams on the GPU (VIENEU_MAX_STREAMS): fill them when downloading.
            downloadCount = 16,
        )

        fun voice(client: VieneuTtsClient, voice: String) = NetworkVoice(voice, CONFIG, VieneuSynthesizer(client, voice))
    }
}
