package com.trangnx.ttsbrowser.download

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Wraps raw Opus packets in an Ogg Opus file (RFC 7845), mono only, which ExoPlayer's Ogg extractor reads.
 * Pure Kotlin so it is tested off the device; MediaCodec makes the packets, see [OpusAudioCompressor].
 */
internal object OggOpusWriter {
    private const val SERIAL = 0x54545342 // any fixed value: each file holds one stream
    private const val MAX_SEGMENTS = 255
    /** About 1 s of 20 ms packets per page: page headers then cost under 1 % of the file. */
    private const val PACKETS_PER_PAGE = 50
    private const val FLAG_BOS = 0x02
    private const val FLAG_EOS = 0x04
    private val VENDOR = "TTS Browser".toByteArray(Charsets.US_ASCII)

    /**
     * [packets] are the encoder's output in order, [inputRate] the PCM rate it was fed, [inputSamples] the
     * PCM length, so the last page's granule trims the encoder's padding; [preSkip] is at 48 kHz.
     */
    fun write(packets: List<ByteArray>, inputRate: Int, inputSamples: Long, preSkip: Int): ByteArray {
        require(packets.isNotEmpty()) { "No Opus packets" }
        val out = ByteArrayOutputStream()
        var sequence = 0
        writePage(out, listOf(opusHead(inputRate, preSkip)), granule = 0, flags = FLAG_BOS, sequence = sequence++)
        writePage(out, listOf(opusTags()), granule = 0, flags = 0, sequence = sequence++)
        val end = preSkip + inputSamples * 48_000 / inputRate
        var granule = preSkip.toLong()
        var pageGranule = 0L // granules must not go back, even when padding is trimmed
        val page = mutableListOf<ByteArray>()
        var segments = 0
        packets.forEachIndexed { i, packet ->
            val needed = packet.size / 255 + 1
            require(needed <= MAX_SEGMENTS) { "Opus packet too large" }
            if (page.isNotEmpty() && (segments + needed > MAX_SEGMENTS || page.size == PACKETS_PER_PAGE)) {
                writePage(out, page, granule, flags = 0, sequence = sequence++)
                pageGranule = granule
                page.clear()
                segments = 0
            }
            granule += samplesAt48k(packet)
            page += packet
            segments += needed
            if (i == packets.lastIndex) {
                // The end granule is what the decoder keeps: it drops the padding of the last frame.
                writePage(out, page, maxOf(minOf(granule, end), pageGranule), FLAG_EOS, sequence)
            }
        }
        return out.toByteArray()
    }

    /** Samples at 48 kHz one Opus packet decodes to, from its TOC byte (RFC 6716 §3.1). */
    fun samplesAt48k(packet: ByteArray): Int {
        if (packet.isEmpty()) return 0
        val toc = packet[0].toInt() and 0xFF
        val config = toc shr 3
        val frame = when {
            config < 12 -> intArrayOf(480, 960, 1920, 2880)[config % 4]
            config < 16 -> intArrayOf(480, 960)[config % 2]
            else -> intArrayOf(120, 240, 480, 960)[config % 4]
        }
        val frames = when (toc and 3) {
            0 -> 1
            1, 2 -> 2
            else -> if (packet.size > 1) packet[1].toInt() and 0x3F else 0
        }
        return frame * frames
    }

    private fun opusHead(inputRate: Int, preSkip: Int): ByteArray =
        ByteBuffer.allocate(19).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("OpusHead".toByteArray(Charsets.US_ASCII))
            put(1) // version
            put(1) // mono
            putShort(preSkip.toShort())
            putInt(inputRate)
            putShort(0) // output gain
            put(0) // mapping family 0: mono or stereo
        }.array()

    private fun opusTags(): ByteArray = ByteBuffer.allocate(8 + 4 + VENDOR.size + 4).order(ByteOrder.LITTLE_ENDIAN).apply {
        put("OpusTags".toByteArray(Charsets.US_ASCII))
        putInt(VENDOR.size)
        put(VENDOR)
        putInt(0) // no user comments
    }.array()

    private fun writePage(out: ByteArrayOutputStream, packets: List<ByteArray>, granule: Long, flags: Int, sequence: Int) {
        val lacing = ByteArrayOutputStream()
        packets.forEach { p ->
            repeat(p.size / 255) { lacing.write(255) }
            lacing.write(p.size % 255)
        }
        val table = lacing.toByteArray()
        val body = packets.sumOf { it.size }
        val page = ByteBuffer.allocate(27 + table.size + body).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("OggS".toByteArray(Charsets.US_ASCII))
            put(0) // version
            put(flags.toByte())
            putLong(granule)
            putInt(SERIAL)
            putInt(sequence)
            putInt(0) // CRC, filled below
            put(table.size.toByte())
            put(table)
            packets.forEach { put(it) }
        }.array()
        ByteBuffer.wrap(page).order(ByteOrder.LITTLE_ENDIAN).putInt(22, crc(page))
        out.write(page)
    }

    /** Ogg's CRC-32: polynomial 0x04C11DB7, no reflection, initial value and final XOR 0. */
    fun crc(bytes: ByteArray): Int {
        var crc = 0
        for (b in bytes) {
            crc = crc xor ((b.toInt() and 0xFF) shl 24)
            repeat(8) { crc = if (crc < 0) (crc shl 1) xor 0x04C11DB7 else crc shl 1 }
        }
        return crc
    }
}
