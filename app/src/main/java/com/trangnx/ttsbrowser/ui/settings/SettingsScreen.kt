package com.trangnx.ttsbrowser.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.tts.TtsEngine
import com.trangnx.ttsbrowser.ui.common.LoadingState
import com.trangnx.ttsbrowser.ui.theme.Spacing
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onBackgroundGuide: () -> Unit,
    onOpenVieneu: () -> Unit,
    onSystemVoiceSettingsClosed: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val saving by viewModel.saving.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val autoUpdateCheck by viewModel.autoUpdateCheck.collectAsStateWithLifecycle()
    val autoHideBars by viewModel.autoHideBars.collectAsStateWithLifecycle()
    val adBlockEnabled by viewModel.adBlockEnabled.collectAsStateWithLifecycle()
    val appTheme by viewModel.appTheme.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val saveError = stringResource(R.string.settings_save_error)
    LaunchedEffect(viewModel, saveError) {
        viewModel.saveFailures.collect { snackbar.showSnackbar(saveError) }
    }
    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        val current = settings
        if (current == null) {
            LoadingState(Modifier.padding(padding))
        } else {
            SpeechSettingsContent(
                current, enabled = !saving, onEngine = viewModel::setEngine, onVoice = viewModel::setVoice,
                onRate = viewModel::setRate, onPitch = viewModel::setPitch,
                onBackgroundGuide = onBackgroundGuide,
                onOpenVieneu = onOpenVieneu,
                onSystemVoiceSettingsClosed = onSystemVoiceSettingsClosed,
                others = {
                    AppearanceSettingsSection(appTheme, !saving, viewModel::setAppTheme)
                    ReadingSettingsSection(autoHideBars, !saving, viewModel::setAutoHideBars)
                    BrowserSettingsSection(adBlockEnabled, !saving, viewModel::setAdBlockEnabled)
                    UpdateSettingsSection(
                        viewModel.installedVersion, updateState, autoUpdateCheck, !saving,
                        viewModel::setAutoUpdateCheck, viewModel::onUpdateAction,
                    )
                },
                modifier = Modifier.padding(padding),
            )
        }
    }
}

/** Voice groups first (source, its voice or sub-screen, speed/pitch), then [others], one card each. */
@Composable
private fun SpeechSettingsContent(
    settings: SpeechSettings,
    enabled: Boolean,
    onEngine: (SpeechEngine) -> Unit,
    onVoice: (String) -> Unit,
    onRate: (Float) -> Unit,
    onPitch: (Float) -> Unit,
    onBackgroundGuide: () -> Unit,
    onOpenVieneu: () -> Unit,
    onSystemVoiceSettingsClosed: () -> Unit,
    others: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        Text(
            stringResource(R.string.nav_settings),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = Spacing.xs).semantics { heading() },
        )
        SettingsGroup(stringResource(R.string.settings_speech_engine)) {
            Column(Modifier.selectableGroup()) {
                EngineRow(R.string.settings_engine_system, R.string.settings_system_hint, SpeechEngine.System, settings, enabled, onEngine)
                EngineRow(R.string.settings_engine_edge, R.string.settings_edge_hint, SpeechEngine.Edge, settings, enabled, onEngine)
                EngineRow(R.string.settings_engine_vieneu, R.string.settings_vieneu_hint, SpeechEngine.VieNeu, settings, enabled, onEngine)
            }
        }
        when (settings.engine) {
            SpeechEngine.System -> SettingsGroup(null) { SystemVoiceSettingsButton(onSystemVoiceSettingsClosed) }
            SpeechEngine.Edge -> EdgeVoiceGroup(settings, enabled, onVoice)
            SpeechEngine.VieNeu -> SettingsGroup(null) {
                SubScreenRow(
                    stringResource(R.string.settings_vieneu_open),
                    if (settings.vieneuVoice.isBlank()) stringResource(R.string.settings_vieneu_open_hint)
                    else stringResource(R.string.settings_vieneu_open_voice, settings.vieneuVoice),
                    icon = Icons.Outlined.Tune,
                    onClick = onOpenVieneu,
                )
            }
        }
        SettingsGroup(stringResource(R.string.settings_speech_adjustments), stringResource(R.string.settings_per_engine_hint)) {
            Column(Modifier.padding(horizontal = Spacing.sm)) {
                SpeechSlider(settings.rate, settings.engine, enabled, TtsEngine.MIN_RATE..TtsEngine.MAX_RATE, R.string.reader_rate, onRate)
                SpeechSlider(settings.pitch, settings.engine, enabled, TtsEngine.MIN_PITCH..TtsEngine.MAX_PITCH, R.string.settings_pitch, onPitch)
            }
            SubScreenRow(
                stringResource(R.string.background_guide_title),
                stringResource(R.string.background_guide_row_hint),
                icon = Icons.Outlined.Bedtime,
                onClick = onBackgroundGuide,
            )
        }
        others()
    }
}

@Composable
private fun EngineRow(
    label: Int,
    hint: Int,
    engine: SpeechEngine,
    settings: SpeechSettings,
    enabled: Boolean,
    onEngine: (SpeechEngine) -> Unit,
) {
    ChoiceRow(stringResource(label), stringResource(hint), settings.engine == engine, enabled) { onEngine(engine) }
}

/** Edge only: where the text goes (the group's hint), then the two Vietnamese voices. */
@Composable
private fun EdgeVoiceGroup(settings: SpeechSettings, enabled: Boolean, onVoice: (String) -> Unit) {
    SettingsGroup(stringResource(R.string.settings_edge_voice), stringResource(R.string.settings_edge_privacy)) {
        Column(Modifier.selectableGroup()) {
            ChoiceRow(
                stringResource(R.string.settings_voice_hoaimy), stringResource(R.string.settings_voice_female),
                settings.edgeVoice == SpeechSettings.EDGE_VOICES[0], enabled,
            ) { onVoice(SpeechSettings.EDGE_VOICES[0]) }
            ChoiceRow(
                stringResource(R.string.settings_voice_namminh), stringResource(R.string.settings_voice_male),
                settings.edgeVoice == SpeechSettings.EDGE_VOICES[1], enabled,
            ) { onVoice(SpeechSettings.EDGE_VOICES[1]) }
        }
    }
}

@Composable
internal fun SpeechSlider(
    value: Float,
    engine: SpeechEngine,
    enabled: Boolean,
    range: ClosedFloatingPointRange<Float>,
    labelRes: Int,
    onSave: (Float) -> Unit,
) {
    var sliderValue by remember(value, engine, enabled) { mutableFloatStateOf(value) }
    val label = stringResource(labelRes, sliderValue)
    Column {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Slider(
            value = sliderValue,
            onValueChange = { sliderValue = (it * 10).roundToInt() / 10f },
            onValueChangeFinished = { onSave(sliderValue) },
            valueRange = range,
            steps = ((range.endInclusive - range.start) * 10).roundToInt() - 1,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
    }
}
