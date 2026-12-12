package com.trangnx.ttsbrowser.ui.settings

import androidx.annotation.StringRes
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.tts.vieneu.ClonedVoice
import com.trangnx.ttsbrowser.tts.vieneu.VieneuException
import com.trangnx.ttsbrowser.tts.vieneu.VieneuPairingClient
import com.trangnx.ttsbrowser.tts.vieneu.VieneuVoice
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

/** A message for the user: a string resource, or the gateway's own (already Vietnamese) text. */
data class VieneuMessage(@param:StringRes val res: Int, val serverText: String? = null)

sealed interface ConnectionState {
    data object Idle : ConnectionState
    data object Checking : ConnectionState
    /** Waiting for the PC to approve; [code] is the same 6 digits the gateway manager shows. */
    data class Pairing(val code: String) : ConnectionState
    data class Connected(val backend: String) : ConnectionState
    data class Failed(val message: VieneuMessage) : ConnectionState
}

sealed interface VoiceListState {
    data object Idle : VoiceListState
    data object Loading : VoiceListState
    data class Loaded(val voices: List<VieneuVoice>) : VoiceListState
    data class Failed(val message: VieneuMessage) : VoiceListState
}

/** The voice demo being fetched or played; one at a time. */
sealed interface DemoState {
    data object Idle : DemoState
    data class Loading(val voice: String) : DemoState
    data class Failed(val voice: String, val message: VieneuMessage) : DemoState
}

sealed interface CloneState {
    data object Editing : CloneState
    data object Working : CloneState
    data class Done(val voice: ClonedVoice) : CloneState
    data class Failed(val message: VieneuMessage) : CloneState
}

/** What went wrong talking to the gateway, in words the user can act on. */
internal fun vieneuMessage(error: Throwable): VieneuMessage = when (error) {
    is VieneuException -> when {
        error.code == VieneuPairingClient.PAIRING_CLOSED -> VieneuMessage(R.string.vieneu_pair_closed)
        error.code == VieneuPairingClient.PAIR_DENIED -> VieneuMessage(R.string.vieneu_pair_denied)
        error.code == VieneuPairingClient.PAIR_EXPIRED -> VieneuMessage(R.string.vieneu_pair_expired)
        error.code == VieneuPairingClient.PAIR_UNSUPPORTED -> VieneuMessage(R.string.vieneu_pair_unsupported)
        // The PC no longer knows this phone (device deleted there): pairing again fixes it.
        error.status == 401 -> VieneuMessage(R.string.vieneu_error_unauthorized)
        else -> VieneuMessage(R.string.vieneu_error_server, error.message)
    }
    is InterruptedIOException -> VieneuMessage(R.string.vieneu_error_timeout)
    is UnknownHostException, is ConnectException -> VieneuMessage(R.string.vieneu_error_unreachable)
    is SSLException -> VieneuMessage(R.string.vieneu_error_tls)
    else -> VieneuMessage(R.string.vieneu_error_generic)
}

/**
 * Seconds from "90", "1:30" or "1:02:03"; null for blank input (the gateway then picks the
 * sample itself). Returns -1.0 when the text is not a valid time.
 */
internal fun parseStartSeconds(input: String): Double? {
    val text = input.trim()
    if (text.isEmpty()) return null
    val parts = text.split(':')
    if (parts.size > 3 || parts.any { it.isEmpty() }) return INVALID_TIME
    val numbers = parts.map { it.toDoubleOrNull()?.takeIf { n -> n.isFinite() && n >= 0 } ?: return INVALID_TIME }
    // Minutes and seconds after the first part must stay under 60.
    if (numbers.drop(1).any { it >= 60 }) return INVALID_TIME
    val seconds = numbers.fold(0.0) { total, n -> total * 60 + n }
    return if (seconds <= MAX_START_SECONDS) seconds else INVALID_TIME
}

/** "123456" as "123 456", easier to compare at a glance. */
internal fun formatPairCode(code: String): String = if (code.length == 6) "${code.take(3)} ${code.drop(3)}" else code

internal const val INVALID_TIME = -1.0
private const val MAX_START_SECONDS = 6 * 3600.0
