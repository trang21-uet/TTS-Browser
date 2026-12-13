package com.trangnx.ttsbrowser.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SettingsRepository
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.AppCard
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.common.CloseIcon
import com.trangnx.ttsbrowser.ui.common.FullScreenDialog
import com.trangnx.ttsbrowser.ui.theme.Spacing
import com.trangnx.ttsbrowser.ui.theme.StepNumberSize
import java.io.IOException
import kotlinx.coroutines.launch

/**
 * Full-screen guide, shown once after preferences load and again from Settings or the reader's menu:
 * step 1 Android's battery optimization (current state and the button to allow), step 2 the
 * Xiaomi/HyperOS steps. No setting changes on open.
 */
@Composable
fun BackgroundPlaybackGuide(
    repository: SettingsRepository,
    requested: Boolean,
    onSaveError: () -> Unit,
    onClose: () -> Unit,
) {
    val seen by repository.backgroundGuideSeen.collectAsStateWithLifecycle(initialValue = null)
    var dismissed by rememberSaveable { mutableStateOf(false) }
    // Keep the save job alive after the guide leaves composition.
    val scope = rememberCoroutineScope()
    if ((seen != false || dismissed) && !requested) return
    val context = LocalContext.current
    var exempt by remember { mutableStateOf(isBatteryExempt(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { exempt = isBatteryExempt(context) }
    val close: () -> Unit = {
        dismissed = true
        onClose()
        scope.launch {
            try {
                repository.markBackgroundGuideSeen()
            } catch (_: IOException) {
                onSaveError()
            }
        }
    }
    FullScreenDialog(
        title = stringResource(R.string.background_guide_title),
        closeLabel = stringResource(R.string.settings_back),
        onClose = close,
        closeIcon = CloseIcon.Back,
        actions = {
            AppButton(stringResource(R.string.background_guide_close), close, Modifier.fillMaxWidth(), ButtonVariant.Tonal)
        },
    ) {
        GuideText(stringResource(R.string.background_guide_intro))
        StepCard(stringResource(R.string.background_step_android)) {
            BatteryStatus(exempt)
            // The one primary action; once allowed there is nothing left to press here.
            if (!exempt) {
                AppButton(
                    stringResource(R.string.background_battery_action),
                    { openBatteryOptimizationSettings(context) },
                    Modifier.fillMaxWidth(),
                )
            }
        }
        StepCard(stringResource(R.string.background_step_hyperos)) {
            SubStep("a", R.string.background_hyperos_step_a)
            SubStep("b", R.string.background_hyperos_step_b)
            SubStep("c", R.string.background_hyperos_step_c)
            AppButton(
                stringResource(R.string.background_app_settings),
                { openAppDetailsSettings(context) },
                Modifier.fillMaxWidth(),
                ButtonVariant.Secondary,
            )
        }
        GuideText(stringResource(R.string.background_guide_hint))
    }
}

@Composable
private fun StepCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            SectionTitle(title)
            content()
        }
    }
}

@Composable
private fun BatteryStatus(exempt: Boolean) {
    val color = if (exempt) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Icon(if (exempt) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline, contentDescription = null, tint = color)
        Text(
            stringResource(if (exempt) R.string.background_battery_exempt else R.string.background_battery_restricted),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

/** "a", "b", "c" in a small primaryContainer circle, then the step with its key words in bold. */
@Composable
private fun SubStep(mark: String, text: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Box(
            Modifier.size(StepNumberSize).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(mark, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Text(AnnotatedString.fromHtml(stringResource(text)), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun GuideText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
