package com.trangnx.ttsbrowser.ui.player

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.trangnx.ttsbrowser.playback.SleepTimer
import com.trangnx.ttsbrowser.playback.SleepTimerState
import kotlinx.coroutines.delay

/**
 * Minutes left on [countdown], recomposing once a minute (just after each whole minute passes), not
 * every second. Re-read when the screen comes back, since the wait does not run while the phone sleeps.
 */
@Composable
fun rememberMinutesLeft(countdown: SleepTimerState.Countdown): Int {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(countdown, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now = SystemClock.elapsedRealtime()
                val left = countdown.endsAt - now
                if (left <= 0) break
                delay(left % SleepTimer.MS_PER_MINUTE + 1)
            }
        }
    }
    return countdown.minutesLeft(now)
}
