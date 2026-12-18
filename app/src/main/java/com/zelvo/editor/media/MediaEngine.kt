package com.zelvo.editor.media

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Transformer

/** Media3 factories. Own and release returned instances with the editor lifecycle. */
object MediaEngine {
    fun createPlayer(context: Context): ExoPlayer =
        ExoPlayer.Builder(context.applicationContext).build()

    fun createTransformer(context: Context, listener: Transformer.Listener): Transformer =
        Transformer.Builder(context.applicationContext).addListener(listener).build()

    fun mediaItem(uri: String): MediaItem = MediaItem.fromUri(uri)
}
