package com.trangnx.ttsbrowser.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class OggOpusWriterTest {
    private data class Page(val flags: Int, val granule: Long, val sequence: Int, val packets: List<ByteArray>, val crcOk: Boolean)

    /** Splits an Ogg file into pages, checking each CRC. */
    private fun pages(ogg: ByteArray): List<Page> {
        val out = mutableListOf<Page>()
        var pos = 0
        while (pos < ogg.size) {
            val buf = ByteBuffer.wrap(ogg).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals("OggS", String(ogg, pos, 4, Charsets.US_ASCII))
            val segments = ogg[pos + 26].toInt() and 0xFF
            val lacing = (0 until segments).map { ogg[pos + 27 + it].toInt() and 0xFF }
            val packets = mutableListOf<ByteArray>()
            var body = pos + 27 + segments
            var size = 0
            lacing.forEach { l ->
                size += l
                if (l < 255) { packets += ogg.copyOfRange(body, body + size); body += size; size = 0 }
            }
            val page = ogg.copyOfRange(pos, body)
            val stored = buf.getInt(pos + 22)
            ByteBuffer.wrap(page).order(ByteOrder.LITTLE_ENDIAN).putInt(22, 0)
            out += Page(ogg[pos + 5].toInt(), buf.getLong(pos + 6), buf.getInt(pos + 18), packets, OggOpusWriter.crc(page) == stored)
            pos = body
        }
        return out
    }

    /** A CELT 20 ms mono frame (config 31, code 0) of [size] bytes. */
    private fun packet(size: Int) = ByteArray(size).also { it[0] = (31 shl 3).toByte() }

    @Test fun `known Ogg CRC`() {
        // The CRC of "OggS" under Ogg's unreflected CRC-32.
        assertEquals(0x5FB0A94F, OggOpusWriter.crc("OggS".toByteArray(Charsets.US_ASCII)))
    }

    @Test fun `packet durations come from the TOC byte`() {
        assertEquals(960, OggOpusWriter.samplesAt48k(packet(10)))
        assertEquals(1920, OggOpusWriter.samplesAt48k(byteArrayOf(((31 shl 3) or 1).toByte())))
        assertEquals(2880, OggOpusWriter.samplesAt48k(byteArrayOf(((3 shl 3) or 3).toByte(), 1)))
        assertEquals(240 * 3, OggOpusWriter.samplesAt48k(byteArrayOf(((17 shl 3) or 3).toByte(), 3)))
    }

    @Test fun `header pages then audio pages with trimmed end granule`() {
        val packets = List(120) { packet(80) } + packet(300)
        val pages = pages(OggOpusWriter.write(packets, inputRate = 24_000, inputSamples = 24_000L * 2, preSkip = 312))
        assertTrue(pages.all { it.crcOk })
        assertEquals((0 until pages.size).toList(), pages.map { it.sequence })
        assertEquals(0x02, pages[0].flags)
        val head = ByteBuffer.wrap(pages[0].packets.single()).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("OpusHead", String(pages[0].packets.single(), 0, 8, Charsets.US_ASCII))
        assertEquals(312, head.getShort(10).toInt())
        assertEquals(24_000, head.getInt(12))
        assertEquals("OpusTags", String(pages[1].packets.single(), 0, 8, Charsets.US_ASCII))
        val audio = pages.drop(2)
        assertEquals(packets.map { it.size }, audio.flatMap { it.packets }.map { it.size })
        assertEquals(312L + 50 * 960, audio[0].granule)
        assertEquals(0x04, audio.last().flags)
        // 121 frames decode to 116 160 samples; the input was 96 000 at 48 kHz, so the end trims the rest.
        assertEquals(312L + 96_000, audio.last().granule)
        assertTrue(audio.zipWithNext().all { (a, b) -> a.granule <= b.granule })
    }
}
