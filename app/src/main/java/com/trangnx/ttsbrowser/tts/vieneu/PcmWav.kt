package com.trangnx.ttsbrowser.tts.vieneu

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** 16-bit little-endian mono PCM in and out of WAV files. */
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

    /** The PCM of a 16-bit mono WAV: (sample rate, byte offset, byte length), or null for any other file. */
    fun readMono16(wav: ByteArray): Triple<Int, Int, Int>? {
        if (wav.size < 12 || ascii(wav, 0) != "RIFF" || ascii(wav, 8) != "WAVE") return null
        val buf = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        var rate = 0
        var pos = 12
        while (pos + 8 <= wav.size) {
            val size = buf.getInt(pos + 4).toLong() and 0xFFFFFFFFL
            val body = pos + 8
            when (ascii(wav, pos)) {
                "fmt " -> {
                    if (size < 16 || body + 16 > wav.size) return null
                    val mono16 = buf.getShort(body).toInt() == 1 && buf.getShort(body + 2).toInt() == 1 &&
                        buf.getShort(body + 14).toInt() == 16
                    if (!mono16) return null
                    rate = buf.getInt(body + 4)
                }
                // A streamed header may say 0xFFFFFFFF: the data then runs to the end of the file.
                "data" -> {
                    val length = minOf(size, (wav.size - body).toLong()).toInt()
                    return if (rate > 0) Triple(rate, body, length - length % 2) else null
                }
            }
            pos = body + size.toInt() + (size and 1).toInt() // chunks are padded to even sizes
            if (pos < body) return null
        }
        return null
    }

    private fun ascii(bytes: ByteArray, at: Int) = String(bytes, at, 4, Charsets.US_ASCII)
}
