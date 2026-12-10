package com.trangnx.ttsbrowser.tts.vieneu

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Wraps 16-bit little-endian mono PCM in a 44-byte WAV header with exact sizes. */
internal object PcmWav {
    private const val HEADER_BYTES = 44

    fun wrapMono16(pcm: ByteArray, sampleRate: Int): ByteArray {
        require(sampleRate > 0)
        // A trailing half sample would shift nothing audible, but WAV data must be whole frames.
        val dataBytes = pcm.size - pcm.size % 2
        val byteRate = sampleRate * 2
        return ByteBuffer.allocate(HEADER_BYTES + dataBytes).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM fmt chunk size
            putShort(1) // PCM
            putShort(1) // mono
            putInt(sampleRate)
            putInt(byteRate)
            putShort(2) // block align
            putShort(16) // bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
            put(pcm, 0, dataBytes)
        }.array()
    }
}
