package com.trangnx.ttsbrowser.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.TtsBrowserApp
import com.trangnx.ttsbrowser.data.settings.SettingsRepository
import com.trangnx.ttsbrowser.data.settings.VieneuServer
import com.trangnx.ttsbrowser.tts.vieneu.VieneuTtsClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Connection check, voice list and YouTube cloning for the VieNeu voice source. */
class VieneuSettingsViewModel internal constructor(
    private val repository: SettingsRepository,
    private val clientFor: (VieneuServer) -> VieneuTtsClient?,
    private val samplePlayer: SampleAudioPlayer,
) : ViewModel() {
    private val _connection = MutableStateFlow<ConnectionState>(ConnectionState.Idle)
    val connection = _connection.asStateFlow()
    private val _voices = MutableStateFlow<VoiceListState>(VoiceListState.Idle)
    val voices = _voices.asStateFlow()
    private val _clone = MutableStateFlow<CloneState>(CloneState.Editing)
    val clone = _clone.asStateFlow()
    private val _sampleError = MutableStateFlow<VieneuMessage?>(null)
    val sampleError = _sampleError.asStateFlow()
    private var voicesJob: Job? = null
    private var cloneJob: Job? = null

    /** Saves the address and token, then checks them against the gateway's /health. */
    fun saveAndCheck(baseUrl: String, token: String) {
        val server = VieneuServer(baseUrl.trim(), token.trim())
        val client = clientFor(server)
        if (client == null) {
            _connection.value = ConnectionState.Failed(VieneuMessage(R.string.vieneu_error_url))
            return
        }
        _connection.value = ConnectionState.Checking
        viewModelScope.launch {
            try {
                repository.setVieneuServer(server)
                _connection.value = ConnectionState.Connected(client.health())
                loadVoices(client)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _connection.value = ConnectionState.Failed(vieneuMessage(e))
            }
        }
    }

    /** Lists the voices of the saved server; does nothing until an address is saved. */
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
                CloneState.Done(client.cloneFromYoutube(url.trim(), name.trim(), startSeconds)).also { loadVoices(client) }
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
                VieneuSettingsViewModel(container.settingsRepository, container::vieneuClient, SampleAudioPlayer(app))
            }
        }
    }
}
