package com.trangnx.ttsbrowser.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechEngine
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.tts.TtsEngine
import com.trangnx.ttsbrowser.ui.common.LoadingState
import com.trangnx.ttsbrowser.ui.common.SliderField
import com.trangnx.ttsbrowser.ui.theme.Spacing
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    onBackgroundGuide: () -> Unit,
    onOpenEdge: () -> Unit,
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
                current, enabled = !saving, onEngine = viewModel::setEngine,
                onRate = viewModel::setRate, onPitch = viewModel::setPitch,
                onBackgroundGuide = onBackgroundGuide,
                onOpenEdge = onOpenEdge,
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

/** Voice groups first (source and its voice row, speed/pitch), then [others], one card each. */
@Composable
private fun SpeechSettingsContent(
    settings: SpeechSettings,
    enabled: Boolean,
    onEngine: (SpeechEngine) -> Unit,
    onRate: (Float) -> Unit,
    onPitch: (Float) -> Unit,
    onBackgroundGuide: () -> Unit,
    onOpenEdge: () -> Unit,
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
        VoiceSourceGroup(settings, enabled, onEngine, onOpenEdge, onOpenVieneu, onSystemVoiceSettingsClosed)
        SettingsGroup(stringResource(R.string.settings_speech_adjustments, stringResource(settings.engine.shortLabel()))) {
            Column(Modifier.padding(horizontal = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SpeechSlider(settings.rate, settings.engine, enabled, TtsEngine.MIN_RATE..TtsEngine.MAX_RATE, R.string.reader_rate, onRate)
                SpeechSlider(settings.pitch, settings.engine, enabled, TtsEngine.MIN_PITCH..TtsEngine.MAX_PITCH, R.string.settings_pitch, onPitch)
            }
            SettingsDivider()
            SubScreenRow(
                stringResource(R.string.background_guide_title),
                stringResource(R.string.background_guide_row_hint),
                icon = Icons.Outlined.ScreenLockPortrait,
                onClick = onBackgroundGuide,
            )
        }
        others()
    }
}

/** Speed or pitch (0.1 steps, "×"): saved on release or a typed number; [enabled] false while saving. */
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
    SliderField(
        label = stringResource(labelRes),
        value = sliderValue,
        range = range,
        steps = ((range.endInclusive - range.start) * 10).roundToInt() - 1,
        decimals = 1,
        suffix = stringResource(R.string.slider_multiplier_suffix),
        enabled = enabled,
        onValueChange = { sliderValue = it },
        onValueChangeFinished = onSave,
    )
}
