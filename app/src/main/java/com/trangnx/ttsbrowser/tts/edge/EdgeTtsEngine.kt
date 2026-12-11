package com.trangnx.ttsbrowser.tts.edge

import android.content.Context
import com.trangnx.ttsbrowser.tts.TtsEngine
import com.trangnx.ttsbrowser.tts.stream.AudioDiskStore
import com.trangnx.ttsbrowser.tts.stream.NetworkVoice
import com.trangnx.ttsbrowser.tts.stream.StreamingAudioConfig
import com.trangnx.ttsbrowser.tts.stream.StreamingTtsEngine

/** Edge voices: rate and pitch go into the SSML, so each speed is its own audio. */
class EdgeTtsEngine private constructor(engine: StreamingTtsEngine) : TtsEngine by engine {
    constructor(
        context: Context,
        client: EdgeTtsClient = EdgeTtsClient(),
        voice: String = EdgeProtocol.HOAI_MY,
        disk: AudioDiskStore? = null,
    ) : this(StreamingTtsEngine(context, voice(client, voice), disk))

    companion object {
        private val CONFIG = StreamingAudioConfig(
            prefetchCount = 3,
            fileExtension = "mp3",
            cacheBytes = 4 * 1024 * 1024,
            playerAppliesSpeed = false,
        )

        fun voice(client: EdgeTtsClient, voice: String): NetworkVoice {
            require(voice in EdgeProtocol.voices)
            return NetworkVoice(voice, CONFIG) { text, rate, pitch -> client.synthesize(text, voice, rate, pitch) }
        }
    }
}
