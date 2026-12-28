package com.trangnx.ttsbrowser.ui.downloads

import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.download.DownloadRun
import com.trangnx.ttsbrowser.download.DownloadVoice
import com.trangnx.ttsbrowser.tts.vieneu.VieneuVoice
import com.trangnx.ttsbrowser.ui.common.LoadingState

private const val TAB_DOWNLOADING = 0
private const val TAB_DOWNLOADED = 1

/** Downloads in detail: "Đang tải" follows the latest download chapter by chapter
 * ([onOpenPage] shows a page that asks for a human check) and lists the stories waiting, "Đã tải" lists what is stored. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(onBack: () -> Unit, onOpenPage: (String) -> Unit, viewModel: DownloadsViewModel = viewModel(factory = DownloadsViewModel.Factory)) {
    val run by viewModel.run.collectAsStateWithLifecycle()
    val downloaded by viewModel.downloaded.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()
    val failed by viewModel.failed.collectAsStateWithLifecycle()
    val speechSettings by viewModel.speechSettings.collectAsStateWithLifecycle()
    var changeVoiceOf by remember { mutableStateOf<DownloadRun?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(if (run?.running == true || run?.failed == true || failed.isNotEmpty()) TAB_DOWNLOADING else TAB_DOWNLOADED) }
    Scaffold(
        // The parent tab's padding already covers the system bars.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.downloads_title)) },
                windowInsets = WindowInsets(0, 0, 0, 0),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.settings_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(tab == TAB_DOWNLOADING, { tab = TAB_DOWNLOADING }, text = { Text(stringResource(R.string.downloads_tab_running)) })
                Tab(tab == TAB_DOWNLOADED, { tab = TAB_DOWNLOADED }, text = { Text(stringResource(R.string.downloads_tab_done)) })
            }
            when (tab) {
                TAB_DOWNLOADING -> DownloadingTab(
                    run, queue, failed,
                    onCancel = viewModel::cancel,
                    onRetry = viewModel::retry,
                    onChangeVoice = { changeVoiceOf = it },
                    onOpenPage = onOpenPage,
                    onRemove = viewModel::removeFromQueue,
                    onClearQueue = viewModel::clearQueue,
                )
                else -> downloaded?.let { DownloadedTab(it, viewModel::deleteBook) } ?: LoadingState()
            }
        }
    }
    val stopped = changeVoiceOf
    val settings = speechSettings
    if (stopped != null && settings != null) {
        val vieneuVoices by produceState(emptyList<VieneuVoice>()) { value = viewModel.vieneuVoices() }
        ChangeVoiceSheet(stopped, settings, vieneuVoices, onDismiss = { changeVoiceOf = null }) { voice ->
            changeVoiceOf = null
            viewModel.retryWithVoice(stopped, voice)
        }
    }
}

/** "Hoài My · 1.2x · cao độ 1.0x", "VieNeu: an", or "Chỉ tải chữ". */
@Composable
internal fun voiceLabel(voice: DownloadVoice?): String = when {
    voice == null -> stringResource(R.string.download_voice_none)
    voice.engine == SpeechEngine.Edge -> {
        val name = stringResource(
            if (voice.voice == SpeechSettings.EDGE_VOICES[1]) R.string.settings_voice_namminh else R.string.settings_voice_hoaimy,
        )
        stringResource(R.string.downloads_voice_edge, name, voice.rate, voice.pitch)
    }
    voice.voice.isBlank() -> stringResource(R.string.download_voice_vieneu_default)
    else -> stringResource(R.string.downloads_voice_vieneu, voice.voice)
}

internal fun sizeLabel(context: Context, bytes: Long): String = Formatter.formatShortFileSize(context, bytes)
