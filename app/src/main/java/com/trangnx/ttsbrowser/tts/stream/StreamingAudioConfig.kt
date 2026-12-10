package com.trangnx.ttsbrowser.tts.stream

/** Turns one sentence into a complete audio file (MP3, WAV...) that ExoPlayer can sniff. */
fun interface SentenceSynthesizer {
    suspend fun synthesize(text: String, rate: Float, pitch: Float): ByteArray

    /** The [android.speech.tts.TextToSpeech] error code reported when [synthesize] throws [error]. */
    fun errorCode(error: Throwable): Int = android.speech.tts.TextToSpeech.ERROR_NETWORK
}

data class StreamingAudioConfig(
    /** Sentences downloaded ahead of the one playing, the playing one included. */
    val prefetchCount: Int,
    /** Only a hint in the in-memory URI; ExoPlayer sniffs the real format. */
    val fileExtension: String,
    val cacheBytes: Int,
    /**
     * True: audio is synthesized at normal speed and ExoPlayer applies rate and pitch, so cached
     * audio is reused at any speed. False: the synthesizer bakes rate and pitch into the audio.
     */
    val playerAppliesSpeed: Boolean,
)
