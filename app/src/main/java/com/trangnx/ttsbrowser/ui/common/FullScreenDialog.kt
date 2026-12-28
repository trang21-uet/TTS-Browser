package com.trangnx.ttsbrowser.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.trangnx.ttsbrowser.ui.theme.LocalDarkTheme
import com.trangnx.ttsbrowser.ui.theme.PinnedActionsMinHeight
import com.trangnx.ttsbrowser.ui.theme.Spacing
import com.trangnx.ttsbrowser.ui.theme.TopBarHeight

/** How a [FullScreenDialog] closes: X for a task that is dropped, back arrow for a guide. */
enum class CloseIcon { Close, Back }

/**
 * A whole-screen page over everything (the reader included) for a self-contained task: adding a
 * VieNeu voice, the background playback guide. Top row with [closeIcon] and a Literata title, the
 * [content] scrolls, [actions] stay pinned at the bottom above the keyboard; when that leaves too little
 * room for the content (landscape with the keyboard open), they scroll after it. Back also closes.
 */
@Composable
fun FullScreenDialog(
    title: String,
    closeLabel: String,
    onClose: () -> Unit,
    closeIcon: CloseIcon = CloseIcon.Close,
    actions: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        SystemBarIconsForAppTheme()
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
                val pinActions = maxHeight >= PinnedActionsMinHeight
                Column(Modifier.fillMaxSize()) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = TopBarHeight).padding(horizontal = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        IconButton(onClick = onClose) {
                            val icon = if (closeIcon == CloseIcon.Close) Icons.Filled.Close else Icons.AutoMirrored.Filled.ArrowBack
                            Icon(icon, contentDescription = closeLabel)
                        }
                        Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                    }
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.xl),
                        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                    ) {
                        content()
                        if (!pinActions) DialogActions(Modifier.padding(bottom = Spacing.xl), actions)
                    }
                    if (pinActions) DialogActions(Modifier.padding(Spacing.xl), actions)
                }
            }
        }
    }
}

@Composable
private fun DialogActions(modifier: Modifier, actions: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.md), content = actions)
}

/** The dialog has its own window: give its bars the icons of the app's paper, not the window default. */
@Composable
private fun SystemBarIconsForAppTheme() {
    val view = LocalView.current
    val dark = LocalDarkTheme.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}
