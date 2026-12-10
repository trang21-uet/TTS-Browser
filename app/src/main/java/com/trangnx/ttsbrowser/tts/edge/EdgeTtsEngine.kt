package com.trangnx.ttsbrowser.tts.edge

import android.content.Context
import com.trangnx.ttsbrowser.tts.TtsEngine
import com.trangnx.ttsbrowser.tts.stream.StreamingAudioConfig
import com.trangnx.ttsbrowser.tts.stream.StreamingTtsEngine

/** Edge voices: rate and pitch go into the SSML, so each speed is its own audio. */
class EdgeTtsEngine private constructor(engine: StreamingTtsEngine) : TtsEngine by engine {
    constructor(
        context: Context,
        client: EdgeTtsClient = EdgeTtsClient(),
        voice: String = EdgeProtocol.HOAI_MY,
    ) : this(
        StreamingTtsEngine(context, voice.also { require(it in EdgeProtocol.voices) }, CONFIG) { text, rate, pitch ->
            client.synthesize(text, voice, rate, pitch)
        },
    )

    private companion object {
        val CONFIG = StreamingAudioConfig(
            prefetchCount = 3,
            fileExtension = "mp3",
            cacheBytes = 4 * 1024 * 1024,
            playerAppliesSpeed = false,
        )
    }
}
