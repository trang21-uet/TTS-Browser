package com.trangnx.ttsbrowser.ui.settings

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource

/** Plays one short in-memory clip (a cloned voice's sample). Main thread only. */
@OptIn(UnstableApi::class)
internal class SampleAudioPlayer(context: Context) {
    private val appContext = context.applicationContext
    private var player: ExoPlayer? = null

    fun play(audio: ByteArray) {
        val exo = player ?: ExoPlayer.Builder(appContext)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
                true, // A short preview: take focus so the reader pauses instead of talking over it.
            )
            .build()
            .also { player = it }
        exo.setMediaSource(
            ProgressiveMediaSource.Factory(DataSource.Factory { ByteArrayDataSource(audio) })
                .createMediaSource(MediaItem.fromUri("memory://sample.wav")),
        )
        exo.prepare()
        exo.play()
    }

    fun release() {
        player?.release()
        player = null
    }
}
