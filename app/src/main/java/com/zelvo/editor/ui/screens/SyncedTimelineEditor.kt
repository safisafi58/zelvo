package com.zelvo.editor.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.geometry.Offset
import com.zelvo.editor.data.model.TimelineClip
import com.zelvo.editor.data.model.TrackKind
import com.zelvo.editor.ui.components.ZelvoText
import com.zelvo.editor.ui.components.ZelvoIcon
import com.zelvo.editor.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.snapshotFlow
import kotlin.math.roundToInt

@Composable
fun SyncedTimelineEditor(
    clips: List<TimelineClip>, selectedId: String?, playheadMs: Long,
    timelineState: TimelineState, isPlaying: Boolean,
    onSelect: (String) -> Unit, onAdd: () -> Unit,
    onSeek: (Long, Boolean) -> Unit, onDragStart: () -> Unit, onDragEnd: () -> Unit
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
    val texts = clips.filter { it.kind == TrackKind.TEXT }.sortedBy { it.startMs }
    val stickers = clips.filter { it.kind == TrackKind.STICKER }.sortedBy { it.startMs }
    val contentWidthPx = (duration * scale).roundToInt().coerceAtLeast(viewportPx)
    val contentWidth = with(density) { contentWidthPx.toDp() }

    LaunchedEffect(playheadMs, isPlaying, viewportPx, contentWidthPx) {
        if (isPlaying && !dragging) scroll.scrollTo((playheadMs * scale).roundToInt().coerceIn(0, scroll.maxValue))
    }
    LaunchedEffect(scroll, dragging, scale) {
        if (dragging) snapshotFlow { scroll.value }.collect { value ->
            onSeek((value / scale).toLong().coerceIn(0L, duration), false)
        }
    }

    Column(Modifier.fillMaxWidth().background(Color(0xFF121214)).padding(vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            ZelvoText("TIMELINE", TextMuted, 9, FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            ZelvoText(formatTimelineTime(playheadMs) + " / " + formatTimelineTime(duration), Accent, 10, FontWeight.Bold)
        }
        Box(Modifier.fillMaxWidth().height(134.dp).onSizeChanged { viewportPx = it.width }
            .pointerInput(duration, scale) {
                detectTransformGestures { centroid, _, zoom, _ ->
                    val oldScale = timelineState.pixelsPerSecond
                    val timeAtCentroid = (scroll.value + centroid.x - size.width / 2f) / (oldScale / 1000f)
                    val newScale = (oldScale * zoom).coerceIn(10f, 500f)
                    timelineState.pixelsPerSecond = newScale
                    val target = (timeAtCentroid * newScale / 1000f - centroid.x + size.width / 2f).roundToInt()
                    scope.launch { scroll.scrollTo(target.coerceIn(0, scroll.maxValue)) }
                }
            }
            .pointerInput(duration, scale, isPlaying) {
                detectDragGestures(
                    onDragStart = { dragging = true; timelineState.isUserSeeking = true; onDragStart() },
                    onDragEnd = { dragging = false; timelineState.isUserSeeking = false; onSeek((scroll.value / scale).toLong().coerceIn(0L, duration), true); onDragEnd() },
                    onDragCancel = { dragging = false; timelineState.isUserSeeking = false; onDragEnd() }
                ) { change, drag ->
                    change.consume()
                    scope.launch { scroll.scrollBy(-drag.x) }
                    onSeek(((scroll.value - drag.x) / scale).toLong().coerceIn(0L, duration), false)
                }
            }
        ) {
            Row(Modifier.fillMaxSize().horizontalScroll(scroll, enabled = !dragging && !isPlaying)) {
                Spacer(Modifier.width(with(density) { (viewportPx / 2f).toDp() }))
                Column(Modifier.width(contentWidth)) {
                    TimelineRulerCanvas(duration, timelineState.pixelsPerSecond, Modifier.fillMaxWidth().height(24.dp))
                    TimelineLaneRow("VIDEO", video, selectedId, TrackVideo, timelineState.pixelsPerSecond, 48.dp, onSelect)
                    TimelineLaneRow("TEXT", texts, selectedId, TrackText, timelineState.pixelsPerSecond, 22.dp, onSelect)
                    TimelineLaneRow("STICKERS", stickers, selectedId, TrackSticker, timelineState.pixelsPerSecond, 22.dp, onSelect)
                    TimelineLaneRow("AUDIO", audio, selectedId, TrackMusic, timelineState.pixelsPerSecond, 25.dp, onSelect)
                }
                Spacer(Modifier.width(with(density) { (viewportPx / 2f).toDp() }))
            }
            Box(Modifier.align(Alignment.Center).width(2.dp).fillMaxHeight().background(Color.White))
            Box(Modifier.align(Alignment.BottomEnd).padding(5.dp).size(28.dp).clip(RoundedCornerShape(20.dp)).background(SurfaceRaised).clickable(onClick = onAdd), contentAlignment = Alignment.Center) {
                ZelvoIcon("plus", tint = Accent, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun TimelineRulerCanvas(durationMs: Long, pixelsPerSecond: Float, modifier: Modifier) {
    Canvas(modifier) {
        val last = (durationMs / 1000L).toInt() + 1
        for (second in 0..last) {
            val x = second * pixelsPerSecond
            if (x > size.width) break
            val major = second % 5 == 0
            drawLine(if (major) Color.LightGray else Color.DarkGray, Offset(x, 0f), Offset(x, if (major) size.height * .78f else size.height * .35f), if (major) 1.5f else 1f)
            if (major) drawContext.canvas.nativeCanvas.drawText("%02d:%02d".format(second / 60, second % 60), x + 3f, size.height - 2f, android.graphics.Paint().apply { color = android.graphics.Color.LTGRAY; textSize = 9f; isAntiAlias = true })
        }
    }
}

@Composable
private fun TimelineLaneRow(label: String, items: List<TimelineClip>, selectedId: String?, tint: Color, pixelsPerSecond: Float, height: androidx.compose.ui.unit.Dp, onSelect: (String) -> Unit) {
    val density = LocalDensity.current
    Box(Modifier.fillMaxWidth().height(height).padding(vertical = 1.dp)) {
        items.forEach { clip ->
            val x = with(density) { (clip.startMs * pixelsPerSecond / 1000f).toDp() }
            val w = with(density) { (clip.durationMs * pixelsPerSecond / 1000f).coerceAtLeast(18f).toDp() }
            val selected = clip.id == selectedId
            Box(Modifier.offset(x = x).width(w).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(tint.copy(alpha = .72f)).border(if (selected) 2.dp else 1.dp, if (selected) Accent else tint, RoundedCornerShape(4.dp)).clickable { onSelect(clip.id) }, contentAlignment = Alignment.CenterStart) {
                val title = if (clip.text.isNotBlank()) clip.text else label
                ZelvoText(title, Color.White, 7, FontWeight.Medium, Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

private fun formatTimelineTime(ms: Long): String {
    val totalSeconds = ms.coerceAtLeast(0L) / 1000L
    return "%02d:%02d".format(totalSeconds / 60L, totalSeconds % 60L)
}