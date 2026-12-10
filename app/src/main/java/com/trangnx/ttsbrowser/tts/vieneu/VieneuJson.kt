package com.trangnx.ttsbrowser.tts.vieneu

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** A voice the server can speak with; [name] is what speech requests send. */
data class VieneuVoice(val name: String, val description: String, val cloned: Boolean)

/** A voice just cloned from YouTube; [samplePath] plays the cut sample back. */
data class ClonedVoice(val name: String, val samplePath: String, val sampleStart: Double, val sampleEnd: Double)

/** JSON in and out of the voice gateway (see server/voice-gateway). */
internal object VieneuJson {
    fun speechRequest(text: String, voice: String, sampleRate: Int): String = JSONObject()
        .put("input", text)
        .apply { if (voice.isNotBlank()) put("voice", voice) }
        .put("response_format", "pcm")
        .put("sample_rate", sampleRate)
        .toString()

    fun cloneRequest(url: String, name: String, startSeconds: Double?): String = JSONObject()
        .put("url", url)
        .put("name", name)
        .apply { if (startSeconds != null) put("start_seconds", startSeconds) }
        .put("consent", true)
        .toString()

    /** Cloned voices first, then the server's own, each group in server order. */
    fun voices(body: ByteArray): List<VieneuVoice> = parse(body) { json ->
        val data = json.getJSONArray("data")
        List(data.length()) { data.getJSONObject(it) }
            .mapNotNull { item ->
                val name = item.optString("name").ifBlank { item.optString("id") }
                name.takeIf { it.isNotBlank() }?.let {
                    VieneuVoice(it, item.optString("description"), item.optBoolean("cloned", false))
                }
            }
            .distinctBy { it.name }
            .sortedByDescending { it.cloned }
    }

    fun clonedVoice(body: ByteArray): ClonedVoice = parse(body) { json ->
        ClonedVoice(
            name = json.getString("voice"),
            samplePath = json.getString("sample_url"),
            sampleStart = json.optDouble("sample_start", 0.0),
            sampleEnd = json.optDouble("sample_end", 0.0),
        )
    }

    /** The VieNeu backend name (e.g. "pytorch") from the gateway's /health. */
    fun healthBackend(body: ByteArray): String = parse(body) { json ->
        json.optJSONObject("vieneu")?.optString("backend").orEmpty()
    }

    private fun <T> parse(body: ByteArray, read: (JSONObject) -> T): T = try {
        read(JSONObject(body.toString(Charsets.UTF_8)))
    } catch (e: JSONException) {
        throw IOException("Unexpected gateway reply", e)
    }
}
