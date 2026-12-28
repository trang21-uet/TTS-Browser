@file:OptIn(UnstableApi::class)

package com.trangnx.ttsbrowser.di

import android.content.Context
import android.database.SQLException
import android.os.SystemClock
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.cover.CoverStore
import com.trangnx.ttsbrowser.data.db.AppDatabase
import com.trangnx.ttsbrowser.data.repo.BrowsingRepository
import com.trangnx.ttsbrowser.data.repo.LibraryRepository
import com.trangnx.ttsbrowser.data.repo.OfflineChapterRepository
import com.trangnx.ttsbrowser.data.repo.StoryEditionRepository
import com.trangnx.ttsbrowser.download.ChapterAudioMaker
import com.trangnx.ttsbrowser.download.OpusAudioCompressor
import com.trangnx.ttsbrowser.download.ChapterDownloader
import com.trangnx.ttsbrowser.download.NewChapterScanner
import com.trangnx.ttsbrowser.download.DownloadVoice
import com.trangnx.ttsbrowser.extraction.ChapterFilter
import com.trangnx.ttsbrowser.extraction.ChapterLoader
import com.trangnx.ttsbrowser.extraction.FilteringChapterLoader
import com.trangnx.ttsbrowser.extraction.OfflineFirstChapterLoader
import com.trangnx.ttsbrowser.data.repo.ContentRuleRepository
import com.trangnx.ttsbrowser.data.settings.SettingsRepository
import com.trangnx.ttsbrowser.extraction.AdBlocker
import com.trangnx.ttsbrowser.extraction.EditionLoader
import com.trangnx.ttsbrowser.extraction.ElementPicker
import com.trangnx.ttsbrowser.extraction.ExtractionScripts
import com.trangnx.ttsbrowser.extraction.ExtractionResult
import com.trangnx.ttsbrowser.extraction.HeadlessPageLoader
import com.trangnx.ttsbrowser.extraction.ReadabilityExtractor
import com.trangnx.ttsbrowser.playback.AdjacentChapterLoader
import com.trangnx.ttsbrowser.playback.PlaybackConnection
import com.trangnx.ttsbrowser.playback.ProgressTracker
import com.trangnx.ttsbrowser.playback.SleepTimer
import com.trangnx.ttsbrowser.playback.TtsPlayer
import com.trangnx.ttsbrowser.tts.system.SystemTtsEngine
import com.trangnx.ttsbrowser.tts.FallbackTtsEngine
import com.trangnx.ttsbrowser.tts.edge.EdgeTtsClient
import com.trangnx.ttsbrowser.tts.edge.EdgeTtsEngine
import com.trangnx.ttsbrowser.tts.TtsEngine
import com.trangnx.ttsbrowser.tts.stream.AudioDiskStore
import com.trangnx.ttsbrowser.tts.vieneu.VieneuPairingClient
import com.trangnx.ttsbrowser.tts.vieneu.VieneuTtsClient
import com.trangnx.ttsbrowser.tts.vieneu.VieneuVoice
import com.trangnx.ttsbrowser.tts.vieneu.VieneuTtsEngine
import com.trangnx.ttsbrowser.data.settings.VieneuServer
import com.trangnx.ttsbrowser.ui.browser.message
import com.trangnx.ttsbrowser.BuildConfig
import com.trangnx.ttsbrowser.update.ApkInstaller
import com.trangnx.ttsbrowser.update.AppVersion
import com.trangnx.ttsbrowser.update.UpdateController
import com.trangnx.ttsbrowser.update.UpdateRepository
import java.io.File
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Manual dependency container. Repositories, TTS engines and other singletons
 * are added here as lazy properties.
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    private val database: AppDatabase by lazy { AppDatabase.create(appContext) }
    private val extractionScripts: ExtractionScripts by lazy { ExtractionScripts(appContext.assets) }

    val browsingRepository: BrowsingRepository by lazy {
        BrowsingRepository(database.historyDao(), database.bookmarkDao())
    }

    val contentRuleRepository: ContentRuleRepository by lazy { ContentRuleRepository(database.contentRuleDao()) }

    /** Hides what the user's rules say in chapters to read; downloads store the whole text. */
    val chapterFilter: ChapterFilter by lazy { ChapterFilter(contentRuleRepository) }

    val readabilityExtractor: ReadabilityExtractor by lazy {
        ReadabilityExtractor(extractionScripts, contentRuleRepository)
    }

    val libraryRepository: LibraryRepository by lazy { LibraryRepository(database.libraryDao(), CoverStore(appContext)) }

    val settingsRepository: SettingsRepository by lazy { SettingsRepository(appContext) }

    val elementPicker: ElementPicker by lazy { ElementPicker(extractionScripts) }

    /** Process-wide main-thread scope for app singletons. */
    private val appScope = MainScope()
    private var speechSettings = SpeechSettings()
    private val edgeClient by lazy { EdgeTtsClient() }
    private val vieneuHttp by lazy { VieneuTtsClient.defaultHttp() }
    private val fallbackNotices = MutableSharedFlow<Int>(extraBufferCapacity = 1)

    /** Audio made ahead with downloaded chapters; not backed up (see the backup rules). */
    private val audioDiskStore by lazy { AudioDiskStore(File(appContext.filesDir, "chapter-audio")) }

    /** String resource ids of messages about playback standing in for what was chosen (system voice, other edition). */
    val speechFallbackNotices = fallbackNotices.asSharedFlow()

    private fun notifyFallback(message: Int) {
        if (fallbackNotices.subscriptionCount.value > 0) fallbackNotices.tryEmit(message)
        else Toast.makeText(appContext, message, Toast.LENGTH_LONG).show()
    }

    /** A client for [server], or null when its URL is not a usable http(s) address. */
    fun vieneuClient(server: VieneuServer): VieneuTtsClient? =
        VieneuTtsClient.parseBaseUrl(server.baseUrl)?.let { VieneuTtsClient(it, server.token, vieneuHttp) }

    /** Pairing with the gateway at the build's fixed address; null when that address is unusable. */
    fun vieneuPairingClient(): VieneuPairingClient? =
        VieneuTtsClient.parseBaseUrl(VieneuServer.GATEWAY_URL)?.let { VieneuPairingClient(it, vieneuHttp) }

    /** Text goes only to the user's own server; when it fails, system speech takes over (never Edge). */
    private fun vieneuEngine(settings: SpeechSettings): TtsEngine {
        val client = vieneuClient(settings.vieneuServer) ?: return SystemTtsEngine(appContext).also {
            notifyFallback(R.string.playback_vieneu_fallback)
        }
        return FallbackTtsEngine(
            VieneuTtsEngine(appContext, client, settings.vieneuVoice, audioDiskStore),
            { SystemTtsEngine(appContext) },
            { notifyFallback(R.string.playback_vieneu_fallback) },
        )
    }

    /**
     * App-wide player; [com.trangnx.ttsbrowser.playback.PlaybackService] puts it in a MediaSession.
     * Follows the saved speech rate from creation, also when the service starts without the UI.
     */
    val ttsPlayer: TtsPlayer by lazy {
        TtsPlayer(appContext) {
            when (speechSettings.engine) {
                SpeechEngine.System -> SystemTtsEngine(appContext)
                SpeechEngine.Edge -> FallbackTtsEngine(
                    EdgeTtsEngine(appContext, edgeClient, speechSettings.edgeVoice, audioDiskStore),
                    { SystemTtsEngine(appContext) },
                    { notifyFallback(R.string.playback_edge_fallback) },
                )
                SpeechEngine.VieNeu -> vieneuEngine(speechSettings)
            }
        }.also { player ->
            appScope.launch {
                settingsRepository.speechSettings.collect { settings ->
                    val replace = settings.engineIdentity() != speechSettings.engineIdentity()
                    speechSettings = settings
                    player.configureSpeech(settings.rate, settings.pitch, replaceEngine = replace)
                }
            }
        }
    }

    val updateController: UpdateController by lazy {
        UpdateController(
            appScope,
            UpdateRepository(File(appContext.cacheDir, "updates")),
            ApkInstaller(appContext),
            settingsRepository,
            requireNotNull(AppVersion.parse(BuildConfig.VERSION_NAME)) { "Invalid versionName" },
        )
    }

    val playbackConnection: PlaybackConnection by lazy { PlaybackConnection(appContext, ttsPlayer) }

    val adBlocker: AdBlocker by lazy {
        AdBlocker(appContext.assets).also { blocker ->
            appScope.launch { settingsRepository.adBlockEnabled.collect { blocker.enabled = it } }
        }
    }

    val headlessPageLoader: HeadlessPageLoader by lazy { HeadlessPageLoader(appContext, readabilityExtractor, adBlocker) }

    /** Loads pages without the browser tab, remembering the editions each page offers. */
    private val pageLoader: ChapterLoader by lazy {
        ChapterLoader { url -> headlessPageLoader.load(url).also { noteEditions(it) } }
    }

    /** Reads a chapter's page again, also when it is downloaded. */
    val freshChapterLoader: ChapterLoader by lazy { FilteringChapterLoader(pageLoader, chapterFilter) }

    private suspend fun noteEditions(result: ExtractionResult) {
        try {
            if (result is ExtractionResult.Success) storyEditionRepository.note(result.chapter)
        } catch (_: SQLException) {
            // Storage failure: the page is still readable, its editions are noted next time.
        }
    }

    val offlineChapterRepository: OfflineChapterRepository by lazy {
        OfflineChapterRepository(database.offlineChapterDao(), audioDiskStore)
    }

    /** Opens chapters without the browser tab: a downloaded copy if there is one, otherwise the page. */
    val chapterLoader: ChapterLoader by lazy {
        FilteringChapterLoader(OfflineFirstChapterLoader(offlineChapterRepository, pageLoader, appScope), chapterFilter)
    }

    val storyEditionRepository: StoryEditionRepository by lazy { StoryEditionRepository(database.storyPreferenceDao()) }

    /** Previous/next chapters, in the edition of the story being read. */
    val editionLoader: EditionLoader by lazy {
        EditionLoader(chapterLoader, storyEditionRepository, hasCopy = { offlineChapterRepository.find(it) != null }) {
            notifyFallback(R.string.playback_edition_fallback)
        }
    }

    val chapterDownloader: ChapterDownloader by lazy {
        ChapterDownloader(appScope, pageLoader, offlineChapterRepository, audioMakerFor = ::chapterAudioMaker)
    }
    val newChapterScanner: NewChapterScanner by lazy {
        NewChapterScanner(
            appScope, pageLoader, offlineChapterRepository,
            editionOf = storyEditionRepository::currentFor,
            isCompleted = libraryRepository::isCompleted,
            onTotalFound = libraryRepository::raiseTotalChapters,
        )
    }

    /** Makes downloaded chapters' audio with [choice]; null when the VieNeu server has no usable address. */
    suspend fun chapterAudioMaker(choice: DownloadVoice): ChapterAudioMaker? {
        val voice = when (choice.engine) {
            SpeechEngine.System -> return null
            SpeechEngine.Edge -> EdgeTtsEngine.voice(edgeClient, choice.voice)
            SpeechEngine.VieNeu -> VieneuTtsEngine.voice(savedVieneuClient() ?: return null, choice.voice)
        }
        // Edge already sends compact MP3; VieNeu's WAV is stored as Opus, about a tenth of the size.
        return ChapterAudioMaker(choice, voice, audioDiskStore, filter = chapterFilter::apply, compress = OpusAudioCompressor::compress)
    }

    /** Names of the voices on the user's VieNeu server; throws when it cannot be reached. */
    suspend fun vieneuVoices(): List<VieneuVoice> = savedVieneuClient()?.voices().orEmpty()

    private suspend fun savedVieneuClient() = vieneuClient(settingsRepository.speechSettings.first().vieneuServer)

    val adjacentChapterLoader: AdjacentChapterLoader by lazy {
        AdjacentChapterLoader(appScope, editionLoader, offlineChapterRepository, playbackConnection)
    }

    val progressTracker: ProgressTracker by lazy { ProgressTracker(appScope, libraryRepository, playbackConnection) }

    val sleepTimer: SleepTimer by lazy {
        SleepTimer(appScope, SystemClock::elapsedRealtime, onVolume = { ttsPlayer.setSpeechVolume(it) }) { ttsPlayer.pause() }
    }

    init {
        // Running whenever the process is, with or without UI (the service can start alone).
        progressTracker.start()
        appScope.launch {
            playbackConnection.state.map { it.isEnded }.distinctUntilChanged().filter { it }.collect {
                // Read on to the next chapter, unless an end-of-chapter sleep timer says stop.
                if (!sleepTimer.onChapterEnded()) adjacentChapterLoader.openNext(::reportAutoAdvanceFailure)
            }
        }
    }

    /** What a new engine must be built for; rate and pitch alone only reconfigure the current one. */
    private fun SpeechSettings.engineIdentity(): Any = when (engine) {
        SpeechEngine.System -> engine
        SpeechEngine.Edge -> engine to edgeVoice
        SpeechEngine.VieNeu -> Triple(engine, vieneuServer, vieneuVoice)
    }

    /** [reason] null: the chapter was the last one, nothing to report. */
    private fun reportAutoAdvanceFailure(reason: ExtractionResult.Reason?) {
        reason?.let { Toast.makeText(appContext, it.message, Toast.LENGTH_LONG).show() }
    }
}
