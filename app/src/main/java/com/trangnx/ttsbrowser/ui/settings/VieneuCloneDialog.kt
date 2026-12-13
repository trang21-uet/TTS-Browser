package com.trangnx.ttsbrowser.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.AppCard
import com.trangnx.ttsbrowser.ui.common.AppTextField
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.common.FullScreenDialog
import com.trangnx.ttsbrowser.ui.theme.EmptyStateBadgeSize
import com.trangnx.ttsbrowser.ui.theme.EmptyStateIconSize
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerSize
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerStroke
import com.trangnx.ttsbrowser.ui.theme.MinTouchTarget
import com.trangnx.ttsbrowser.ui.theme.Spacing

/**
 * Full-screen "Thêm giọng từ YouTube": YouTube link → cloned voice, then a result page to listen,
 * use the voice or try another start. Nothing is sent until the user confirms they may use the voice.
 */
@Composable
internal fun VieneuCloneDialog(viewModel: VieneuSettingsViewModel, onClose: () -> Unit) {
    val state by viewModel.clone.collectAsStateWithLifecycle()
    var form by rememberSaveable(stateSaver = CloneForm.Saver) { mutableStateOf(CloneForm()) }
    val close = {
        viewModel.editClone()
        onClose()
    }
    val done = state as? CloneState.Done
    val working = state == CloneState.Working
    val startSeconds = parseStartSeconds(form.start)
    val ready = form.consent && startSeconds != INVALID_TIME && form.url.isNotBlank() && form.name.isNotBlank()
    FullScreenDialog(
        title = stringResource(R.string.vieneu_clone_title),
        closeLabel = stringResource(R.string.vieneu_clone_close),
        onClose = close,
        actions = {
            if (done != null) {
                AppButton(stringResource(R.string.vieneu_clone_use), {
                    viewModel.selectVoice(done.voice.name)
                    close()
                }, Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                    AppButton(stringResource(R.string.vieneu_clone_retry), viewModel::editClone, Modifier.weight(1f), ButtonVariant.Secondary)
                    AppButton(stringResource(R.string.vieneu_clone_close), close, Modifier.weight(1f), ButtonVariant.Text)
                }
            } else {
                if (working) WorkingLine()
                (state as? CloneState.Failed)?.let { StatusText(it.message.text(), isError = true) }
                AppButton(
                    stringResource(R.string.vieneu_clone_submit),
                    { viewModel.cloneFromYoutube(form.url, form.name, startSeconds) },
                    Modifier.fillMaxWidth(),
                    enabled = ready,
                    loading = working,
                )
            }
        },
    ) {
        if (done != null) {
            CloneResult(done, viewModel)
        } else {
            CloneFormFields(form, editable = !working, startValid = startSeconds != INVALID_TIME) { form = it }
        }
    }
}

@Composable
private fun ColumnScope.CloneFormFields(form: CloneForm, editable: Boolean, startValid: Boolean, onChange: (CloneForm) -> Unit) {
    StatusText(stringResource(R.string.vieneu_clone_hint))
    LabeledField(R.string.vieneu_clone_url) {
        AppTextField(
            form.url, { onChange(form.copy(url = it)) }, Modifier.fillMaxWidth(), enabled = editable,
            placeholder = stringResource(R.string.vieneu_clone_url_placeholder),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            LabeledField(R.string.vieneu_clone_name, Modifier.weight(1f)) {
                AppTextField(
                    form.name, { onChange(form.copy(name = it.take(MAX_NAME_CHARS))) }, Modifier.fillMaxWidth(), enabled = editable,
                    placeholder = stringResource(R.string.vieneu_clone_name_placeholder),
                )
            }
            LabeledField(R.string.vieneu_clone_start, Modifier.weight(1f)) {
                AppTextField(
                    form.start, { onChange(form.copy(start = it)) }, Modifier.fillMaxWidth(), enabled = editable,
                    placeholder = stringResource(R.string.vieneu_clone_start_placeholder),
                    isError = !startValid,
                )
            }
        }
        Text(
            stringResource(if (startValid) R.string.vieneu_clone_start_hint else R.string.vieneu_clone_start_invalid),
            style = MaterialTheme.typography.bodySmall,
            color = if (startValid) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
        )
    }
    AppCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = MinTouchTarget)
                .toggleable(form.consent, enabled = editable, role = Role.Checkbox) { onChange(form.copy(consent = it)) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Checkbox(checked = form.consent, onCheckedChange = null, enabled = editable)
            Text(stringResource(R.string.vieneu_clone_consent), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun CloneResult(done: CloneState.Done, viewModel: VieneuSettingsViewModel) {
    val sampleError by viewModel.sampleError.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Box(
            Modifier.size(EmptyStateBadgeSize).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(EmptyStateIconSize))
        }
        Text(
            stringResource(R.string.vieneu_clone_done_title, done.voice.name),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        StatusText(stringResource(R.string.vieneu_clone_done_range, done.voice.sampleStart, done.voice.sampleEnd))
    }
    SubScreenRowCard(
        title = stringResource(R.string.vieneu_clone_listen),
        hint = stringResource(R.string.vieneu_clone_listen_hint),
        onClick = { viewModel.playSample(done.voice.samplePath) },
    )
    sampleError?.let { StatusText(it.text(), isError = true) }
    StatusText(stringResource(R.string.vieneu_clone_retry_hint))
}

/** "Nghe thử" as one card-wide touch target with a play icon. */
@Composable
private fun SubScreenRowCard(title: String, hint: String, onClick: () -> Unit) {
    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(Spacing.xs)) {
        SubScreenRow(title, hint, Icons.Outlined.PlayCircle, chevron = false, onClick = onClick)
    }
}

@Composable
private fun WorkingLine() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        CircularProgressIndicator(Modifier.size(InlineSpinnerSize), strokeWidth = InlineSpinnerStroke)
        StatusText(stringResource(R.string.vieneu_clone_working))
    }
}

@Composable
private fun LabeledField(label: Int, modifier: Modifier = Modifier, field: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(stringResource(label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        field()
    }
}

/** What the user typed; survives rotation and the trip to the result page and back ("Thử mốc khác"). */
private data class CloneForm(val url: String = "", val name: String = "", val start: String = "", val consent: Boolean = false) {
    companion object {
        val Saver = listSaver<CloneForm, Any>(
            save = { listOf(it.url, it.name, it.start, it.consent) },
            restore = { CloneForm(it[0] as String, it[1] as String, it[2] as String, it[3] as Boolean) },
        )
    }
}

/** The gateway allows 40 characters. */
private const val MAX_NAME_CHARS = 40
