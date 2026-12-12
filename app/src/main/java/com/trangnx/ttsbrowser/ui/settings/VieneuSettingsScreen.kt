package com.trangnx.ttsbrowser.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.ui.common.LoadingState
import com.trangnx.ttsbrowser.ui.common.SubScreenTopBar
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** Sub-screen of Settings for the VieNeu voice source: server token, voices and their demos, cloning. */
@Composable
fun VieneuSettingsScreen(
    onBack: () -> Unit,
    viewModel: VieneuSettingsViewModel = viewModel(factory = VieneuSettingsViewModel.Factory),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    Scaffold(
        // The parent tab's padding already covers the system bars.
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            SubScreenTopBar(stringResource(R.string.settings_vieneu_title), onBack)
        },
    ) { padding ->
        val current = settings
        if (current == null) {
            LoadingState(Modifier.padding(padding))
        } else {
            Column(
                Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(Spacing.lg),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                VieneuSettingsSection(current, enabled = true, viewModel = viewModel)
            }
        }
    }
}
