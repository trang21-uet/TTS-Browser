package com.trangnx.ttsbrowser.tts.vieneu

import android.speech.tts.TextToSpeech
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.Buffer
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.io.InterruptedIOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** An error the gateway answered with `{"code", "message"}`; [message] is safe to show the user. */
class VieneuException(val status: Int, val code: String, message: String) : IOException(message)

/** A finished HTTP exchange whose body was read whole, but never past the caller's limit. */
internal class HttpReply(val status: Int, val body: ByteArray, val contentType: String?)

/** Runs [request] on OkHttp's dispatcher; cancelling the coroutine cancels the call. */
internal suspend fun OkHttpClient.fetch(request: Request, maxBytes: Long): HttpReply =
    suspendCancellableCoroutine { continuation ->
        val call = newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) continuation.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                val reply = try {
                    response.use { HttpReply(it.code, it.readBounded(maxBytes), it.header("Content-Type")) }
                } catch (e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(e)
                    return
                }
                if (continuation.isActive) continuation.resume(reply)
            }
        })
    }

private fun Response.readBounded(maxBytes: Long): ByteArray {
    val declared = body.contentLength()
    if (declared > maxBytes) throw IOException("Response too large")
    val source = body.source()
    val buffer = Buffer()
    while (source.read(buffer, 8_192) != -1L) {
        if (buffer.size > maxBytes) throw IOException("Response too large")
    }
    return buffer.readByteArray()
}

/** Throws [VieneuException] for an error reply; other replies are returned as they are. */
internal fun HttpReply.requireSuccess(): HttpReply {
    if (status in 200..299) return this
    val json = try {
        JSONObject(body.toString(Charsets.UTF_8))
    } catch (_: JSONException) { null }
    val code = json?.optString("code").orEmpty().ifBlank { "http_$status" }
    val message = json?.optString("message").orEmpty().ifBlank { "Máy chủ trả lỗi $status" }
    throw VieneuException(status, code, message.take(MAX_MESSAGE_CHARS))
}

/** Maps a failed sentence to the [TextToSpeech] error code carried by its TtsEvent. */
internal fun ttsErrorCode(error: Throwable): Int = when {
    error is VieneuException && error.status == 400 -> TextToSpeech.ERROR_INVALID_REQUEST
    error is VieneuException && error.status == 504 -> TextToSpeech.ERROR_NETWORK_TIMEOUT
    error is VieneuException -> TextToSpeech.ERROR_SERVICE
    error is InterruptedIOException -> TextToSpeech.ERROR_NETWORK_TIMEOUT
    else -> TextToSpeech.ERROR_NETWORK
}

private const val MAX_MESSAGE_CHARS = 300
