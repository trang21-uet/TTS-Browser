package com.trangnx.ttsbrowser.ui.reader

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.trangnx.ttsbrowser.R

/** Overflow menu of the reader's top bar; null actions are hidden. */
@Composable
internal fun ReaderMenu(
    onOpenPage: () -> Unit,
    saved: Boolean,
    onSave: () -> Unit,
    onPickOther: (() -> Unit)?,
    onClearRule: (() -> Unit)?,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Outlined.MoreVert, stringResource(R.string.browser_menu))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            val item: @Composable (Int, () -> Unit) -> Unit = { label, onClick ->
                DropdownMenuItem(
                    text = { Text(stringResource(label)) },
                    onClick = {
                        expanded = false
                        onClick()
                    },
                )
            }
            if (saved) {
                DropdownMenuItem(text = { Text(stringResource(R.string.reader_saved_book)) }, onClick = {}, enabled = false)
            } else {
                item(R.string.reader_save_book, onSave)
            }
            item(R.string.reader_open_page, onOpenPage)
            onPickOther?.let { item(R.string.extract_pick_other, it) }
            onClearRule?.let { item(R.string.extract_clear_rule, it) }
        }
    }
}
