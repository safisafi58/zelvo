package com.zelvo.editor.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.AudioFormat
import android.net.Uri
import android.util.LruCache
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.nio.ByteOrder
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.sqrt
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.geometry.Offset
import com.zelvo.editor.data.model.TimelineClip
import com.zelvo.editor.data.model.ClipTransition
import com.zelvo.editor.data.model.TrackKind
import com.zelvo.editor.ui.components.ZelvoText
import com.zelvo.editor.ui.components.ZelvoIcon
import com.zelvo.editor.ui.theme.*
import kotlinx.coroutines.launch
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collect
import kotlin.math.roundToInt

@Composable
fun SyncedTimelineEditor(
    clips: List<TimelineClip>, selectedId: String?, playheadMs: Long,
    timelineState: TimelineState, isPlaying: Boolean,
    onSelect: (String) -> Unit, onAdd: () -> Unit,
    onSeek: (Long, Boolean) -> Unit, onDragStart: () -> Unit, onDragEnd: () -> Unit,
    onTrim: (String, Boolean, Long, Int) -> Unit,
    onMove: (String, Long) -> Unit,
    transitions: List<ClipTransition>, onJunction: (String, String) -> Unit
) {
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var viewportPx by remember { mutableIntStateOf(1) }
    var dragging by remember { mutableStateOf(false) }
    val scale = timelineState.pixelsPerMs
    val duration = clips.maxOfOrNull { it.endOnTimelineMs } ?: 0L
    val video = clips.filter { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }.sortedBy { it.startMs }
    val audio = clips.filter { it.kind == TrackKind.AUDIO }.sortedBy { it.startMs }
    val voice = clips.filter { it.kind == TrackKind.VOICE_OVER }.sortedBy { it.startMs }
    val texts = clips.filter { it.kind == TrackKind.TEXT }.sortedBy { it.startMs }
    val stickers = clips.filter { it.kind == TrackKind.STICKER }.sortedBy { it.startMs }
    val contentWidthPx = (duration * scale).roundToInt().coerceAtLeast(viewportPx)
    val contentWidth = with(density) { contentWidthPx.toDp() }

    LaunchedEffect(playheadMs) {
        if (!timelineState.isUserSeeking) timelineState.positionMs = playheadMs
    }
    LaunchedEffect(playheadMs, isPlaying, viewportPx, contentWidthPx) {
        if (isPlaying && !dragging) scroll.scrollTo((playheadMs * scale).roundToInt().coerceIn(0, scroll.maxValue))
    }
    LaunchedEffect(scroll, scale) {
        snapshotFlow { scroll.value to scroll.isScrollInProgress }.collect { pair ->
            val value = pair.first
            val active = pair.second
            timelineState.scrollPx = value.toFloat()
            if (active && !dragging) { dragging = true; timelineState.isUserSeeking = true; onDragStart() }
            if (active) onSeek((value / scale).roundToInt().toLong().coerceIn(0L, duration), false)
            if (!active && dragging) { dragging = false; timelineState.isUserSeeking = false; onSeek((value / scale).toLong().coerceIn(0L, duration), true); onDragEnd() }
        }
    }

    Column(Modifier.fillMaxWidth().background(Color(0xFF121214)).padding(vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            ZelvoText("TIMELINE", TextMuted, 9, FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Row(Modifier.background(SurfaceRaised, RoundedCornerShape(8.dp)).padding(horizontal = 9.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                ZelvoText(formatTimelineTime(timelineState.positionMs), Color(0xFFD0D0D6), 14, FontWeight.Bold)
            }
            ZelvoText("  /  " + formatTimelineTime(duration), TextMuted, 11, FontWeight.Medium)
        }
        Box(Modifier.fillMaxWidth().height(134.dp)
            .pointerInput(duration) {
                awaitEachGesture {
                    var previousDistance = 0f
                    var gestureActive = true
                    while (gestureActive) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            val p1 = pressed[0].position
                            val p2 = pressed[1].position
                            val dx = p1.x - p2.x
                            val dy = p1.y - p2.y
                            val distance = sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
                            if (previousDistance > 0f) {
                                val oldScale = timelineState.pixelsPerSecond
                                val newScale = (oldScale * distance / previousDistance).coerceIn(10f, 500f)
                                // Preserve the time directly under the fixed center playhead.
                                val centerTimePx = scroll.value + viewportPx / 2f
                                timelineState.pixelsPerSecond = newScale
                                val target = (centerTimePx * newScale / oldScale - viewportPx / 2f).roundToInt()
                                scope.launch { scroll.scrollTo(target.coerceIn(0, scroll.maxValue)) }
                            }
                            previousDistance = distance
                            event.changes.forEach { it.consume() }
                        } else previousDistance = 0f
                        gestureActive = event.changes.any { it.pressed }
                    }
                }
            }.onSizeChanged { viewportPx = it.width }) {
            Row(Modifier.fillMaxSize().horizontalScroll(scroll)) {
                Spacer(Modifier.width(with(density) { (viewportPx / 2f).toDp() }))
                Column(Modifier.width(contentWidth)) {
                    TimelineRulerCanvas(duration, timelineState.pixelsPerSecond, Modifier.fillMaxWidth().height(30.dp))
                    TimelineLaneRow("VIDEO", video, selectedId, Accent, timelineState.pixelsPerSecond, 48.dp, onSelect, onTrim, onSeek, onMove, transitions, onJunction)
                    TimelineLaneRow("TEXT", texts, selectedId, TrackText, timelineState.pixelsPerSecond, 22.dp, onSelect, onTrim, onSeek, onMove, emptyList(), onJunction)
                    TimelineLaneRow("STICKERS", stickers, selectedId, TrackSticker, timelineState.pixelsPerSecond, 22.dp, onSelect, onTrim, onSeek, onMove, emptyList(), onJunction)
                    TimelineLaneRow("MUSIC", audio, selectedId, TrackMusic, timelineState.pixelsPerSecond, 25.dp, onSelect, onTrim, onSeek, onMove, emptyList(), onJunction)
                    TimelineLaneRow("VOICE-OVER", voice, selectedId, TrackVoice, timelineState.pixelsPerSecond, 25.dp, onSelect, onTrim, onSeek, onMove, emptyList(), onJunction)
                }
                Spacer(Modifier.width(with(density) { (viewportPx / 2f).toDp() }))
            }
            Box(Modifier.align(Alignment.Center).width(2.dp).fillMaxHeight().background(Color.White))
            Box(Modifier.align(Alignment.BottomEnd).padding(5.dp).size(28.dp).clip(RoundedCornerShape(20.dp)).background(SurfaceRaised).clickable(onClick = onAdd), contentAlignment = Alignment.Center) {
                ZelvoIcon("plus", tint = Accent, modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun TimelineRulerCanvas(durationMs: Long, pixelsPerSecond: Float, modifier: Modifier) {
    val density = LocalDensity.current
    val labelSizePx = with(density) { 12.sp.toPx() }
    Canvas(modifier) {
        val last = (durationMs / 1000L).toInt() + 1
        val required = kotlin.math.ceil(58f / pixelsPerSecond.coerceAtLeast(1f)).toInt().coerceAtLeast(1)
        val step = when {
            required <= 1 -> 1
            required <= 2 -> 2
            required <= 5 -> 5
            required <= 10 -> 10
            else -> ((required + 4) / 5) * 5
        }
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(208, 208, 214)
            textSize = labelSizePx
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
        for (second in 0..last) {
            val x = second * pixelsPerSecond
            if (x > size.width) break
            val major = second % step == 0
            drawLine(
                if (major) Color(0xFFD0D0D6).copy(alpha = .78f) else Color(0xFF77777F).copy(alpha = .7f),
                Offset(x, 0f), Offset(x, if (major) size.height * .72f else size.height * .28f),
                if (major) 1.1f else .7f
            )
            if (major && x + 50f < size.width) {
                val label = "%02d:%02d".format(second / 60, second % 60)
                drawContext.canvas.nativeCanvas.drawText(label, x + 4f, size.height - 2f, paint)
            }
        }
        if (pixelsPerSecond >= 80f) {
            var tickMs = 100L
            while (tickMs < durationMs) {
                val x = tickMs * pixelsPerSecond / 1000f
                if (x > size.width) break
                val twoHundred = tickMs % 200L == 0L
                val onSecond = tickMs % 1000L == 0L
                if (!onSecond) {
                    drawLine(
                        if (twoHundred) Color(0xFFB8B8C0).copy(alpha = .72f) else Color(0xFF77777F).copy(alpha = .55f),
                        Offset(x, 0f),
                        Offset(x, size.height * if (twoHundred) .48f else .25f),
                        if (twoHundred) 1f else .65f
                    )
                }
                tickMs += 100L
            }
        }
    }
}

@Composable
private fun TimelineLaneRow(label: String, items: List<TimelineClip>, selectedId: String?, tint: Color, pixelsPerSecond: Float, height: androidx.compose.ui.unit.Dp, onSelect: (String) -> Unit, onTrim: (String, Boolean, Long, Int) -> Unit, onSeek: (Long, Boolean) -> Unit, onMove: (String, Long) -> Unit, transitions: List<ClipTransition>, onJunction: (String, String) -> Unit) {
    val density = LocalDensity.current
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    var movingClipId by remember { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxWidth().height(height).padding(vertical = 1.dp)) {
        items.forEach { clip ->
            val x = with(density) { (clip.startMs * pixelsPerSecond / 1000f).toDp() }
            val w = with(density) { (clip.durationMs * pixelsPerSecond / 1000f).coerceAtLeast(24f).toDp() }
            val selected = clip.id == selectedId
            var isMoving by remember(clip.id) { mutableStateOf(false) }
            var moveDeltaPx by remember(clip.id) { mutableFloatStateOf(0f) }
            val moveScale by animateFloatAsState(if (isMoving) 1.05f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "clipMoveScale")
            Box(
                Modifier.offset(x = x).width(w).fillMaxHeight().clip(RoundedCornerShape(11.dp))
                    .graphicsLayer { translationX = moveDeltaPx; scaleX = moveScale; scaleY = moveScale; shadowElevation = if (isMoving) 12.dp.toPx() else 0f; alpha = if (movingClipId != null && movingClipId != clip.id) .62f else 1f }
                    .background(tint.copy(alpha = .72f))
                    .then(if (selected) Modifier.shadow(6.dp, RoundedCornerShape(11.dp)).border(2.dp, Accent, RoundedCornerShape(11.dp)) else Modifier.border(1.dp, tint, RoundedCornerShape(11.dp)))
                    .clickable { onSelect(clip.id) }
                    .pointerInput(clip.id, pixelsPerSecond) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = { isMoving = true; movingClipId = clip.id; moveDeltaPx = 0f; onSelect(clip.id); haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                            onDragEnd = { val target = (clip.startMs + (moveDeltaPx / (pixelsPerSecond / 1000f)).roundToInt()).coerceAtLeast(0L); isMoving = false; movingClipId = null; moveDeltaPx = 0f; onMove(clip.id, target) },
                            onDragCancel = { isMoving = false; movingClipId = null; moveDeltaPx = 0f },
                            onDrag = { change, amount -> change.consume(); moveDeltaPx += amount.x }
                        )
                    }
            ) {
                if (clip.kind == TrackKind.VIDEO || clip.kind == TrackKind.PHOTO) {
                    val frameCount = (w.value / 48f).toInt().coerceIn(1, 8)
                    Row(Modifier.fillMaxSize()) {
                        repeat(frameCount) { frameIndex ->
                            val sourceMs = (clip.trimStartMs + ((clip.trimEndMs - clip.trimStartMs).coerceAtLeast(0L) * frameIndex / frameCount)).coerceAtMost(clip.trimEndMs)
                            TimelineVideoThumbnail(clip.uri, sourceMs * 1000L, clip.kind == TrackKind.PHOTO, Modifier.weight(1f).fillMaxHeight(), context)
                        }
                    }
                } else if (clip.kind == TrackKind.AUDIO || clip.kind == TrackKind.VOICE_OVER) {
                    AudioWaveform(clip.uri, tint, Modifier.fillMaxSize().padding(horizontal = 4.dp))
                } else if (clip.text.isNotBlank()) {
                    ZelvoText(clip.text, Color.White, 7, FontWeight.Medium, Modifier.align(Alignment.CenterStart).padding(horizontal = 4.dp))
                }
                if (selected && (clip.kind == TrackKind.VIDEO || clip.kind == TrackKind.PHOTO)) {
                    TrimGestureHandle(Modifier.align(Alignment.CenterStart), clip, true, pixelsPerSecond, onTrim, onSeek)
                    TrimGestureHandle(Modifier.align(Alignment.CenterEnd), clip, false, pixelsPerSecond, onTrim, onSeek)
                }
            }
            if (isMoving) {
                Box(Modifier.offset(x = x + w + with(density) { moveDeltaPx.toDp() }).width(2.dp).fillMaxHeight().background(Accent))
            }
            val nextClip = items.firstOrNull { it.startMs >= clip.endOnTimelineMs && it.id != clip.id }
            if ((clip.kind == TrackKind.VIDEO || clip.kind == TrackKind.PHOTO) && nextClip != null && kotlin.math.abs(clip.endOnTimelineMs - nextClip.startMs) <= 50L) {
                val transition = transitions.firstOrNull { it.fromClipId == clip.id && it.toClipId == nextClip.id }
                Box(Modifier.offset(x = x + w - 13.dp).align(Alignment.CenterStart).size(26.dp).clip(CircleShape)
                    .background(Color(0xE91A1A20)).border(1.dp, if (transition != null) Accent else Color.White.copy(alpha = .35f), CircleShape)
                    .clickable { onJunction(clip.id, nextClip.id) }, contentAlignment = Alignment.Center) {
                    ZelvoIcon("diamond", tint = if (transition != null) Accent else Color.White, modifier = Modifier.size(14.dp))
                }
                if (transition != null) {
                    ZelvoText(transition.durationMs.toString() + "ms", Accent, 7, FontWeight.Bold, Modifier.offset(x = x + w - 34.dp).align(Alignment.TopStart))
                    ZelvoText(transition.durationMs.toString() + "ms", Accent, 7, FontWeight.Bold, Modifier.offset(x = x + w + 4.dp).align(Alignment.BottomStart))
                }
            }
            val isSplitSeam = items.any { previous ->
                previous.id != clip.id && kotlin.math.abs(previous.endOnTimelineMs - clip.startMs) <= 2L
            }
            if (isSplitSeam) {
                Box(
                    Modifier.offset(x = x).width(1.dp).fillMaxHeight()
                        .background(Color.White.copy(alpha = .95f))
                )
            }
        }
    }
}

private object TimelineWaveformCache {
    private val cache = object : LruCache<String, FloatArray>(96 * 96) {
        override fun sizeOf(key: String, value: FloatArray): Int = value.size * 4
    }
    fun get(key: String): FloatArray? = cache.get(key)
    fun put(key: String, value: FloatArray) { cache.put(key, value) }
}

@Composable
private fun AudioWaveform(uri: String, tint: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val waveform by produceState<FloatArray?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            TimelineWaveformCache.get(uri) ?: decodeAudioWaveform(context, uri).also {
                if (it.isNotEmpty()) TimelineWaveformCache.put(uri, it)
            }
        }
    }
    Canvas(modifier) {
        val values = waveform
        val center = size.height / 2f
        if (values.isNullOrEmpty()) {
            drawLine(tint.copy(alpha = .35f), Offset(0f, center), Offset(size.width, center), 1.dp.toPx())
        } else {
            val step = size.width / values.size.coerceAtLeast(1)
            val barWidth = (step * .58f).coerceAtLeast(1.dp.toPx())
            values.forEachIndexed { index, amplitude ->
                val height = (amplitude.coerceIn(0f, 1f) * size.height * .88f).coerceAtLeast(2.dp.toPx())
                val x = index * step + (step - barWidth) / 2f
                drawRoundRect(
                    color = tint.copy(alpha = .48f + amplitude.coerceIn(0f, 1f) * .48f),
                    topLeft = Offset(x, center - height / 2f),
                    size = androidx.compose.ui.geometry.Size(barWidth, height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f)
                )
            }
        }
    }
}

private fun decodeAudioWaveform(context: Context, uri: String, bars: Int = 96): FloatArray {
    val extractor = MediaExtractor()
    var decoder: MediaCodec? = null
    return try {
        extractor.setDataSource(context, Uri.parse(uri), null)
        val trackIndex = (0 until extractor.trackCount).firstOrNull { index ->
            extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
        } ?: return FloatArray(0)
        extractor.selectTrack(trackIndex)
        val inputFormat = extractor.getTrackFormat(trackIndex)
        val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return FloatArray(0)
        val durationUs = inputFormat.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
        decoder = MediaCodec.createDecoderByType(mime)
        decoder.configure(inputFormat, null, null, 0)
        decoder.start()
        val peaks = FloatArray(bars)
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var idleLoops = 0
        var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(1)
        var channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
        var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

        while (!outputDone && idleLoops < 12000) {
            var madeProgress = false
            if (!inputDone) {
                val inputIndex = decoder.dequeueInputBuffer(10000L)
                if (inputIndex >= 0) {
                    val inputBuffer = decoder.getInputBuffer(inputIndex)
                    if (inputBuffer != null) {
                        inputBuffer.clear()
                        val sampleSize = extractor.readSampleData(inputBuffer, 0)
                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val sampleTime = extractor.sampleTime.coerceAtLeast(0L)
                            decoder.queueInputBuffer(inputIndex, 0, sampleSize, sampleTime, 0)
                            extractor.advance()
                        }
                        madeProgress = true
                    }
                }
            }
            val outputIndex = decoder.dequeueOutputBuffer(info, 10000L)
            when {
                outputIndex >= 0 -> {
                    val outputBuffer = decoder.getOutputBuffer(outputIndex)
                    if (info.size > 0 && outputBuffer != null) {
                        val format = decoder.outputFormat
                        sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(1)
                        channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        pcmEncoding = runCatching { format.getInteger(MediaFormat.KEY_PCM_ENCODING) }.getOrDefault(AudioFormat.ENCODING_PCM_16BIT)
                        outputBuffer.position(info.offset)
                        outputBuffer.limit(info.offset + info.size)
                        val pcm = outputBuffer.slice().order(ByteOrder.LITTLE_ENDIAN)
                        val bytesPerSample = if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) 4 else 2
                        val frames = pcm.remaining() / (bytesPerSample * channels)
                        for (frame in 0 until frames) {
                            var peak = 0f
                            repeat(channels) {
                                val sample = if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                    kotlin.math.abs(pcm.getFloat())
                                } else {
                                    kotlin.math.abs(pcm.getShort().toInt() / 32768f)
                                }
                                peak = maxOf(peak, sample)
                            }
                            val timestamp = info.presentationTimeUs + frame * 1_000_000L / sampleRate
                            val bucket = ((timestamp.coerceAtLeast(0L).toDouble() / durationUs) * bars).toInt().coerceIn(0, bars - 1)
                            peaks[bucket] = maxOf(peaks[bucket], peak)
                        }
                    }
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    decoder.releaseOutputBuffer(outputIndex, false)
                    madeProgress = true
                }
                outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> madeProgress = true
            }
            idleLoops = if (madeProgress) 0 else idleLoops + 1
        }
        peaks
    } catch (_: Exception) {
        FloatArray(0)
    } finally {
        runCatching { decoder?.stop() }
        runCatching { decoder?.release() }
        runCatching { extractor.release() }
    }
}

private object TimelineThumbCache {
    private const val MAX_DISK_BYTES = 64L * 1024L * 1024L
    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, value: Bitmap) { cache.put(key, value) }

    private fun file(context: Context, key: String): File {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
            .joinToString("") { "%02x".format(it) }
        return File(File(context.cacheDir, "timeline_thumbnails"), "$digest.jpg")
    }

    fun getDisk(context: Context, key: String): Bitmap? =
        runCatching { file(context, key).takeIf { it.isFile }?.let { BitmapFactory.decodeFile(it.absolutePath) } }.getOrNull()

    fun putDisk(context: Context, key: String, bitmap: Bitmap) {
        runCatching {
            val target = file(context, key)
            target.parentFile?.mkdirs()
            FileOutputStream(target).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 82, it) }
            val directory = target.parentFile ?: return
            val files = directory.listFiles()?.sortedBy { it.lastModified() }.orEmpty()
            var bytes = files.sumOf { it.length() }
            for (old in files) {
                if (bytes <= MAX_DISK_BYTES) break
                val oldSize = old.length()
                if (old != target && old.delete()) bytes -= oldSize
            }
        }
    }
}


@Composable
private fun TrimGestureHandle(
    modifier: Modifier, clip: TimelineClip, isLeft: Boolean, pixelsPerSecond: Float,
    onTrim: (String, Boolean, Long, Int) -> Unit, onSeek: (Long, Boolean) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var active by remember(clip.id, isLeft) { mutableStateOf(false) }
    var totalDeltaMs by remember(clip.id, isLeft) { mutableLongStateOf(0L) }
    val scale by animateFloatAsState(if (active) 1.1f else 1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "trimHandleScale")
    val edgeTime = if (isLeft) clip.startMs else clip.endOnTimelineMs
    val newDuration = (clip.durationMs - if (isLeft) totalDeltaMs else -totalDeltaMs).coerceAtLeast(0L)
    Box(
        modifier.width(44.dp).fillMaxHeight().pointerInput(clip.id, isLeft, pixelsPerSecond) {
            var lastHaptic = 0L
            detectDragGestures(
                onDragStart = {
                    totalDeltaMs = 0L
                    active = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTrim(clip.id, isLeft, 0L, 0)
                    onSeek(edgeTime, false)
                },
                onDragEnd = {
                    onTrim(clip.id, isLeft, 0L, 2)
                    onSeek((edgeTime + totalDeltaMs).coerceAtLeast(0L), true)
                    active = false
                },
                onDragCancel = { onTrim(clip.id, isLeft, 0L, 2); active = false },
                onDrag = { change, amount ->
                    change.consume()
                    val deltaMs = (amount.x / (pixelsPerSecond / 1000f)).roundToInt().toLong()
                    if (deltaMs != 0L) {
                        totalDeltaMs += deltaMs
                        onTrim(clip.id, isLeft, deltaMs, 1)
                        onSeek((edgeTime + totalDeltaMs).coerceAtLeast(0L), false)
                        if (kotlin.math.abs(totalDeltaMs - lastHaptic) >= 100L) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            lastHaptic = totalDeltaMs
                        }
                    }
                }
            )
        },
        contentAlignment = if (isLeft) Alignment.CenterStart else Alignment.CenterEnd
    ) {
        Box(
            Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
                .padding(horizontal = 3.dp).width(14.dp).fillMaxHeight(.94f)
                .shadow(if (active) 9.dp else 3.dp, RoundedCornerShape(8.dp))
                .background(Accent, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                repeat(3) { Box(Modifier.width(2.dp).height(5.dp).background(Color.White, RoundedCornerShape(2.dp))) }
            }
        }
        if (active) {
            Box(Modifier.align(if (isLeft) Alignment.TopStart else Alignment.TopEnd).offset(y = (-28).dp)
                .background(Color(0xE91B1B20), RoundedCornerShape(8.dp))
                .border(1.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp)) {
                ZelvoText(formatTrimTime((edgeTime + totalDeltaMs).coerceAtLeast(0L)) + "  ·  " + String.format("%.1fs", newDuration / 1000f), Color.White, 9, FontWeight.SemiBold)
            }
        }
    }
}

private fun formatTrimTime(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    return "%02d:%02d.%d".format(safe / 60000L, (safe / 1000L) % 60L, (safe % 1000L) / 100L)
}
@Composable
private fun TimelineVideoThumbnail(uri: String, timeUs: Long, isPhoto: Boolean, modifier: Modifier, context: Context) {
    val bitmap by produceState<Bitmap?>(null, uri, timeUs, isPhoto) {
        value = withContext(Dispatchers.IO) {
            val key = "$uri|$timeUs|$isPhoto"
            TimelineThumbCache.get(key) ?: TimelineThumbCache.getDisk(context, key)?.also { TimelineThumbCache.put(key, it) } ?: runCatching {
                val decoded = if (isPhoto) {
                    context.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it) }
                } else {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, Uri.parse(uri))
                        retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } finally { runCatching { retriever.release() } }
                }
                decoded?.let { source ->
                    val width = 144
                    val height = (source.height * width.toFloat() / source.width.coerceAtLeast(1)).toInt().coerceAtLeast(1)
                    val small = Bitmap.createScaledBitmap(source, width, height, true)
                    if (small !== source) source.recycle()
                    TimelineThumbCache.put(key, small)
                    TimelineThumbCache.putDisk(context, key, small)
                    small
                }
            }.getOrNull()
        }
    }
    if (bitmap != null) Image(bitmap!!.asImageBitmap(), null, modifier = modifier)
    else Box(modifier.background(SurfaceSoft))
}

private fun formatTimelineTime(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000L
    return "%02d:%02d".format(totalSeconds / 60L, totalSeconds % 60L)
}