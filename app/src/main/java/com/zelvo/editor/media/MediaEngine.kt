package com.zelvo.editor.media

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import java.io.File

object MediaEngine {
    fun createPlayer(context: Context): ExoPlayer =
        ExoPlayer.Builder(context.applicationContext).build()

    fun setPlaylist(player: ExoPlayer, uris: List<String>) {
        player.setMediaItems(uris.map(MediaItem::fromUri))
        player.prepare()
    }

    @OptIn(UnstableApi::class)
    fun exportClip(
        context: Context,
        uri: String,
        onProgress: (Int) -> Unit = {},
        onComplete: (File) -> Unit,
        onFailure: (Throwable) -> Unit
    ) {
        val output = File(context.cacheDir, "zelvo-export-${System.currentTimeMillis()}.mp4")
        val handler = Handler(Looper.getMainLooper())
        lateinit var transformer: Transformer
        val progressHolder = ProgressHolder()
        val poll = object : Runnable {
            override fun run() {
                val state = runCatching { transformer.getProgress(progressHolder) }.getOrDefault(Transformer.PROGRESS_STATE_NOT_STARTED)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(progressHolder.progress.coerceIn(0, 99))
                }
                if (state != Transformer.PROGRESS_STATE_NOT_STARTED) handler.postDelayed(this, 250)
            }
        }
        val listener = object : Transformer.Listener {
            override fun onCompleted(
                composition: androidx.media3.transformer.Composition,
                exportResult: androidx.media3.transformer.ExportResult
            ) {
                handler.removeCallbacks(poll)
                onProgress(100)
                onComplete(output)
            }

            override fun onError(
                composition: androidx.media3.transformer.Composition,
                exportResult: androidx.media3.transformer.ExportResult,
                exportException: androidx.media3.transformer.ExportException
            ) {
                handler.removeCallbacks(poll)
                onFailure(exportException)
            }
        }
        runCatching {
            transformer = Transformer.Builder(context.applicationContext).addListener(listener).build()
            transformer.start(EditedMediaItem.Builder(MediaItem.fromUri(uri)).build(), output.absolutePath)
            handler.post(poll)
        }.onFailure {
            handler.removeCallbacks(poll)
            onFailure(it)
        }
    }
}
