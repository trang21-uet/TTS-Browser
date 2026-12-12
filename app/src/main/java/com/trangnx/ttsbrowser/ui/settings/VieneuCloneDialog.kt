package com.trangnx.ttsbrowser.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.ui.theme.MinTouchTarget
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** YouTube link → cloned voice. Nothing is sent until the user confirms they may use the voice. */
@Composable
internal fun VieneuCloneDialog(viewModel: VieneuSettingsViewModel, onClose: () -> Unit) {
    val state by viewModel.clone.collectAsStateWithLifecycle()
    val sampleError by viewModel.sampleError.collectAsStateWithLifecycle()
    var url by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var start by rememberSaveable { mutableStateOf("") }
    var consent by rememberSaveable { mutableStateOf(false) }
    val startSeconds = parseStartSeconds(start)
    val startValid = startSeconds != INVALID_TIME
    val close = {
        viewModel.editClone()
        onClose()
    }
    val done = state as? CloneState.Done

    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(R.string.vieneu_clone_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (done != null) {
                    Text(stringResource(R.string.vieneu_clone_done, done.voice.name, done.voice.sampleStart, done.voice.sampleEnd))
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        OutlinedButton(onClick = { viewModel.playSample(done.voice.samplePath) }) {
                            Text(stringResource(R.string.vieneu_clone_listen))
                        }
                        TextButton(onClick = viewModel::editClone) { Text(stringResource(R.string.vieneu_clone_retry)) }
                    }
                    sampleError?.let { StatusText(it.text(), isError = true) }
                } else {
                    val editable = state != CloneState.Working
                    Text(stringResource(R.string.vieneu_clone_hint))
                    Field(url, { url = it }, R.string.vieneu_clone_url, editable, KeyboardType.Uri)
                    Field(name, { name = it.take(MAX_NAME_CHARS) }, R.string.vieneu_clone_name, editable, KeyboardType.Text)
                    Field(start, { start = it }, R.string.vieneu_clone_start, editable, KeyboardType.Text,
                        error = if (startValid) null else stringResource(R.string.vieneu_clone_start_invalid))
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = MinTouchTarget)
                            .toggleable(consent, enabled = editable, role = Role.Checkbox) { consent = it },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = consent, onCheckedChange = null, enabled = editable)
                        Text(stringResource(R.string.vieneu_clone_consent))
                    }
                    when (val s = state) {
                        CloneState.Working -> {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                            StatusText(stringResource(R.string.vieneu_clone_working))
                        }
                        is CloneState.Failed -> StatusText(s.message.text(), isError = true)
                        else -> Unit
                    }
                }
            }
        },
        confirmButton = {
            if (done != null) {
                TextButton(onClick = {
                    viewModel.selectVoice(done.voice.name)
                    close()
                }) { Text(stringResource(R.string.vieneu_clone_use)) }
            } else {
                TextButton(
                    onClick = { viewModel.cloneFromYoutube(url, name, startSeconds) },
                    enabled = consent && startValid && url.isNotBlank() && name.isNotBlank() && state != CloneState.Working,
                ) { Text(stringResource(R.string.vieneu_clone_submit)) }
            }
        },
        dismissButton = {
            TextButton(onClick = close) { Text(stringResource(R.string.vieneu_clone_close)) }
        },
    )
}

@Composable
private fun Field(
    value: String,
    onChange: (String) -> Unit,
    label: Int,
    enabled: Boolean,
    keyboard: KeyboardType,
    error: String? = null,
) {
    OutlinedTextField(
        value = value, onValueChange = onChange, enabled = enabled, singleLine = true,
        label = { Text(stringResource(label)) },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The gateway allows 40 characters. */
private const val MAX_NAME_CHARS = 40
