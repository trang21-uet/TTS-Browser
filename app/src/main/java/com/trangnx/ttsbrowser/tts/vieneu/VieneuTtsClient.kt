package com.trangnx.ttsbrowser.tts.vieneu

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Talks to the voice gateway (server/voice-gateway) in front of VieNeu-TTS. One client per
 * base URL and token; share [http] between clients so they reuse one connection pool.
 */
class VieneuTtsClient(
    private val baseUrl: HttpUrl,
    private val token: String,
    http: OkHttpClient = defaultHttp(),
) {
    // Per call kind: a sentence must not stall the reader, a clone downloads and cuts audio first.
    private val speechHttp = http.newBuilder().callTimeout(SPEECH_TIMEOUT_S, TimeUnit.SECONDS).build()
    private val quickHttp = http.newBuilder().callTimeout(QUICK_TIMEOUT_S, TimeUnit.SECONDS).build()
    private val cloneHttp = http.newBuilder()
        .readTimeout(CLONE_TIMEOUT_S, TimeUnit.SECONDS)
        .callTimeout(CLONE_TIMEOUT_S, TimeUnit.SECONDS)
        .build()

    /** One sentence as a WAV file, made at normal speed. */
    suspend fun synthesize(text: String, voice: String): ByteArray {
        val body = VieneuJson.speechRequest(text, voice, SAMPLE_RATE)
        val reply = speechHttp.fetch(post("v1/audio/speech", body), MAX_SENTENCE_PCM_BYTES).requireSuccess()
        if (reply.contentType?.startsWith("application/json") == true) throw IOException("Gateway sent no audio")
        if (reply.body.size < 2) throw IOException("Gateway sent empty audio")
        return PcmWav.wrapMono16(reply.body, SAMPLE_RATE)
    }

    /** Checks the token and that VieNeu answers; returns its backend name. */
    suspend fun health(): String = VieneuJson.healthBackend(quickHttp.fetch(get("health"), MAX_JSON_BYTES).requireSuccess().body)

    suspend fun voices(): List<VieneuVoice> = VieneuJson.voices(quickHttp.fetch(get("v1/voices"), MAX_JSON_BYTES).requireSuccess().body)

    /** The caller has confirmed the user may use this voice: the gateway refuses without consent. */
    suspend fun cloneFromYoutube(url: String, name: String, startSeconds: Double?): ClonedVoice {
        val body = VieneuJson.cloneRequest(url, name, startSeconds)
        return VieneuJson.clonedVoice(cloneHttp.fetch(post("voices/from-youtube", body), MAX_JSON_BYTES).requireSuccess().body)
    }

    /** The cut sample of a cloned voice, a WAV file. [path] comes from [ClonedVoice.samplePath]. */
    suspend fun sample(path: String): ByteArray = quickHttp.fetch(get(path), MAX_SAMPLE_BYTES).requireSuccess().body

    /**
     * A short demo of [voice], a WAV file the gateway made ahead of time. A voice without one yet
     * is made on request, so this waits as long as a sentence.
     */
    suspend fun demo(voice: String): ByteArray {
        val url = url("v1/voices/demo").newBuilder().addQueryParameter("voice", voice).build()
        return speechHttp.fetch(request(url).get().build(), MAX_SAMPLE_BYTES).requireSuccess().body
    }

    private fun url(path: String): HttpUrl =
        requireNotNull(baseUrl.resolve(path.trimStart('/'))) { "Bad gateway path" }

    private fun get(path: String) = request(path).get().build()

    private fun post(path: String, json: String) = request(path).post(json.toRequestBody(JSON)).build()

    private fun request(path: String) = request(url(path))

    private fun request(url: HttpUrl) = Request.Builder().url(url).apply {
        if (token.isNotBlank()) header("Authorization", "Bearer $token")
    }

    companion object {
        const val SAMPLE_RATE = 24_000
        private const val SPEECH_TIMEOUT_S = 30L
        private const val QUICK_TIMEOUT_S = 15L
        private const val CLONE_TIMEOUT_S = 150L
        private const val MAX_JSON_BYTES = 512L * 1024
        private const val MAX_SAMPLE_BYTES = 4L * 1024 * 1024
        /** 8 MiB is about 87 s of 24 kHz speech, far past any sentence. */
        private const val MAX_SENTENCE_PCM_BYTES = 8L * 1024 * 1024
        private val JSON = "application/json; charset=utf-8".toMediaType()

        fun defaultHttp(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS) // A sleeping PC should fall back fast.
            .readTimeout(20, TimeUnit.SECONDS)
            .build()

        /**
         * The gateway root from user input, or null. Only http(s), no user info, query or fragment;
         * the path always ends with "/" so relative API paths resolve under it.
         */
        fun parseBaseUrl(input: String): HttpUrl? {
            val url = input.trim().toHttpUrlOrNull() ?: return null
            if (url.username.isNotEmpty() || url.password.isNotEmpty()) return null
            if (url.query != null || url.fragment != null) return null
            val path = url.encodedPath.let { if (it.endsWith("/")) it else "$it/" }
            return url.newBuilder().encodedPath(path).build()
        }
    }
}
