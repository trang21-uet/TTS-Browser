package com.trangnx.ttsbrowser.ui.library

import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.download.DownloadVoice
import com.trangnx.ttsbrowser.tts.vieneu.VieneuVoice
import com.trangnx.ttsbrowser.ui.common.MenuGroup
import com.trangnx.ttsbrowser.ui.common.MenuOption

/**
 * Words of the download voice menu, read from resources by the sheet so the mapping below stays plain
 * Kotlin. [speedPitch] makes the Edge detail line ("Tốc độ 1,2× · cao độ 1,0×").
 */
data class DownloadVoiceLabels(
    val textOnlyGroup: String,
    val textOnly: String,
    val edgeGroup: String,
    val edgeSource: String,
    val vieneuGroup: String,
    val vieneuDefault: String,
    val cloned: String,
    val edgeNames: Map<String, String>,
    val speedPitch: (rate: Float, pitch: Float) -> String,
)

/**
 * The voices a download can make audio with, as [MenuField][com.trangnx.ttsbrowser.ui.common.MenuField]
 * groups: Không tạo audio, Edge TTS, then VieNeu. VieNeu shows only the voices its server listed (cloned
 * ones tagged "Giọng clone"), plus the one playback or [current] uses; with none the group is left out,
 * so an unconnected server is not offered.
 */
fun downloadVoiceGroups(
    settings: SpeechSettings,
    vieneuVoices: List<VieneuVoice>,
    current: DownloadVoice?,
    labels: DownloadVoiceLabels,
): List<MenuGroup> {
    val textOnly = MenuGroup(labels.textOnlyGroup, listOf(MenuOption(KEY_NONE, labels.textOnly)))
    val edge = MenuGroup(
        labels.edgeGroup,
        SpeechSettings.EDGE_VOICES.map { MenuOption(edgeKey(it), labels.edgeNames[it] ?: it) },
    )
    val vieneu = vieneuChoices(settings, vieneuVoices, current).map { voice ->
        MenuOption(vieneuKey(voice.name), vieneuName(voice.name, labels), tag = labels.cloned.takeIf { voice.cloned })
    }
    return listOfNotNull(textOnly, edge, vieneu.takeIf { it.isNotEmpty() }?.let { MenuGroup(labels.vieneuGroup, it) })
}

/**
 * The closed row of the menu for [choice]: name and source on the first line ("Hoài My · Edge"), what
 * goes into the audio on the second (Edge speed and pitch, "Giọng clone").
 */
fun downloadVoiceSelected(choice: DownloadVoice?, vieneuVoices: List<VieneuVoice>, labels: DownloadVoiceLabels): MenuOption =
    when (choice?.engine) {
        null, SpeechEngine.System -> MenuOption(KEY_NONE, labels.textOnly)
        SpeechEngine.Edge -> MenuOption(
            edgeKey(choice.voice),
            "${labels.edgeNames[choice.voice] ?: choice.voice} · ${labels.edgeSource}",
            detail = labels.speedPitch(choice.rate, choice.pitch),
        )
        SpeechEngine.VieNeu -> MenuOption(
            vieneuKey(choice.voice),
            "${vieneuName(choice.voice, labels)} · ${labels.vieneuGroup}",
            detail = labels.cloned.takeIf { vieneuVoices.any { it.name == choice.voice && it.cloned } },
        )
    }

/**
 * The voice behind a menu [key]. Picking another Edge voice keeps the speed and pitch already set; coming
 * from elsewhere, Edge starts at playback's own when Edge is what plays, otherwise at normal.
 */
fun downloadVoiceFor(key: String, current: DownloadVoice?, settings: SpeechSettings): DownloadVoice? = when {
    key.startsWith(EDGE_PREFIX) -> {
        val keep = current?.takeIf { it.engine == SpeechEngine.Edge }
        val playsEdge = settings.engine == SpeechEngine.Edge
        DownloadVoice(
            SpeechEngine.Edge,
            key.removePrefix(EDGE_PREFIX),
            keep?.rate ?: if (playsEdge) settings.rate else 1f,
            keep?.pitch ?: if (playsEdge) settings.pitch else 1f,
        )
    }
    key.startsWith(VIENEU_PREFIX) -> DownloadVoice(SpeechEngine.VieNeu, key.removePrefix(VIENEU_PREFIX))
    else -> null
}

private fun vieneuChoices(settings: SpeechSettings, listed: List<VieneuVoice>, current: DownloadVoice?): List<VieneuVoice> {
    val extra = listOfNotNull(
        settings.vieneuVoice.takeIf { settings.engine == SpeechEngine.VieNeu },
        current?.voice?.takeIf { current.engine == SpeechEngine.VieNeu },
    ).map { name -> listed.firstOrNull { it.name == name } ?: VieneuVoice(name, "", cloned = false) }
    return (extra + listed).distinctBy { it.name }
}

private fun vieneuName(name: String, labels: DownloadVoiceLabels) = name.ifBlank { labels.vieneuDefault }

private const val KEY_NONE = "none"
private const val EDGE_PREFIX = "edge:"
private const val VIENEU_PREFIX = "vieneu:"

private fun edgeKey(voice: String) = EDGE_PREFIX + voice
private fun vieneuKey(voice: String) = VIENEU_PREFIX + voice
