package com.zelvo.editor.media

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.effect.Crop
import androidx.media3.common.Effect
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.zelvo.editor.data.model.CanvasFitMode
import com.zelvo.editor.data.model.EditorProject
import java.io.File
import kotlin.math.roundToInt

data class ExportSize(val width: Int, val height: Int)

object MediaEngine {
    @OptIn(UnstableApi::class)
    fun createPlayer(context: Context): androidx.media3.exoplayer.ExoPlayer =
        androidx.media3.exoplayer.ExoPlayer.Builder(context.applicationContext).build().also {
            it.setVideoEffects(emptyList())
        }

    fun setPlaylist(player: androidx.media3.exoplayer.ExoPlayer, uris: List<String>) {
        player.setMediaItems(uris.map(MediaItem::fromUri))
        player.prepare()
    }

    fun exportSize(project: EditorProject, resolution: String): ExportSize {
        val ratio = project.width.toFloat() / project.height.coerceAtLeast(1)
        val shortSide = when (resolution) {
            "720p" -> 720
            "2K" -> 1440
            "4K" -> 2160
            else -> 1080
        }
        val w: Int
        val h: Int
        if (project.aspectRatio == "Original") {
            val scale = shortSide.toFloat() / minOf(project.width, project.height).coerceAtLeast(1)
            w = (project.width * scale).roundToInt()
            h = (project.height * scale).roundToInt()
        } else if (project.aspectRatio == "21:9" && resolution == "1080p") {
            w = 2560; h = 1080
        } else if (ratio >= 1f) {
            h = shortSide
            w = (shortSide * ratio).roundToInt()
        } else {
            w = shortSide
            h = (shortSide / ratio).roundToInt()
        }
        return ExportSize(even(w), even(h))
    }

    private fun even(value: Int): Int = (value.coerceAtLeast(2) / 2) * 2

    @OptIn(UnstableApi::class)
    fun exportClip(
        context: Context,
        uri: String,
        project: EditorProject,
        resolution: String,
        filterName: String = "None",
        filterIntensity: Float = 100f,
        trimStartMs: Long = 0L,
        trimEndMs: Long = androidx.media3.common.C.TIME_UNSET,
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
                val state = runCatching { transformer.getProgress(progressHolder) }
                    .getOrDefault(Transformer.PROGRESS_STATE_NOT_STARTED)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) onProgress(progressHolder.progress.coerceIn(0, 99))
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
            val size = exportSize(project, resolution)
            val layout = when (project.fitMode) {
                CanvasFitMode.FILL.name -> Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                CanvasFitMode.STRETCH.name -> Presentation.LAYOUT_STRETCH_TO_FIT
                else -> Presentation.LAYOUT_SCALE_TO_FIT
            }
            val presentation = Presentation.createForWidthAndHeight(size.width, size.height, layout)
            val zoom = project.canvasZoom.coerceIn(1f, 5f)
            val half = 1f / zoom
            val centerX = (-project.canvasOffsetX / zoom).coerceIn(-1f + half, 1f - half)
            val centerY = (project.canvasOffsetY / zoom).coerceIn(-1f + half, 1f - half)
            val videoEffects = mutableListOf<Effect>()
            if (zoom > 1.001f || kotlin.math.abs(project.canvasOffsetX) > .001f || kotlin.math.abs(project.canvasOffsetY) > .001f) {
                videoEffects.add(Crop(centerX - half, centerX + half, centerY - half, centerY + half))
            }
            videoEffects.addAll(FilterPresets.effects(filterName, filterIntensity))
            videoEffects.add(presentation)
            val mediaItem = MediaItem.Builder()
                .setUri(uri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(trimStartMs.coerceAtLeast(0L))
                        .apply {
                            if (trimEndMs != androidx.media3.common.C.TIME_UNSET && trimEndMs > trimStartMs) {
                                setEndPositionMs(trimEndMs)
                            }
                        }
                        .build()
                )
                .build()
            val edited = EditedMediaItem.Builder(mediaItem)
                .setEffects(Effects(emptyList(), videoEffects))
                .build()
            transformer = Transformer.Builder(context.applicationContext)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .addListener(listener)
                .build()
            transformer.start(edited, output.absolutePath)
            handler.post(poll)
        }.onFailure {
            handler.removeCallbacks(poll)
            onFailure(it)
        }
    }
}
