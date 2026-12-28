package com.trangnx.ttsbrowser.ui.reader

import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.ui.library.DownloadStart

/** What the reader asks of the host: the browser page, the downloads sheet and other screens. */
class ReaderActions(
    val onBack: () -> Unit,
    /** Show the chapter's page in the browser. */
    val onOpenPage: (String) -> Unit,
    /** Choose on the page, in the browser, what of it is the chapter. */
    val onPickOnPage: (String) -> Unit,
    /** Open the "Tải chương đọc offline" sheet. */
    val onDownload: (DownloadStart) -> Unit,
    /** The voice screen of an Edge or VieNeu source; the system source opens Android's TTS settings here. */
    val onOpenVoice: (SpeechEngine) -> Unit,
    val onSystemVoiceSettingsClosed: () -> Unit,
)
