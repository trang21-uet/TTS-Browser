package com.trangnx.ttsbrowser.download

import android.media.MediaCodec
import android.media.MediaFormat
import android.os.Build
import android.util.Log
import com.trangnx.ttsbrowser.tts.vieneu.PcmWav
import java.util.concurrent.Semaphore

/**
 * Re-encodes a 16-bit mono WAV sentence as Ogg Opus for the download store: about a tenth of the size
 * at [BIT_RATE]. Anything else, an Android older than 10 (no Opus encoder) or an encoder error leaves the
 * audio as it was, so a download never fails here. Blocking: call off the main thread.
 */
object OpusAudioCompressor {
    private const val TAG = "OpusAudioCompressor"
    /** Plenty for one speaking voice; Opus is near transparent for speech from about 24 kbps. */
    private const val BIT_RATE = 32_000
    /** The rates Opus encodes natively; others would need resampling first. */
    private val RATES = setOf(8_000, 12_000, 16_000, 24_000, 48_000)
    /** libopus' look-ahead at 48 kHz, used when the encoder does not report its own. */
    private const val DEFAULT_PRE_SKIP = 312
    private const val TIMEOUT_US = 10_000L
    /** Stops a stuck encoder: a sentence encodes in far fewer rounds than this. */
    private const val MAX_IDLE_ROUNDS = 500
    /** Downloads run 16 sentences at once, but phones cap codec instances; a sentence encodes in tens of ms. */
    private val encoders = Semaphore(2)

    fun compress(audio: ByteArray): ByteArray {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return audio
        val (rate, offset, length) = PcmWav.readMono16(audio) ?: return audio
        if (rate !in RATES || length == 0) return audio
        encoders.acquire()
        return try {
            encode(audio, rate, offset, length)
        } catch (e: Exception) {
            Log.w(TAG, "Keeping WAV, Opus encoding failed", e)
            audio
        } finally {
            encoders.release()
        }
    }

    private fun encode(audio: ByteArray, rate: Int, offset: Int, length: Int): ByteArray {
        val format = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_OPUS, rate, 1).apply {
            setInteger(MediaFormat.KEY_BIT_RATE, BIT_RATE)
        }
        val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_OPUS)
        try {
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            val packets = mutableListOf<ByteArray>()
            var preSkip = DEFAULT_PRE_SKIP
            val info = MediaCodec.BufferInfo()
            var fed = 0
            var inputDone = false
            var idle = 0
            while (true) {
                if (!inputDone) {
                    val index = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (index >= 0) {
                        val buffer = codec.getInputBuffer(index)!!
                        val count = minOf(buffer.remaining() - buffer.remaining() % 2, length - fed)
                        buffer.put(audio, offset + fed, count)
                        val timeUs = fed / 2 * 1_000_000L / rate
                        fed += count
                        inputDone = fed >= length
                        val flags = if (inputDone) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                        codec.queueInputBuffer(index, 0, count, timeUs, flags)
                    }
                }
                val index = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                if (index < 0) {
                    check(++idle < MAX_IDLE_ROUNDS) { "Opus encoder stalled" }
                    continue
                }
                idle = 0
                val bytes = ByteArray(info.size)
                codec.getOutputBuffer(index)!!.apply { position(info.offset); get(bytes) }
                codec.releaseOutputBuffer(index, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) {
                    preSkip = preSkipOf(bytes) ?: preSkip
                } else if (bytes.isNotEmpty()) {
                    packets += bytes
                }
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
            }
            return OggOpusWriter.write(packets, rate, length / 2L, preSkip)
        } finally {
            codec.release()
        }
    }

    /** The pre-skip of the OpusHead the encoder puts in its codec config, if it has one. */
    private fun preSkipOf(config: ByteArray): Int? {
        val magic = "OpusHead".toByteArray(Charsets.US_ASCII)
        val at = (0..config.size - 12).firstOrNull { i -> magic.indices.all { config[i + it] == magic[it] } } ?: return null
        return (config[at + 10].toInt() and 0xFF) or ((config[at + 11].toInt() and 0xFF) shl 8)
    }
}
