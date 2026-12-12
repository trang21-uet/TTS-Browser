package com.trangnx.ttsbrowser.tts.vieneu

import android.os.Build
import kotlinx.coroutines.delay
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.TimeUnit

/** A pairing request the gateway accepted; [code] is shown on the phone and on the PC. */
data class PairTicket(val id: String, val code: String, val expiresInSeconds: Int)

sealed interface PairStatus {
    data object Pending : PairStatus
    data class Approved(val token: String) : PairStatus
    data object Denied : PairStatus
    /** Unknown to the gateway: expired, or the gateway restarted. */
    data object Expired : PairStatus
}

/**
 * Asks the voice gateway for a token without typing one: the person at the PC sees the
 * request in the gateway manager and approves it. See server/voice-gateway/voice_gateway/pairing.py.
 */
class VieneuPairingClient(private val baseUrl: HttpUrl, http: OkHttpClient) {
    private val startHttp = http.newBuilder().callTimeout(START_TIMEOUT_S, TimeUnit.SECONDS).build()
    // The gateway holds each poll up to WAIT_S seconds; leave room for the tunnel on top.
    private val pollHttp = http.newBuilder()
        .readTimeout(WAIT_S + 15, TimeUnit.SECONDS)
        .callTimeout(WAIT_S + 20, TimeUnit.SECONDS)
        .build()

    suspend fun start(deviceName: String): PairTicket {
        val body = JSONObject().put("name", deviceName.take(MAX_NAME_CHARS)).toString().toRequestBody(JSON)
        val reply = startHttp.fetch(Request.Builder().url(url("pair")).post(body).build(), MAX_JSON_BYTES)
        // A gateway from before pairing has no /pair route at all.
        if (reply.status == 404 || reply.status == 405) throw VieneuException(reply.status, PAIR_UNSUPPORTED, "")
        val json = parse(reply.requireSuccess().body)
        return PairTicket(json.getString("pair_id"), json.getString("code"), json.optInt("expires_in", 120))
    }

    /** Waits on the gateway until the answer changes or [WAIT_S] seconds pass. */
    suspend fun poll(id: String): PairStatus {
        val url = url("pair/").newBuilder().addPathSegment(id)
            .addQueryParameter("wait", WAIT_S.toString()).build()
        val reply = try {
            pollHttp.fetch(Request.Builder().url(url).get().build(), MAX_JSON_BYTES)
        } catch (_: InterruptedIOException) {
            return PairStatus.Pending // the tunnel dropped a long wait: just ask again
        }
        if (reply.status == 404) return PairStatus.Expired
        if (reply.status in TUNNEL_TIMEOUTS) return PairStatus.Pending
        val json = parse(reply.requireSuccess().body)
        return when (json.optString("status")) {
            "approved" -> PairStatus.Approved(json.getString("token"))
            "denied" -> PairStatus.Denied
            "pending" -> PairStatus.Pending
            else -> throw IOException("Unexpected pairing status")
        }
    }

    /**
     * Runs one pairing to the end and returns the new token. [onCode] gets the code to show
     * once the gateway has the request. Throws [VieneuException] with [PAIR_DENIED] or
     * [PAIR_EXPIRED] when the PC says no or the request runs out; cancel to stop waiting.
     */
    suspend fun pair(deviceName: String, now: () -> Long = System::currentTimeMillis, onCode: (String) -> Unit): String {
        val ticket = start(deviceName)
        onCode(ticket.code)
        val deadline = now() + ticket.expiresInSeconds * 1_000L
        while (now() < deadline) {
            when (val status = poll(ticket.id)) {
                is PairStatus.Approved -> return status.token
                PairStatus.Denied -> throw VieneuException(403, PAIR_DENIED, "")
                PairStatus.Expired -> break
                PairStatus.Pending -> delay(RETRY_PAUSE_MS) // a quick answer means no long wait: don't spin
            }
        }
        throw VieneuException(404, PAIR_EXPIRED, "")
    }

    private fun url(path: String): HttpUrl = requireNotNull(baseUrl.resolve(path)) { "Bad gateway path" }

    private fun parse(body: ByteArray): JSONObject = try {
        JSONObject(body.toString(Charsets.UTF_8))
    } catch (e: JSONException) {
        throw IOException("Unexpected gateway reply", e)
    }

    companion object {
        const val PAIRING_CLOSED = "pairing_closed"
        const val PAIR_UNSUPPORTED = "pair_unsupported"
        const val PAIR_DENIED = "pair_denied"
        const val PAIR_EXPIRED = "pair_expired"
        const val MAX_NAME_CHARS = 40
        private const val WAIT_S = 25L
        private const val START_TIMEOUT_S = 15L
        private const val RETRY_PAUSE_MS = 1_000L
        private const val MAX_JSON_BYTES = 64L * 1024
        /** Cloudflare's answers when the PC side took too long (524) or went away for a moment. */
        private val TUNNEL_TIMEOUTS = setOf(502, 504, 524)
        private val JSON = "application/json; charset=utf-8".toMediaType()

        /** "Xiaomi 2211133G" style name the PC sees in the request. */
        fun phoneName(maker: String = Build.MANUFACTURER.orEmpty(), model: String = Build.MODEL.orEmpty()): String {
            val brand = maker.replaceFirstChar { it.uppercase() }
            val name = if (model.startsWith(brand, ignoreCase = true)) model else "$brand $model"
            return name.trim().take(MAX_NAME_CHARS)
        }
    }
}
