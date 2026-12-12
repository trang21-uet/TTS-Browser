package com.trangnx.ttsbrowser.ui.common

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalFocusManager

/**
 * Closing the keyboard (Back) ends editing: focus is cleared, so the field shows its value again
 * and anything committed on blur runs. Compose keeps focus otherwise, even after a tap elsewhere.
 * Only a shown -> hidden change counts: a field gains focus before the keyboard appears.
 * Call it while the field is focused, or where the field is the only one on screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClearFocusWhenImeHides() {
    val focusManager = LocalFocusManager.current
    val imeVisible = WindowInsets.isImeVisible
    var imeWasVisible by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible) {
        if (imeWasVisible && !imeVisible) focusManager.clearFocus()
        imeWasVisible = imeVisible
    }
}
