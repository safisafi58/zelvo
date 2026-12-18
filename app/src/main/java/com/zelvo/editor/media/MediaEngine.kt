package com.zelvo.editor.media

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Transformer
import java.io.File

object MediaEngine {
    fun createPlayer(context: Context): ExoPlayer =
        ExoPlayer.Builder(context.applicationContext).build()

    fun setPlaylist(player: ExoPlayer, uris: List<String>) {
        player.setMediaItems(uris.map(MediaItem::fromUri))
        player.prepare()
    }

    fun exportClip(
        context: Context,
        uri: String,
        onComplete: (File) -> Unit,
        onFailure: (Throwable) -> Unit
    ) {
        val output = File(context.cacheDir, "zelvo-export-${System.currentTimeMillis()}.mp4")
        val listener = object : Transformer.Listener {
            override fun onCompleted(
                composition: androidx.media3.transformer.Composition,
                exportResult: androidx.media3.transformer.ExportResult
            ) {
                onComplete(output)
            }

            override fun onError(
                composition: androidx.media3.transformer.Composition,
                exportResult: androidx.media3.transformer.ExportResult,
                exportException: androidx.media3.transformer.ExportException
            ) {
                onFailure(exportException)
            }
        }
        runCatching {
            Transformer.Builder(context.applicationContext).addListener(listener).build()
                .start(EditedMediaItem.Builder(MediaItem.fromUri(uri)).build(), output.absolutePath)
        }.onFailure(onFailure)
    }
}
