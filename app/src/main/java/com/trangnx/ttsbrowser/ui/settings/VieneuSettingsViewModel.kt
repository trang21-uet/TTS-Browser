package com.trangnx.ttsbrowser.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.TtsBrowserApp
import com.trangnx.ttsbrowser.data.settings.SettingsRepository
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.data.settings.VieneuServer
import com.trangnx.ttsbrowser.tts.vieneu.VieneuPairingClient
import com.trangnx.ttsbrowser.tts.vieneu.VieneuTtsClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Pairing with the PC, voice list with demos and YouTube cloning for the VieNeu voice source. */
class VieneuSettingsViewModel internal constructor(
    private val repository: SettingsRepository,
    private val clientFor: (VieneuServer) -> VieneuTtsClient?,
    private val pairingClient: () -> VieneuPairingClient?,
    private val deviceName: String,
    private val samplePlayer: SampleAudioPlayer,
) : ViewModel() {
    /** Null until the first read; the screen shows a spinner meanwhile. */
    val settings = repository.speechSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null as SpeechSettings?)
    private val _connection = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    val connection = _connection.asStateFlow()
    private val _voices = MutableStateFlow<VoiceListState>(VoiceListState.Idle)
    val voices = _voices.asStateFlow()
    private val _clone = MutableStateFlow<CloneState>(CloneState.Editing)
    val clone = _clone.asStateFlow()
    private val _sampleError = MutableStateFlow<VieneuMessage?>(null)
    val sampleError = _sampleError.asStateFlow()
    private val _demo = MutableStateFlow<DemoState>(DemoState.Idle)
    val demo = _demo.asStateFlow()
    /** Demos already fetched this visit, by voice name; the gateway keeps them anyway. */
    private val demoCache = mutableMapOf<String, ByteArray>()
    private var pairJob: Job? = null
    private var voicesJob: Job? = null
    private var cloneJob: Job? = null
    private var demoJob: Job? = null

    /**
     * Pairs with the PC: shows a code, waits for the gateway manager's Đồng ý, saves the token,
     * then checks /health. Also how a phone the PC forgot pairs again; the old token stays until
     * a new one arrives.
     */
    fun connect() {
        val pairing = pairingClient()
        if (pairing == null) {
            _connection.value = ConnectionState.Failed(VieneuMessage(R.string.vieneu_error_url))
            return
        }
        pairJob?.cancel()
        _connection.value = ConnectionState.Checking
        pairJob = viewModelScope.launch {
            try {
                val token = pairing.pair(deviceName) { _connection.value = ConnectionState.Pairing(it) }
                _connection.value = ConnectionState.Checking
                repository.setVieneuToken(token)
                val client = requireNotNull(clientFor(VieneuServer(token = token)))
                _connection.value = ConnectionState.Connected(client.health())
                loadVoices(client)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _connection.value = ConnectionState.Failed(vieneuMessage(e))
            }
        }
    }

    /** Stops waiting; the request on the PC runs out by itself. */
    fun cancelConnect() {
        pairJob?.cancel()
        _connection.value = ConnectionState.Idle
    }

    /** Lists the gateway's voices with the saved token. */
    fun refreshVoices() {
        viewModelScope.launch { savedClient()?.let(::loadVoices) }
    }

    fun selectVoice(name: String) {
        viewModelScope.launch {
            try {
                repository.setVieneuVoice(name)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _voices.value = VoiceListState.Failed(VieneuMessage(R.string.settings_save_error))
            }
        }
    }

    /** The caller only calls this after the user ticked the consent box. */
    fun cloneFromYoutube(url: String, name: String, startSeconds: Double?) {
        if (_clone.value == CloneState.Working) return
        _clone.value = CloneState.Working
        cloneJob = viewModelScope.launch {
            val client = savedClient()
            _clone.value = if (client == null) {
                CloneState.Failed(VieneuMessage(R.string.vieneu_error_url))
            } else try {
                CloneState.Done(client.cloneFromYoutube(url.trim(), name.trim(), startSeconds)).also {
                    demoCache.remove(it.voice.name) // Same name again: the old demo is another voice.
                    loadVoices(client)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                CloneState.Failed(vieneuMessage(e))
            }
        }
    }

    /** Back to the form, fields kept, e.g. to try another start time. */
    fun editClone() {
        cloneJob?.cancel()
        _clone.value = CloneState.Editing
    }

    fun playSample(path: String) {
        _sampleError.value = null
        viewModelScope.launch {
            try {
                val client = savedClient() ?: return@launch
                samplePlayer.play(client.sample(path))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _sampleError.value = vieneuMessage(e)
            }
        }
    }

    /** Plays [voice]'s demo; a second tap on another voice replaces the first. */
    fun playDemo(voice: String) {
        demoJob?.cancel()
        _demo.value = DemoState.Loading(voice)
        demoJob = viewModelScope.launch {
            val cached = demoCache[voice]
            val client = if (cached == null) savedClient() else null
            _demo.value = if (cached == null && client == null) {
                DemoState.Failed(voice, VieneuMessage(R.string.vieneu_error_url))
            } else try {
                samplePlayer.play(cached ?: requireNotNull(client).demo(voice).also { demoCache[voice] = it })
                DemoState.Idle
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DemoState.Failed(voice, vieneuMessage(e))
            }
        }
    }

    private suspend fun savedClient(): VieneuTtsClient? = clientFor(repository.speechSettings.first().vieneuServer)

    private fun loadVoices(client: VieneuTtsClient) {
        voicesJob?.cancel()
        _voices.value = VoiceListState.Loading
        voicesJob = viewModelScope.launch {
            _voices.value = try {
                VoiceListState.Loaded(client.voices())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                VoiceListState.Failed(vieneuMessage(e))
            }
        }
    }

    override fun onCleared() {
        samplePlayer.release()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as TtsBrowserApp
                val container = app.container
                VieneuSettingsViewModel(
                    container.settingsRepository, container::vieneuClient, container::vieneuPairingClient,
                    VieneuPairingClient.phoneName(), SampleAudioPlayer(app),
                )
            }
        }
    }
}
