package com.trangnx.ttsbrowser.download

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.trangnx.ttsbrowser.tts.vieneu.PcmWav
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

/** Runs the device's real Opus encoder and decoder: the JVM tests cannot. */
@RunWith(AndroidJUnit4::class)
class OpusAudioCompressorTest {
    private val rate = 24_000

    /** [seconds] of a 220 Hz tone as a 16-bit mono WAV, like a VieNeu sentence. */
    private fun toneWav(seconds: Double): ByteArray {
        val samples = (rate * seconds).toInt()
        val pcm = ByteBuffer.allocate(samples * 2).order(ByteOrder.LITTLE_ENDIAN)
        repeat(samples) { pcm.putShort((sin(2 * PI * 220 * it / rate) * 8000).toInt().toShort()) }
        return PcmWav.wrapMono16(pcm.array(), rate)
    }

    @Test
    fun wavBecomesASmallOggOpusThatDecodesToTheSameLength() {
        val wav = toneWav(3.0)
        val ogg = OpusAudioCompressor.compress(wav)
        assertEquals("OggS", String(ogg, 0, 4, Charsets.US_ASCII))
        assertTrue("Opus ${ogg.size} B vs WAV ${wav.size} B", ogg.size * 5 < wav.size)

        val file = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "opus-test.ogg")
        file.writeBytes(ogg)
        val decoded = decodeSamples(file)
        // The decoder outputs 48 kHz; allow one 20 ms frame either way.
        assertEquals(3.0 * 48_000, decoded.toDouble(), 960.0)
        file.delete()
    }

    @Test
    fun anythingButMono16WavIsKeptAsItIs() {
        val mp3 = "ID3 not a wav".toByteArray()
        assertArrayEquals(mp3, OpusAudioCompressor.compress(mp3))
    }

    /** Samples the platform decodes from [file], counted per channel. */
    private fun decodeSamples(file: File): Long {
        val extractor = MediaExtractor().apply { setDataSource(file.path) }
        val format = extractor.getTrackFormat(0)
        assertEquals(MediaFormat.MIMETYPE_AUDIO_OPUS, format.getString(MediaFormat.KEY_MIME))
        extractor.selectTrack(0)
        val codec = MediaCodec.createDecoderByType(MediaFormat.MIMETYPE_AUDIO_OPUS)
        codec.configure(format, null, null, 0)
        codec.start()
        val info = MediaCodec.BufferInfo()
        var bytes = 0L
        var inputDone = false
        try {
            while (true) {
                if (!inputDone) {
                    val i = codec.dequeueInputBuffer(10_000)
                    if (i >= 0) {
                        val size = extractor.readSampleData(codec.getInputBuffer(i)!!, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(i, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 10_000)
                if (o >= 0) {
                    bytes += info.size
                    codec.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
        } finally {
            codec.release()
            extractor.release()
        }
        return bytes / 2 // 16-bit mono
    }
}
