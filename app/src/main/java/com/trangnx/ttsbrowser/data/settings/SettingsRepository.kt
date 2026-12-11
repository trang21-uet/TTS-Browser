package com.trangnx.ttsbrowser.data.settings

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import java.io.IOException

/** Reader background; [System] follows the app's light/dark theme. */
enum class ReaderTheme { System, Light, Dark, Sepia, Mint, Black }

/** Reader text color; [Auto] is the contrast color of the chosen background. */
enum class ReaderTextColor { Auto, Black, Charcoal, Brown, Gray, Cream, White }

/** Reader typeface: [Default] is the system font, [Serif]/[Mono] the system families, the rest are bundled. */
enum class ReaderFont { Default, BeVietnamPro, Lora, Serif, Mono }

/** How the library shows its stories: two cover cards per row, or one row each. */
enum class LibraryLayout { Grid, List }

/** Light or dark app chrome; [System] follows the device setting. */
enum class AppTheme { System, Light, Dark }

data class ReaderSettings(
    val fontSizeSp: Int = DEFAULT_FONT_SIZE_SP,
    val theme: ReaderTheme = ReaderTheme.System,
    val textColor: ReaderTextColor = ReaderTextColor.Auto,
    val font: ReaderFont = ReaderFont.Default,
    /** Speech rate, 1.0 = normal. */
    val rate: Float = 1f,
) {
    companion object {
        const val MIN_FONT_SIZE_SP = 14
        const val MAX_FONT_SIZE_SP = 30
        const val DEFAULT_FONT_SIZE_SP = 19
    }
}

private val Context.settingsDataStore by preferencesDataStore(
    name = "settings",
    // A corrupt file only holds preferences: start over rather than fail.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Secrets only (the VieNeu token). res/xml backup rules keep this file out of cloud and device backups. */
private val Context.credentialsDataStore by preferencesDataStore(
    name = "vieneu_credentials",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** User preferences in DataStore. Values are clamped on read and write. */
class SettingsRepository(context: Context) {
    private val store = context.applicationContext.settingsDataStore
    private val credentialStore = context.applicationContext.credentialsDataStore
    private val preferences: Flow<Preferences> = resilient(store.data)

    val speechSettings: Flow<SpeechSettings> = combine(preferences, resilient(credentialStore.data), SpeechPreferences::read)
        .distinctUntilChanged()
    val backgroundGuideSeen: Flow<Boolean> = preferences.map { it[BACKGROUND_GUIDE_SEEN] ?: false }.distinctUntilChanged()

    suspend fun markBackgroundGuideSeen() = edit { it[BACKGROUND_GUIDE_SEEN] = true }

    /** Whether the app looks for a new version when it starts. On by default. */
    val autoUpdateCheck: Flow<Boolean> = preferences.map { it[AUTO_UPDATE_CHECK] ?: true }.distinctUntilChanged()

    suspend fun setAutoUpdateCheck(enabled: Boolean) = edit { it[AUTO_UPDATE_CHECK] = enabled }

    val readerSettings: Flow<ReaderSettings> = preferences
        .map { prefs ->
            ReaderSettings(
                fontSizeSp = clampFontSize(prefs[FONT_SIZE] ?: ReaderSettings.DEFAULT_FONT_SIZE_SP),
                theme = ReaderTheme.entries.firstOrNull { it.name == prefs[READER_THEME] } ?: ReaderTheme.System,
                textColor = ReaderTextColor.entries.firstOrNull { it.name == prefs[READER_TEXT_COLOR] } ?: ReaderTextColor.Auto,
                font = ReaderFont.entries.firstOrNull { it.name == prefs[READER_FONT] } ?: ReaderFont.Default,
                rate = SpeechPreferences.read(prefs).rate,
            )
        }
        .distinctUntilChanged()

    val libraryLayout: Flow<LibraryLayout> = preferences
        .map { prefs -> LibraryLayout.entries.firstOrNull { it.name == prefs[LIBRARY_LAYOUT] } ?: LibraryLayout.Grid }
        .distinctUntilChanged()

    suspend fun setLibraryLayout(layout: LibraryLayout) = edit { it[LIBRARY_LAYOUT] = layout.name }

    val appTheme: Flow<AppTheme> = preferences
        .map { prefs -> AppTheme.entries.firstOrNull { it.name == prefs[APP_THEME] } ?: AppTheme.System }
        .distinctUntilChanged()

    suspend fun setAppTheme(theme: AppTheme) = edit { it[APP_THEME] = theme.name }

    suspend fun setFontSize(sp: Int) = edit { it[FONT_SIZE] = clampFontSize(sp) }

    suspend fun setReaderTheme(theme: ReaderTheme) = edit { it[READER_THEME] = theme.name }

    suspend fun setReaderTextColor(color: ReaderTextColor) = edit { it[READER_TEXT_COLOR] = color.name }

    suspend fun setReaderFont(font: ReaderFont) = edit { it[READER_FONT] = font.name }

    /** Whether the top/bottom bars slide away while scrolling down (browser page and reader). On by default. */
    val autoHideBars: Flow<Boolean> = preferences.map { it[AUTO_HIDE_BARS] ?: true }.distinctUntilChanged()

    suspend fun setAutoHideBars(enabled: Boolean) = edit { it[AUTO_HIDE_BARS] = enabled }

    /** Whether requests to ad and tracker hosts are blocked in the browser. On by default. */
    val adBlockEnabled: Flow<Boolean> = preferences.map { it[AD_BLOCK_ENABLED] ?: true }.distinctUntilChanged()

    suspend fun setAdBlockEnabled(enabled: Boolean) = edit { it[AD_BLOCK_ENABLED] = enabled }

    suspend fun setEngine(engine: SpeechEngine) = edit { it[SpeechPreferences.ENGINE] = engine.name }

    suspend fun setEdgeVoice(voice: String) = edit { it[SpeechPreferences.EDGE_VOICE] = SpeechPreferences.voice(voice) }

    /** Stored in the app's private DataStore; the token is only ever sent to [VieneuServer.GATEWAY_URL]. */
    suspend fun setVieneuToken(token: String) {
        credentialStore.edit { it[SpeechPreferences.VIENEU_TOKEN] = token.trim() }
    }

    suspend fun setVieneuVoice(voice: String) = edit { it[SpeechPreferences.VIENEU_VOICE] = SpeechPreferences.vieneuVoice(voice) }

    suspend fun setRate(rate: Float) = edit {
        it[SpeechPreferences.rateKey(SpeechPreferences.engine(it))] = SpeechPreferences.clampRate(rate)
    }

    suspend fun setPitch(pitch: Float) = edit {
        it[SpeechPreferences.pitchKey(SpeechPreferences.engine(it))] = SpeechPreferences.clampPitch(pitch)
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        store.edit(block)
    }

    /** Never fails: read errors show defaults and reading is retried, so later writes still arrive. */
    private fun resilient(data: Flow<Preferences>): Flow<Preferences> = data
        .retryWhen { cause, attempt ->
            if (cause !is IOException) return@retryWhen false
            emit(emptyPreferences())
            delay(RETRY_DELAY_MS * (attempt + 1).coerceAtMost(MAX_RETRY_STEPS))
            true
        }
        .catch { emit(emptyPreferences()) }

    private fun clampFontSize(sp: Int) = sp.coerceIn(ReaderSettings.MIN_FONT_SIZE_SP, ReaderSettings.MAX_FONT_SIZE_SP)

    private companion object {
        const val RETRY_DELAY_MS = 1_000L
        const val MAX_RETRY_STEPS = 30L

        val FONT_SIZE = intPreferencesKey("fontSize")
        val BACKGROUND_GUIDE_SEEN = booleanPreferencesKey("backgroundGuideSeen")
        val AUTO_UPDATE_CHECK = booleanPreferencesKey("autoUpdateCheck")
        val READER_THEME = stringPreferencesKey("readerTheme")
        val READER_TEXT_COLOR = stringPreferencesKey("readerTextColor")
        val READER_FONT = stringPreferencesKey("readerFont")
        val AUTO_HIDE_BARS = booleanPreferencesKey("autoHideBars")
        val AD_BLOCK_ENABLED = booleanPreferencesKey("adBlockEnabled")
        val APP_THEME = stringPreferencesKey("appTheme")
        val LIBRARY_LAYOUT = stringPreferencesKey("libraryLayout")
    }
}
