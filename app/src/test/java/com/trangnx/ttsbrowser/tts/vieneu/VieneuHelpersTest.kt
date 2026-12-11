package com.trangnx.ttsbrowser.tts.vieneu

import android.speech.tts.TextToSpeech
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.nio.ByteBuffer
import java.nio.ByteOrder

class VieneuHelpersTest {
    @Test fun `WAV header carries exact sizes and drops a trailing half sample`() {
        val wav = PcmWav.wrapMono16(ByteArray(101), 24_000)
        val header = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals(36 + 100, header.getInt(4))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals(1, header.getShort(22).toInt()) // mono
        assertEquals(24_000, header.getInt(24))
        assertEquals(48_000, header.getInt(28)) // byte rate
        assertEquals(16, header.getShort(34).toInt())
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
        assertEquals(100, header.getInt(40))
        assertEquals(144, wav.size)
    }

    @Test fun `reads back the PCM of a mono 16-bit WAV and refuses other files`() {
        val wav = PcmWav.wrapMono16(ByteArray(100) { it.toByte() }, 24_000)
        assertEquals(Triple(24_000, 44, 100), PcmWav.readMono16(wav))
        val streamed = wav.copyOf().also { ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putInt(40, -1) }
        assertEquals(Triple(24_000, 44, 100), PcmWav.readMono16(streamed))
        val stereo = wav.copyOf().also { ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).putShort(22, 2) }
        assertNull(PcmWav.readMono16(stereo))
        assertNull(PcmWav.readMono16("ID3 not a wav file".toByteArray()))
    }

    @Test fun `errors map to TextToSpeech codes`() {
        assertEquals(TextToSpeech.ERROR_INVALID_REQUEST, ttsErrorCode(VieneuException(400, "invalid_speech_request", "x")))
        assertEquals(TextToSpeech.ERROR_NETWORK_TIMEOUT, ttsErrorCode(VieneuException(504, "vieneu_timeout", "x")))
        assertEquals(TextToSpeech.ERROR_SERVICE, ttsErrorCode(VieneuException(503, "vieneu_offline", "x")))
        assertEquals(TextToSpeech.ERROR_SERVICE, ttsErrorCode(VieneuException(401, "unauthorized", "x")))
        assertEquals(TextToSpeech.ERROR_NETWORK_TIMEOUT, ttsErrorCode(SocketTimeoutException()))
        assertEquals(TextToSpeech.ERROR_NETWORK, ttsErrorCode(IOException("reset")))
    }

    @Test fun `base URL accepts http and https roots and paths`() {
        assertEquals("https://tts.example.com/", VieneuTtsClient.parseBaseUrl(" https://tts.example.com ").toString())
        assertEquals("https://tts.example.com/tts/", VieneuTtsClient.parseBaseUrl("https://tts.example.com/tts").toString())
        assertEquals("http://127.0.0.1:8100/", VieneuTtsClient.parseBaseUrl("http://127.0.0.1:8100/").toString())
    }

    @Test fun `base URL refuses other schemes, user info, queries and junk`() {
        listOf(
            "", "tts.example.com", "ftp://pc/", "file:///data", "javascript:alert(1)",
            "https://user:pw@tts.example.com/", "https://tts.example.com/?a=1", "https://tts.example.com/#x",
        ).forEach { assertNull(it, VieneuTtsClient.parseBaseUrl(it)) }
    }
}
