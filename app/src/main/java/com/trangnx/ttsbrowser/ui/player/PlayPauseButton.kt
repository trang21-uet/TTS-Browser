package com.trangnx.ttsbrowser.ui.player

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.playback.PlaybackUiState
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerSize
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerStroke

/**
 * Play/pause toggle with a spinner while the engine starts. [filled] makes it a round `primary` button
 * of [size] (64 dp in the reader, 48 dp in the mini player); otherwise it is a plain icon button.
 */
@Composable
fun PlayPauseButton(
    state: PlaybackUiState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    size: Dp = 56.dp,
) {
    val content: @Composable () -> Unit = {
        when {
            state.isBuffering -> CircularProgressIndicator(Modifier.size(InlineSpinnerSize), color = LocalContentColor.current, strokeWidth = InlineSpinnerStroke)
            state.showPlay -> Icon(Icons.Filled.PlayArrow, stringResource(R.string.player_play))
            else -> Icon(Icons.Filled.Pause, stringResource(R.string.player_pause))
        }
    }
    if (filled) {
        FilledIconButton(onClick = onClick, modifier = modifier.size(size), content = content)
    } else {
        IconButton(onClick = onClick, modifier = modifier, content = content)
    }
}
