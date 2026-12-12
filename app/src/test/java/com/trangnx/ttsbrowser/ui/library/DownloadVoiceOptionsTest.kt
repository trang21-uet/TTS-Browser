package com.trangnx.ttsbrowser.ui.library

import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.download.DownloadVoice
import com.trangnx.ttsbrowser.tts.vieneu.VieneuVoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadVoiceOptionsTest {

    private val hoaiMy = SpeechSettings.EDGE_VOICES[0]
    private val namMinh = SpeechSettings.EDGE_VOICES[1]

    private val labels = DownloadVoiceLabels(
        textOnlyGroup = "Không tạo audio",
        textOnly = "Chỉ tải chữ",
        edgeGroup = "Edge TTS",
        edgeSource = "Edge",
        vieneuGroup = "VieNeu",
        vieneuDefault = "VieNeu mặc định",
        cloned = "Giọng clone",
        edgeNames = mapOf(hoaiMy to "Hoài My", namMinh to "Nam Minh"),
        speedPitch = { rate, pitch -> "Tốc độ $rate× · cao độ $pitch×" },
    )

    private val voices = listOf(VieneuVoice("Giọng đọc đêm", "", cloned = true), VieneuVoice("Ngọc", "Nữ miền Bắc", cloned = false))

    @Test
    fun `groups come in order text only, Edge, VieNeu, with cloned voices tagged`() {
        val groups = downloadVoiceGroups(SpeechSettings(), voices, null, labels)

        assertEquals(listOf("Không tạo audio", "Edge TTS", "VieNeu"), groups.map { it.title })
        assertEquals(listOf("Chỉ tải chữ"), groups[0].options.map { it.title })
        assertEquals(listOf("Hoài My", "Nam Minh"), groups[1].options.map { it.title })
        assertEquals(listOf("Giọng đọc đêm", "Ngọc"), groups[2].options.map { it.title })
        assertEquals(listOf("Giọng clone", null), groups[2].options.map { it.tag })
    }

    @Test
    fun `no VieNeu group without a connected server`() {
        val groups = downloadVoiceGroups(SpeechSettings(engine = SpeechEngine.Edge), emptyList(), null, labels)

        assertEquals(listOf("Không tạo audio", "Edge TTS"), groups.map { it.title })
    }

    @Test
    fun `the VieNeu voice playback uses is offered first even when the server did not answer`() {
        val settings = SpeechSettings(engine = SpeechEngine.VieNeu, vieneuVoice = "")

        val groups = downloadVoiceGroups(settings, emptyList(), DownloadVoice.from(settings), labels)

        assertEquals(listOf("VieNeu mặc định"), groups[2].options.map { it.title })
    }

    @Test
    fun `selected row names the source and Edge speed`() {
        val edge = downloadVoiceSelected(DownloadVoice(SpeechEngine.Edge, hoaiMy, 1.2f, 1f), voices, labels)
        val clone = downloadVoiceSelected(DownloadVoice(SpeechEngine.VieNeu, "Giọng đọc đêm"), voices, labels)
        val none = downloadVoiceSelected(null, voices, labels)

        assertEquals("Hoài My · Edge", edge.title)
        assertEquals("Tốc độ 1.2× · cao độ 1.0×", edge.detail)
        assertEquals("Giọng đọc đêm · VieNeu", clone.title)
        assertEquals("Giọng clone", clone.detail)
        assertEquals("Chỉ tải chữ", none.title)
    }

    @Test
    fun `every option key leads back to its voice`() {
        val settings = SpeechSettings(engine = SpeechEngine.Edge, rate = 1.5f, pitch = 0.9f)
        val keys = downloadVoiceGroups(settings, voices, null, labels).flatMap { group -> group.options.map { it.key } }

        val picked = keys.map { downloadVoiceFor(it, null, settings) }

        assertNull(picked[0])
        assertEquals(DownloadVoice(SpeechEngine.Edge, namMinh, 1.5f, 0.9f), picked[2])
        assertEquals(DownloadVoice(SpeechEngine.VieNeu, "Giọng đọc đêm"), picked[3])
    }

    @Test
    fun `switching Edge voice keeps the speed set, other engines start Edge at normal`() {
        val current = DownloadVoice(SpeechEngine.Edge, hoaiMy, 1.3f, 1.1f)
        val vieneuPlays = SpeechSettings(engine = SpeechEngine.VieNeu, rate = 2f)

        assertEquals(DownloadVoice(SpeechEngine.Edge, namMinh, 1.3f, 1.1f), downloadVoiceFor("edge:$namMinh", current, vieneuPlays))
        assertEquals(DownloadVoice(SpeechEngine.Edge, namMinh, 1f, 1f), downloadVoiceFor("edge:$namMinh", null, vieneuPlays))
    }

    @Test
    fun `selected key matches its option in the groups`() {
        val choice = DownloadVoice(SpeechEngine.VieNeu, "Ngọc")
        val selected = downloadVoiceSelected(choice, voices, labels)
        val keys = downloadVoiceGroups(SpeechSettings(), voices, choice, labels).flatMap { g -> g.options.map { it.key } }

        assertEquals(true, selected.key in keys)
    }
}
