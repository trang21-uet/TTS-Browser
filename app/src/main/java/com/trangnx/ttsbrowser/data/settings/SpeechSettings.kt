package com.trangnx.ttsbrowser.data.settings

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.trangnx.ttsbrowser.BuildConfig
import com.trangnx.ttsbrowser.tts.TtsEngine

enum class SpeechEngine { System, Edge, VieNeu }

/** The user's own voice gateway. [toString] hides the token so it never reaches a log. */
data class VieneuServer(val baseUrl: String = GATEWAY_URL, val token: String = "") {
    override fun toString() = "VieneuServer(baseUrl=$baseUrl, token=${if (token.isEmpty()) "" else "***"})"

    companion object {
        /** Fixed at build time; the app has no address field. */
        const val GATEWAY_URL = BuildConfig.VIENEU_GATEWAY_URL
    }
}

data class SpeechSettings(
    val engine: SpeechEngine = SpeechEngine.System,
    val edgeVoice: String = EDGE_VOICES.first(),
    val vieneuServer: VieneuServer = VieneuServer(),
    /** Blank: the server's default voice. */
    val vieneuVoice: String = "",
    val rate: Float = 1f,
    val pitch: Float = 1f,
) {
    companion object {
        val EDGE_VOICES = listOf("vi-VN-HoaiMyNeural", "vi-VN-NamMinhNeural")
    }
}

/** Keys retain the old rate preference for the system engine, so upgrades preserve its speed. */
internal object SpeechPreferences {
    val ENGINE = stringPreferencesKey("engine")
    val EDGE_VOICE = stringPreferencesKey("edgeVoice")
    val SYSTEM_RATE = floatPreferencesKey("rate")
    val EDGE_RATE = floatPreferencesKey("edgeRate")
    val SYSTEM_PITCH = floatPreferencesKey("systemPitch")
    val EDGE_PITCH = floatPreferencesKey("edgePitch")
    /** Lives in the credentials store, which is excluded from backups, not in the settings store. */
    val VIENEU_TOKEN = stringPreferencesKey("vieneuToken")
    val VIENEU_VOICE = stringPreferencesKey("vieneuVoice")
    val VIENEU_RATE = floatPreferencesKey("vieneuRate")
    val VIENEU_PITCH = floatPreferencesKey("vieneuPitch")
    const val MAX_VIENEU_VOICE_CHARS = 64

    fun engine(prefs: Preferences) = SpeechEngine.entries.firstOrNull { it.name == prefs[ENGINE] } ?: SpeechEngine.System
    fun rateKey(engine: SpeechEngine) = when (engine) {
        SpeechEngine.System -> SYSTEM_RATE
        SpeechEngine.Edge -> EDGE_RATE
        SpeechEngine.VieNeu -> VIENEU_RATE
    }
    fun pitchKey(engine: SpeechEngine) = when (engine) {
        SpeechEngine.System -> SYSTEM_PITCH
        SpeechEngine.Edge -> EDGE_PITCH
        SpeechEngine.VieNeu -> VIENEU_PITCH
    }
    fun clampRate(value: Float) = if (value.isFinite()) value.coerceIn(TtsEngine.MIN_RATE, TtsEngine.MAX_RATE) else 1f
    fun clampPitch(value: Float) = if (value.isFinite()) value.coerceIn(TtsEngine.MIN_PITCH, TtsEngine.MAX_PITCH) else 1f
    fun voice(value: String?) = value?.takeIf { it in SpeechSettings.EDGE_VOICES } ?: SpeechSettings.EDGE_VOICES.first()
    fun vieneuVoice(value: String?) = value.orEmpty().trim().take(MAX_VIENEU_VOICE_CHARS)

    fun read(prefs: Preferences, credentials: Preferences = emptyPreferences()): SpeechSettings {
        val engine = engine(prefs)
        return SpeechSettings(
            engine = engine,
            edgeVoice = voice(prefs[EDGE_VOICE]),
            vieneuServer = VieneuServer(token = credentials[VIENEU_TOKEN].orEmpty()),
            vieneuVoice = vieneuVoice(prefs[VIENEU_VOICE]),
            rate = clampRate(prefs[rateKey(engine)] ?: 1f),
            pitch = clampPitch(prefs[pitchKey(engine)] ?: 1f),
        )
    }
}
