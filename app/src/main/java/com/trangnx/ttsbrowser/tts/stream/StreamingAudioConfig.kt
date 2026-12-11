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
    /** Sentences synthesized at once while a chapter is downloaded: no one waits, so the server may be kept full. */
    val downloadCount: Int = prefetchCount,
)

/** A network voice: who synthesizes its sentences and how their audio is played and cached. */
class NetworkVoice(val voice: String, val config: StreamingAudioConfig, val synthesizer: SentenceSynthesizer) {
    /** Audio made by the player's speed is the same file at every rate: synthesize and key it at 1.0. */
    internal fun key(text: String, rate: Float, pitch: Float) =
        if (config.playerAppliesSpeed) AudioKey(text, voice, 1f, 1f) else AudioKey(text, voice, rate, pitch)
}
