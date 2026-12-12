package com.trangnx.ttsbrowser.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.db.BookWithProgress
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.AppTextField
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.theme.Spacing

/**
 * Asks for [item]'s chapter count, prefilled with the one shown now. Blank saves null (back to the
 * count found on the story's pages); anything that is not a positive number is refused in place.
 */
@Composable
fun TotalChaptersDialog(item: BookWithProgress, onSave: (Int?) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable(item.book.id) { mutableStateOf(item.book.userTotalChapters?.toString().orEmpty()) }
    var invalid by rememberSaveable(item.book.id) { mutableStateOf(false) }
    val save = {
        val value = text.trim()
        val total = value.toIntOrNull()
        when {
            value.isEmpty() -> onSave(null)
            total != null && total > 0 -> onSave(total)
            else -> invalid = true
        }
    }
    val detected = item.book.detectedTotalChapters
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(stringResource(R.string.library_total_title))
                Text(
                    item.book.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                AppTextField(
                    value = text,
                    onValueChange = {
                        text = it.filter(Char::isDigit).take(MAX_DIGITS)
                        invalid = false
                    },
                    label = stringResource(R.string.library_total_label),
                    placeholder = detected?.toString() ?: EXAMPLE_TOTAL,
                    error = if (invalid) stringResource(R.string.library_total_invalid) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { save() }),
                )
                Text(
                    if (detected != null) {
                        stringResource(R.string.library_total_detected, detected)
                    } else {
                        stringResource(R.string.library_total_not_detected)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { AppButton(stringResource(R.string.action_save), onClick = save, variant = ButtonVariant.Primary) },
        dismissButton = { AppButton(stringResource(R.string.picker_cancel), onClick = onDismiss, variant = ButtonVariant.Text) },
    )
}

private const val MAX_DIGITS = 5
private const val EXAMPLE_TOTAL = "1200"
