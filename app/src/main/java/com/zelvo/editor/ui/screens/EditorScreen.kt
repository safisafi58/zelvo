package com.zelvo.editor.ui.screens

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.media.MediaMetadataRetriever
import android.util.LruCache
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.zelvo.editor.data.model.TimelineClip
import com.zelvo.editor.data.model.EditorProject
import com.zelvo.editor.data.model.CanvasPresets
import com.zelvo.editor.data.model.TrackKind
import com.zelvo.editor.data.model.MIN_CLIP_DURATION_MS
import com.zelvo.editor.media.MediaEngine
import com.zelvo.editor.media.FilterPresets
import com.zelvo.editor.media.VideoFilterPreset
import com.zelvo.editor.ui.components.*
import com.zelvo.editor.ui.theme.*
import com.zelvo.editor.ui.viewmodel.EditorUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import androidx.compose.runtime.withFrameNanos
import androidx.media3.exoplayer.SeekParameters
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.roundToLong

private data class EditorTool(val title: String, val icon: String)

@OptIn(UnstableApi::class)
@Composable
fun EditorScreen(
    state: EditorUiState,
    onBack: () -> Unit,
    onImportMedia: () -> Unit,
    onImportAudio: () -> Unit,
    onAction: (String, String?) -> Unit
) {
    val context = LocalContext.current
    val player = remember { MediaEngine.createPlayer(context) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recordingFile by remember { mutableStateOf<File?>(null) }
    var recording by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var currentPosition by remember { mutableLongStateOf(state.project.playheadMs) }
    val timelineState = remember { TimelineState() }
    val toolbarListState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val canvasOriginalProject = remember(activeTool, state.project.id) { state.project }
    var timelineWasPlaying by remember { mutableStateOf(false) }
    var activeTool by remember { mutableStateOf<String?>(null) }
    var selectedTransitionFrom by remember { mutableStateOf<String?>(null) }
    var selectedTransitionTo by remember { mutableStateOf<String?>(null) }
    var transitionName by remember { mutableStateOf("None") }
    var transitionDuration by remember { mutableFloatStateOf(500f) }
    var transitionOriginalName by remember { mutableStateOf("None") }
    var transitionOriginalDuration by remember { mutableFloatStateOf(500f) }
    var transitionMaxDuration by remember { mutableFloatStateOf(2000f) }
    var trimLeftId by remember { mutableStateOf<String?>(null) }
    var trimRightId by remember { mutableStateOf<String?>(null) }
    var trimCutPosition by remember { mutableLongStateOf(0L) }
    var trimOriginalStart by remember { mutableLongStateOf(0L) }
    var trimRipple by remember { mutableStateOf(true) }
    var undoSnackbar by remember { mutableStateOf<String?>(null) }
    var exportSheet by remember { mutableStateOf(false) }
    var exporting by remember { mutableStateOf(false) }
    var exportProgress by remember { mutableIntStateOf(0) }
    var exportedUri by remember { mutableStateOf<Uri?>(null) }
    var exportResolution by remember { mutableStateOf("1080p") }
    var exportFps by remember { mutableStateOf("30") }
    var exportQuality by remember { mutableFloatStateOf(.82f) }
    var textValue by remember { mutableStateOf("Your text") }
    var previewFilterName by remember { mutableStateOf("None") }
    var previewFilterIntensity by remember { mutableFloatStateOf(100f) }

    // The frame under the playhead always wins; selection is only a fallback outside clip ranges.
    val previewVideoClip = state.project.clips
        .filter { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }
        .sortedBy { it.startMs }
        .firstOrNull { currentPosition >= it.startMs && currentPosition < it.endOnTimelineMs }
        ?: state.project.clips.filter { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }
            .filter { it.startMs <= currentPosition }.maxByOrNull { it.startMs }
        ?: state.project.clips.firstOrNull { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }
    val previewSourceTimeMs = previewVideoClip?.let { (it.trimStartMs + ((currentPosition - it.startMs).coerceAtLeast(0L) * it.speed).roundToLong()).coerceIn(it.trimStartMs, it.trimEndMs) } ?: 0L

    LaunchedEffect(previewVideoClip?.id, previewVideoClip?.filterName, previewVideoClip?.filterIntensity, activeTool, previewFilterName, previewFilterIntensity) {
        val name = if (activeTool == "Filter") previewFilterName else previewVideoClip?.filterName ?: "None"
        val intensity = if (activeTool == "Filter") previewFilterIntensity else previewVideoClip?.filterIntensity ?: 100f
        runCatching { player.setVideoEffects(FilterPresets.effects(name, intensity)) }
    }

    val splitTarget = state.project.clips.firstOrNull { it.id == state.selectedClipId }
        ?: state.project.clips.firstOrNull {
            (it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO) &&
                currentPosition >= it.startMs && currentPosition < it.endOnTimelineMs
        }
    val splitOffsetMs = splitTarget?.let { currentPosition - it.startMs } ?: 0L
    val splitEnabled = splitTarget != null &&
        splitOffsetMs >= MIN_CLIP_DURATION_MS && splitTarget.durationMs - splitOffsetMs >= MIN_CLIP_DURATION_MS

    val tools = listOf(
        EditorTool("Trim","trim"), EditorTool("Split","split"), EditorTool("Speed","speed"),
        EditorTool("Volume","volume"), EditorTool("Music","music"), EditorTool("Text","text"),
        EditorTool("Sticker","sticker"), EditorTool("Filter","filter"), EditorTool("Adjust","adjust"),
        EditorTool("Transition","transition"), EditorTool("Canvas","grid"), EditorTool("Rotate","rotate"),
        EditorTool("Crop","crop"), EditorTool("Flip","flip"), EditorTool("Reverse","reverse"),
        EditorTool("Duplicate","duplicate"), EditorTool("Delete","delete"), EditorTool("Voice-over","mic")
    )

    LaunchedEffect(activeTool) {
        val selectedIndex = tools.indexOfFirst { it.title == activeTool }
        if (selectedIndex >= 0) toolbarListState.animateScrollToItem(selectedIndex)
    }

    val playableUris = remember(state.project.clips) {
        state.project.clips.filter { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }
            .sortedBy { it.startMs }.map { it.uri }
    }
    LaunchedEffect(playableUris) {
        if (playableUris.isNotEmpty()) {
            MediaEngine.setPlaylist(player, playableUris)
            player.setSeekParameters(SeekParameters.EXACT)
            val items = state.project.clips.filter { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }.sortedBy { it.startMs }
            val index = items.indexOfLast { it.startMs <= currentPosition }.coerceAtLeast(0)
            items.getOrNull(index)?.let { clip ->
                player.setPlaybackSpeed(clip.speed.coerceIn(.25f, 4f))
                val sourcePosition = (clip.trimStartMs + ((currentPosition - clip.startMs).coerceAtLeast(0L) * clip.speed).roundToLong())
                    .coerceIn(clip.trimStartMs, clip.trimEndMs)
                player.seekTo(index, sourcePosition)
            }
        } else player.clearMediaItems()
    }
    DisposableEffect(player, state.project.clips) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    playing = false
                    currentPosition = 0L
                    timelineState.positionMs = 0L
                    onAction("playhead", "0")
                }
            }
            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                val items = state.project.clips.filter { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }.sortedBy { it.startMs }
                items.getOrNull(player.currentMediaItemIndex)?.let { player.setPlaybackSpeed(it.speed.coerceIn(.25f, 4f)) }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            runCatching { recorder?.stop() }
            recorder?.release()
            player.release()
        }
    }
    LaunchedEffect(playing, player, playableUris) {
        while (playing) {
            withFrameNanos {
                val items = state.project.clips.filter { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }.sortedBy { it.startMs }
                val active = items.getOrNull(player.currentMediaItemIndex)
                val position = if (active != null) active.startMs + ((player.currentPosition - active.trimStartMs).coerceAtLeast(0L) / active.speed.coerceAtLeast(.25f)).roundToLong() else player.currentPosition.coerceAtLeast(0L)
                currentPosition = position
                timelineState.positionMs = position
                onAction("playhead", position.toString())
            }
        }
    }
    LaunchedEffect(state.project.playheadMs, playing) {
        if (!playing) {
            currentPosition = state.project.playheadMs
            timelineState.positionMs = state.project.playheadMs
        }
    }
    LaunchedEffect(state.project.copy(playheadMs = 0L)) {
        delay(500)
        onAction("save", null)
    }

    val exportSelected: () -> Unit = {
        val clip = state.project.clips.firstOrNull { it.id == state.selectedClipId && it.kind == TrackKind.VIDEO }
            ?: state.project.clips.firstOrNull { it.kind == TrackKind.VIDEO }
        if (clip == null) {
            Toast.makeText(context, "Import a video before exporting.", Toast.LENGTH_SHORT).show()
        } else {
            exporting = true
            exportProgress = 0
            MediaEngine.exportClip(
                context, clip.uri, state.project, exportResolution,
                filterName = clip.filterName, filterIntensity = clip.filterIntensity,
                trimStartMs = clip.trimStartMs, trimEndMs = clip.trimEndMs,
                onProgress = { exportProgress = it },
                onComplete = { file ->
                    exportedUri = saveExportToGallery(context, file)
                    exporting = false
                    exportProgress = 100
                },
                onFailure = { error ->
                    exporting = false
                    Toast.makeText(context, error.message ?: "Export failed", Toast.LENGTH_LONG).show()
                }
            )
        }
    }
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) exportSelected()
        else Toast.makeText(context, "Storage permission is required on this Android version.", Toast.LENGTH_LONG).show()
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val voiceDirectory = File(context.filesDir, "voiceovers").apply { mkdirs() }
            val file = File(voiceDirectory, "voiceover-${System.currentTimeMillis()}.m4a")
            runCatching {
                recorder = MediaRecorder().apply {
                    setAudioSource(MediaRecorder.AudioSource.MIC)
                    setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                    setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                    setAudioSamplingRate(44100)
                    setAudioEncodingBitRate(128000)
                    setOutputFile(file.absolutePath)
                    prepare()
                    start()
                }
                recordingFile = file
                recording = true
            }.onFailure { Toast.makeText(context, it.message ?: "Could not start recording", Toast.LENGTH_SHORT).show() }
        }
    }

    Box(Modifier.fillMaxSize().background(Canvas).statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            EditorTopBar(
                ratio = exportResolution,
                onBack = onBack,
                onExport = { exportSheet = true }
            )
            PreviewStage(
                project = state.project,
                hasMedia = playableUris.isNotEmpty(),
                onTransform = { zoom, x, y -> onAction("canvasTransform", "$zoom,$x,$y") },
                onReset = { onAction("canvasReset", null) },
                playerView = {
                    AndroidView(
                        factory = { PlayerView(it).apply { this.player = player; useController = false } },
                        update = { view ->
                            view.resizeMode = when (state.project.fitMode) {
                                "FILL" -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                "STRETCH" -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FILL
                                else -> androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            )
            PlaybackControls(
                current = currentPosition,
                total = state.project.clips.filter { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }.sumOf { it.durationMs },
                playing = playing,
                canUndo = state.undoAvailable,
                canRedo = state.redoAvailable,
                onPlay = { if (player.isPlaying) player.pause() else { if (player.playbackState == Player.STATE_ENDED) player.seekTo(0, 0L); player.play() } },
                onUndo = { onAction("undo", null) },
                onRedo = { onAction("redo", null) },
                onFullscreen = { activeTool = "Fullscreen" }
            )
            SyncedTimelineEditor(
                clips = state.project.clips,
                selectedId = state.selectedClipId,
                playheadMs = currentPosition,
                timelineState = timelineState,
                isPlaying = playing,
                onSelect = { onAction("select", it) },
                onAdd = onImportMedia,
                onDragStart = { timelineWasPlaying = player.isPlaying; if (timelineWasPlaying) player.pause() },
                onDragEnd = { if (timelineWasPlaying) player.play() },
                onSeek = { timeMs, released ->
                    val items = state.project.clips.filter { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }.sortedBy { it.startMs }
                    val index = items.indexOfLast { it.startMs <= timeMs }.coerceAtLeast(0)
                    val clip = items.getOrNull(index)
                    if (clip != null) {
                        player.setSeekParameters(if (released) SeekParameters.EXACT else SeekParameters.CLOSEST_SYNC)
                        val sourcePosition = (clip.trimStartMs + ((timeMs - clip.startMs).coerceAtLeast(0L) * clip.speed).roundToLong())
                            .coerceIn(clip.trimStartMs, clip.trimEndMs)
                        player.seekTo(index, sourcePosition)
                        timelineState.positionMs = timeMs
                        if (released) {
                            currentPosition = timeMs
                            onAction("playhead", timeMs.toString())
                        }
                    }
                },
                onTrim = { clipId, isLeft, deltaMs, phase ->
                    when (phase) {
                        0 -> {
                            timelineWasPlaying = player.isPlaying
                            if (timelineWasPlaying) player.pause()
                            onAction("trimGestureStart", clipId)
                        }
                        1 -> onAction("trimGestureDelta", clipId + "|" + (if (isLeft) "left" else "right") + "|" + deltaMs)
                        2 -> {
                            onAction("trimGestureEnd", clipId)
                            if (timelineWasPlaying) player.play()
                            timelineWasPlaying = false
                        }
                    }
                },
                onMove = { clipId, targetMs -> onAction("moveClip", clipId + "|" + targetMs) },
                transitions = state.project.transitions,
                onJunction = { fromId, toId ->
                    selectedTransitionFrom = fromId
                    selectedTransitionTo = toId
                    val existing = state.project.transitions.firstOrNull { it.fromClipId == fromId && it.toClipId == toId }
                    val left = state.project.clips.firstOrNull { it.id == fromId }
                    val right = state.project.clips.firstOrNull { it.id == toId }
                    val maxDuration = minOf(2000L, minOf(left?.durationMs ?: 200L, right?.durationMs ?: 200L) / 2L).coerceAtLeast(100L)
                    transitionMaxDuration = maxDuration.toFloat()
                    transitionName = existing?.name ?: "None"
                    transitionDuration = (existing?.durationMs?.toFloat() ?: 500f).coerceAtMost(maxDuration.toFloat()).coerceAtLeast(100f)
                    transitionOriginalName = existing?.name ?: "None"
                    transitionOriginalDuration = transitionDuration
                    activeTool = "Transition"
                }
            )
            Spacer(Modifier.weight(1f))
            AnimatedVisibility(
                visible = activeTool == null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                LazyRow(
                    state = toolbarListState,
                    modifier = Modifier.fillMaxWidth().background(Surface).padding(vertical = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    items(tools, key = { it.title }) { tool ->
                        IconLabel(
                            tool.icon,
                            tool.title,
                            selected = activeTool == tool.title,
                            enabled = tool.title != "Split" || splitEnabled
                        ) {
                            if (tool.title == "Split") {
                                val target = splitTarget
                                if (target != null && splitEnabled) {
                                    val rightId = UUID.randomUUID().toString()
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onAction("splitAtPlayhead", target.id + "|" + rightId + "|" + currentPosition)
                                    timelineState.positionMs = currentPosition
                                    onAction("playhead", currentPosition.toString())
                                }
                            } else if (tool.title == "Trim") {
                                val target = state.project.clips.firstOrNull {
                                    it.id == state.selectedClipId && (it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO)
                                } ?: state.project.clips.firstOrNull {
                                    (it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO) &&
                                        currentPosition > it.startMs && currentPosition < it.endOnTimelineMs
                                }
                                if (target == null ||
                                    currentPosition - target.startMs < MIN_CLIP_DURATION_MS ||
                                    target.endOnTimelineMs - currentPosition < MIN_CLIP_DURATION_MS
                                ) {
                                    Toast.makeText(context, "Move the playhead inside a clip", Toast.LENGTH_SHORT).show()
                                } else {
                                    val rightId = UUID.randomUUID().toString()
                                    trimLeftId = target.id
                                    trimRightId = rightId
                                    trimCutPosition = currentPosition
                                    trimOriginalStart = target.startMs
                                    trimRipple = true
                                    onAction("trimAtPlayhead", target.id + "|" + rightId + "|" + currentPosition)
                                    activeTool = "Trim"
                                }
                            } else if (tool.title == "Music") onImportAudio()
                            else if (tool.title == "Voice-over") {
                                if (recording) {
                                    runCatching { recorder?.stop() }
                                    recorder?.release(); recorder = null; recording = false
                                    recordingFile?.let { onAction("audioUri", Uri.fromFile(it).toString()) }
                                    recordingFile = null
                                } else micPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                            } else {
                                if (tool.title == "Filter") {
                                    previewFilterName = previewVideoClip?.filterName ?: "None"
                                    previewFilterIntensity = previewVideoClip?.filterIntensity ?: 100f
                                }
                                activeTool = tool.title
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(
                visible = activeTool != null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut()
            ) {
                activeTool?.let { toolName ->
                    if (toolName == "Transition") {
                        TransitionPanel(
                            selectedName = transitionName,
                            durationMs = transitionDuration,
                            maxDurationMs = transitionMaxDuration,
                            onSelect = { name ->
                                transitionName = name
                                val from = selectedTransitionFrom
                                val to = selectedTransitionTo
                                if (from != null && to != null) onAction(if (name == "None") "removeJunctionTransition" else "setJunctionTransition", from + "|" + to + "|" + name + "|" + transitionDuration.toLong())
                            },
                            onDurationChange = { duration ->
                                val left = state.project.clips.firstOrNull { it.id == selectedTransitionFrom }
                                val right = state.project.clips.firstOrNull { it.id == selectedTransitionTo }
                                val maximum = minOf(2000L, minOf(left?.durationMs ?: 200L, right?.durationMs ?: 200L) / 2L).coerceAtLeast(100L)
                                transitionDuration = duration.coerceIn(100f, maximum.toFloat())
                            },
                            onApplyAll = { onAction("applyAllTransitions", transitionName + "|" + transitionDuration.toLong()) },
                            onCancel = {
                                val from = selectedTransitionFrom
                                val to = selectedTransitionTo
                                if (from != null && to != null && transitionName != transitionOriginalName) {
                                    onAction(if (transitionOriginalName == "None") "removeJunctionTransition" else "setJunctionTransition",
                                        from + "|" + to + "|" + transitionOriginalName + "|" + transitionOriginalDuration.toLong())
                                }
                                activeTool = null
                            },
                            onConfirm = {
                                val from = selectedTransitionFrom
                                val to = selectedTransitionTo
                                if (from != null && to != null && transitionDuration.toLong() != transitionOriginalDuration.toLong()) {
                                    onAction(if (transitionName == "None") "removeJunctionTransition" else "setJunctionTransition",
                                        from + "|" + to + "|" + transitionName + "|" + transitionDuration.toLong())
                                }
                                activeTool = null
                            }
                        )
                    } else {
                    ToolPanel(
                        title = toolName,
                        textValue = textValue,
                        onTextChange = { textValue = it },
                        onCancel = {
                            if (toolName == "Canvas") {
                                onAction("aspect", canvasOriginalProject.aspectRatio)
                                onAction("fitMode", canvasOriginalProject.fitMode)
                                onAction("backgroundMode", canvasOriginalProject.backgroundMode)
                                onAction("backgroundColor", canvasOriginalProject.backgroundColor.toString())
                                onAction("canvasTransform", "1.0,0.0,0.0")
                            }
                            if (toolName == "Trim" && trimLeftId != null) {
                                onAction("undo", null)
                                onAction("select", trimLeftId)
                                currentPosition = trimCutPosition
                                timelineState.positionMs = trimCutPosition
                                onAction("playhead", trimCutPosition.toString())
                                trimLeftId = null
                                trimRightId = null
                            }
                            if (toolName == "Filter") {
                                previewFilterName = previewVideoClip?.filterName ?: "None"
                                previewFilterIntensity = previewVideoClip?.filterIntensity ?: 100f
                            }
                            activeTool = null
                        },
                        trimLeftId = trimLeftId,
                        trimRightId = trimRightId,
                        ripple = trimRipple,
                        onRippleChange = { trimRipple = it },
                        previewClip = previewVideoClip,
                        previewFrameTimeMs = previewSourceTimeMs,
                        initialFilter = previewVideoClip?.filterName ?: "None",
                        initialFilterIntensity = previewVideoClip?.filterIntensity ?: 100f,
                        onFilterPreview = { name, intensity -> previewFilterName = name; previewFilterIntensity = intensity },
                        initialCanvasRatio = state.project.aspectRatio,
                        initialCanvasFit = state.project.fitMode,
                        initialCanvasBackground = state.project.backgroundMode,
                        onApply = { action, value ->
                            if (action == "trimDeleteLeft" || action == "trimDeleteRight") {
                                val leftClip = state.project.clips.firstOrNull { it.id == trimLeftId }
                                val rightClip = state.project.clips.firstOrNull { it.id == trimRightId }
                                val remainingDuration = if (action == "trimDeleteLeft") rightClip?.durationMs else leftClip?.durationMs
                                if (remainingDuration == null || remainingDuration < MIN_CLIP_DURATION_MS) return@ToolPanel
                                onAction(action, (trimLeftId ?: "") + "|" + (trimRightId ?: "") + "|" + trimRipple)
                                val newPlayhead = if (action == "trimDeleteLeft" && trimRipple) trimOriginalStart else trimCutPosition
                                currentPosition = newPlayhead
                                timelineState.positionMs = newPlayhead
                                onAction("playhead", newPlayhead.toString())
                                undoSnackbar = if (action == "trimDeleteLeft") "Deleted left side" else "Deleted right side"
                                trimLeftId = null
                                trimRightId = null
                                activeTool = null
                            } else if (action == "trimKeepBoth") {
                                trimLeftId = null
                                trimRightId = null
                                activeTool = null
                            } else if (action == "canvasApplyAll") {
                                val parts = value.orEmpty().split("|")
                                onAction("aspect", parts.getOrElse(0) { state.project.aspectRatio })
                                onAction("fitMode", parts.getOrElse(1) { state.project.fitMode })
                                onAction("backgroundMode", parts.getOrElse(2) { state.project.backgroundMode })
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            } else if (action == "canvasZoom") {
                                onAction("canvasZoom", value)
                            } else if (action == "canvasSettings") {
                                val parts = value.orEmpty().split("|")
                                onAction("aspect", parts.getOrElse(0) { "9:16" })
                                onAction("fitMode", parts.getOrElse(1) { "FIT" })
                                onAction("backgroundMode", parts.getOrElse(2) { "BLUR" })
                            } else onAction(action, value)
                            if (action !in listOf("aspect", "fitMode", "backgroundMode", "backgroundColor", "canvasZoom")) activeTool = null
                        }
                    )
                    }
                }
            }
        }

        LaunchedEffect(undoSnackbar) {
            if (undoSnackbar != null) {
                delay(3500)
                undoSnackbar = null
            }
        }
        if (undoSnackbar != null) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp)
                    .background(SurfaceRaised, RoundedCornerShape(12.dp))
                    .border(1.dp, Stroke, RoundedCornerShape(12.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ZelvoText(undoSnackbar ?: "", TextPrimary, 11, FontWeight.Medium)
                Spacer(Modifier.width(18.dp))
                ZelvoText("Undo", Accent, 12, FontWeight.Bold, Modifier.clickable {
                    onAction("undo", null)
                    undoSnackbar = null
                })
            }
        }
        if (exportSheet || exporting || exportedUri != null) {
            ExportOverlay(
                exporting = exporting,
                progress = exportProgress,
                exported = exportedUri != null,
                resolution = exportResolution,
                fps = exportFps,
                quality = exportQuality,
                onResolution = { exportResolution = it },
                onFps = { exportFps = it },
                onQuality = { exportQuality = it },
                onClose = { exportSheet = false; if (!exporting) exportedUri = null },
                onExport = {
                    exportSheet = false
                    if (Build.VERSION.SDK_INT <= 28) storagePermission.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    else exportSelected()
                },
                onShare = { target ->
                    exportedUri?.let { shareVideo(context, it, target) }
                }
            )
        }
    }
}

@Composable
private fun EditorTopBar(ratio: String, onBack: () -> Unit, onExport: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(52.dp).background(Canvas).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RoundIconButton("back", onBack)
        Spacer(Modifier.weight(1f))
        Box(Modifier.background(SurfaceRaised, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp)) {
            ZelvoText(ratio, TextPrimary, 10, FontWeight.Bold)
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.height(36.dp).background(Accent, RoundedCornerShape(10.dp))
                .clickable(onClick = onExport).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ZelvoIcon("export", tint = Color(0xFF15170C), modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(6.dp))
            ZelvoText("Export", Color(0xFF15170C), 12, FontWeight.Bold)
        }
    }
}

@Composable
private fun PreviewStage(
    project: EditorProject,
    hasMedia: Boolean,
    onTransform: (Float, Float, Float) -> Unit,
    onReset: () -> Unit,
    playerView: @Composable () -> Unit
) {
    val targetAspect = project.width.toFloat() / project.height.coerceAtLeast(1)
    val aspect by animateFloatAsState(targetAspect, animationSpec = tween(durationMillis = 250), label = "canvasAspect")
    var zoom by remember(project.id) { mutableFloatStateOf(project.canvasZoom.coerceIn(1f, 5f)) }
    var panX by remember(project.id) { mutableFloatStateOf(project.canvasOffsetX) }
    var panY by remember(project.id) { mutableFloatStateOf(project.canvasOffsetY) }
    LaunchedEffect(project.canvasZoom, project.canvasOffsetX, project.canvasOffsetY) {
        zoom = project.canvasZoom.coerceIn(1f, 5f)
        panX = project.canvasOffsetX
        panY = project.canvasOffsetY
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.fillMaxWidth().heightIn(max = 290.dp), contentAlignment = Alignment.Center) {
            val canvasWidth = minOf(maxWidth, maxHeight * aspect)
            val canvasHeight = canvasWidth / aspect
            val density = LocalDensity.current
            val canvasWidthPx = with(density) { canvasWidth.toPx() }
            val canvasHeightPx = with(density) { canvasHeight.toPx() }
            Box(
                Modifier.width(canvasWidth).height(canvasHeight).clip(RoundedCornerShape(2.dp))
                    .background(when (project.backgroundMode) {
                        "COLOR" -> androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(project.backgroundColor), Color(project.backgroundColor)))
                        "GRADIENT" -> androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(project.gradientStartColor), Color(project.gradientEndColor)))
                        else -> androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color.Black, Color.Black))
                    })
                    .border(1.dp, Color.White.copy(alpha = .72f), RoundedCornerShape(2.dp))
                    .pointerInput(project.id) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            zoom = (zoom * gestureZoom).coerceIn(1f, 5f)
                            panX = (panX + pan.x / size.width.coerceAtLeast(1) * 2f).coerceIn(-1.5f, 1.5f); panY = (panY - pan.y / size.height.coerceAtLeast(1) * 2f).coerceIn(-1.5f, 1.5f)
                            onTransform(zoom, panX, panY)
                        }
                    }
                    .pointerInput(project.id) {
                        detectTapGestures(onDoubleTap = {
                            zoom = 1f; panX = 0f; panY = 0f; onReset()
                        })
                    },
                contentAlignment = Alignment.Center
            ) {
                if (hasMedia) Box(Modifier.fillMaxSize().graphicsLayer {
                    scaleX = zoom; scaleY = zoom; translationX = panX * canvasWidthPx / 2f; translationY = -panY * canvasHeightPx / 2f
                }) { playerView() }
                else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ZelvoIcon("video", Modifier.size(24.dp), TextMuted)
                    Spacer(Modifier.height(8.dp)); ZelvoText("Preview", TextMuted, 12)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            ZelvoText(project.aspectRatio, TextMuted, 9, FontWeight.Medium)
            Spacer(Modifier.width(10.dp))
            ZelvoText(project.fitMode.lowercase().replaceFirstChar { it.uppercase() }, TextMuted, 9)
            Spacer(Modifier.width(12.dp))
            ZelvoText("Reset", Accent, 10, FontWeight.Bold, Modifier.clickable {
                zoom = 1f; panX = 0f; panY = 0f; onReset()
            }.padding(4.dp))
        }
    }
}

@Composable
private fun PlaybackControls(
    current: Long, total: Long, playing: Boolean, canUndo: Boolean, canRedo: Boolean,
    onPlay: () -> Unit, onUndo: () -> Unit, onRedo: () -> Unit, onFullscreen: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().height(58.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ZelvoText(formatTime(current), TextPrimary, 10, FontWeight.SemiBold)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Box(Modifier.size(42.dp).background(Accent, CircleShape).clickable(onClick = onPlay), contentAlignment = Alignment.Center) {
                ZelvoIcon(if (playing) "pause" else "play", tint = Color(0xFF15170C), modifier = Modifier.size(24.dp))
            }
        }
        RoundIconButton("undo", onUndo, if (canUndo) TextPrimary else TextMuted)
        RoundIconButton("redo", onRedo, if (canRedo) TextPrimary else TextMuted)
        RoundIconButton("fullscreen", onFullscreen)
        ZelvoText(formatTime(total), TextMuted, 10, FontWeight.SemiBold)
    }
}

@Composable
private fun TimelineEditor(
    clips: List<TimelineClip>,
    selectedId: String?,
    playhead: Long,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    onTrimStart: () -> Unit,
    onTrimEnd: () -> Unit
) {
    val scroll = rememberScrollState()
    val context = LocalContext.current
    val videoClips = clips.filter { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }.sortedBy { it.startMs }
    val music = clips.filter { it.kind == TrackKind.AUDIO }
    val texts = clips.filter { it.kind == TrackKind.TEXT }
    val stickers = clips.filter { it.kind == TrackKind.STICKER }
    Column(Modifier.fillMaxWidth().background(Color(0xFF121214)).padding(top = 7.dp, bottom = 7.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            ZelvoText("TIMELINE", TextMuted, 9, FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            ZelvoText(formatTime(playhead), Accent, 10, FontWeight.Bold)
        }
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 5.dp, bottom = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            (0..5).forEach { ZelvoText("${it * 5}s", TextMuted, 8) }
        }
        Box(Modifier.fillMaxWidth().height(82.dp)) {
            Row(
                Modifier.fillMaxSize().horizontalScroll(scroll).padding(horizontal = 0.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.width( (context.resources.displayMetrics.widthPixels / context.resources.displayMetrics.density / 2f).dp ))
                videoClips.forEach { clip ->
                    val width = (clip.durationMs / 90L).toInt().coerceIn(94, 260).dp
                    val selected = clip.id == selectedId
                    Box(
                        Modifier.width(width).height(66.dp).padding(horizontal = 2.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(SurfaceRaised)
                            .border(if (selected) 2.dp else 1.dp, if (selected) Accent else Stroke, RoundedCornerShape(8.dp))
                            .clickable { onSelect(clip.id) }
                    ) {
                        Row(Modifier.fillMaxSize()) {
                            val frameCount = (width.value / 48).toInt().coerceIn(2, 5)
                            repeat(frameCount) { frameIndex ->
                                val frameTimeUs = (clip.trimStartMs + clip.durationMs * frameIndex / frameCount) * 1000L
                                ClipThumbnail(clip.uri, frameTimeUs, Modifier.weight(1f).fillMaxHeight(), context)
                            }
                        }
                        if (selected) {
                            var leftDrag by remember(clip.id) { mutableFloatStateOf(0f) }
                            var rightDrag by remember(clip.id) { mutableFloatStateOf(0f) }
                            Box(
                                Modifier.align(Alignment.CenterStart).width(9.dp).fillMaxHeight()
                                    .background(Accent, RoundedCornerShape(3.dp))
                                    .pointerInput(clip.id) {
                                        detectDragGestures(onDragEnd = {
                                            repeat((kotlin.math.abs(leftDrag) / 8f).toInt().coerceIn(1, 20)) { onTrimStart() }
                                            leftDrag = 0f
                                        }) { change, drag -> change.consume(); leftDrag += drag.x }
                                    }
                            )
                            Box(
                                Modifier.align(Alignment.CenterEnd).width(9.dp).fillMaxHeight()
                                    .background(Accent, RoundedCornerShape(3.dp))
                                    .pointerInput(clip.id) {
                                        detectDragGestures(onDragEnd = {
                                            repeat((kotlin.math.abs(rightDrag) / 8f).toInt().coerceIn(1, 20)) { onTrimEnd() }
                                            rightDrag = 0f
                                        }) { change, drag -> change.consume(); rightDrag += drag.x }
                                    }
                            )
                        }
                        ZelvoText(if (clip.kind == TrackKind.PHOTO) "PHOTO" else "VIDEO", Color.White, 7, FontWeight.Bold,
                            Modifier.align(Alignment.BottomStart).padding(4.dp))
                    }
                }
                Box(
                    Modifier.padding(start = 4.dp).size(34.dp).background(SurfaceRaised, CircleShape)
                        .clickable(onClick = onAdd),
                    contentAlignment = Alignment.Center
                ) { ZelvoIcon("plus", tint = Accent, modifier = Modifier.size(24.dp)) }
                Spacer(Modifier.width((context.resources.displayMetrics.widthPixels / context.resources.displayMetrics.density / 2f).dp))
            }
            Box(Modifier.align(Alignment.Center).width(2.dp).fillMaxHeight().background(Color.White))
        }
        TrackLane("Music", TrackMusic, music.size, "music")
        TrackLane("Text", TrackText, texts.size, "text")
        TrackLane("Stickers", TrackSticker, stickers.size, "sticker")
    }
}

@Composable
private fun ClipThumbnail(uri: String, timeUs: Long, modifier: Modifier, context: Context) {
    val bitmap by produceState<Bitmap?>(initialValue = null, uri, timeUs) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(context, Uri.parse(uri))
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } finally {
                    runCatching { retriever.release() }
                }
            }.getOrNull()
        }
    }
    val frameBitmap = bitmap
    if (frameBitmap != null) {
        Image(frameBitmap.asImageBitmap(), null, modifier = modifier)
    } else {
        Box(modifier.background(SurfaceSoft), contentAlignment = Alignment.Center) {
            ZelvoIcon("photo", tint = TextMuted, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun TrackLane(label: String, tint: Color, count: Int, icon: String) {
    Row(
        Modifier.fillMaxWidth().height(23.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ZelvoText(label, TextMuted, 8, FontWeight.SemiBold, Modifier.width(52.dp))
        Box(Modifier.weight(1f).height(12.dp).background(SurfaceRaised, RoundedCornerShape(4.dp))) {
            if (count > 0) Box(Modifier.fillMaxWidth(.72f).fillMaxHeight().background(tint.copy(alpha = .85f), RoundedCornerShape(4.dp)))
        }
    }
}

@Composable
private fun ToolOptionItem(
    icon: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        Modifier.width(60.dp).clip(RoundedCornerShape(10.dp))
            .background(if (selected) AccentSoft else Color.Transparent)
            .border(1.dp, if (selected) Accent.copy(alpha = .55f) else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).height(48.dp).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZelvoIcon(icon, tint = if (selected) Accent else TextMuted, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(3.dp))
        androidx.compose.foundation.text.BasicText(
            text = label,
            modifier = Modifier.padding(horizontal = 2.dp),
            style = androidx.compose.ui.text.TextStyle(
                color = if (selected) Accent else TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            ),
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CanvasRatioCard(label: String, selected: Boolean, aspect: Float, onClick: () -> Unit) {
    val width = if (aspect >= 1f) (64f.coerceAtMost(44f * aspect.coerceAtMost(1.45f))).dp else (44f * aspect).coerceAtLeast(22f).dp
    val height = if (aspect >= 1f) (44f / aspect.coerceAtLeast(1f)).coerceAtLeast(22f).dp else 44.dp
    Column(Modifier.width(68.dp).height(76.dp).clip(RoundedCornerShape(9.dp))
        .background(if (selected) Accent else SurfaceRaised).clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.width(width).height(height).clip(RoundedCornerShape(3.dp))
            .border(1.dp, if (selected) Color(0xFF171717) else TextMuted, RoundedCornerShape(3.dp)))
        Spacer(Modifier.height(3.dp))
        ZelvoText(label, if (selected) Color(0xFF171717) else TextPrimary, 9, FontWeight.SemiBold)
    }
}

@Composable
private fun ToolPanel(
    title: String,
    textValue: String,
    onTextChange: (String) -> Unit,
    onCancel: () -> Unit,
    trimLeftId: String?,
    trimRightId: String?,
    ripple: Boolean,
    onRippleChange: (Boolean) -> Unit,
    previewClip: TimelineClip?,
    previewFrameTimeMs: Long,
    initialFilter: String,
    initialFilterIntensity: Float,
    onFilterPreview: (String, Float) -> Unit,
    initialCanvasRatio: String,
    initialCanvasFit: String,
    initialCanvasBackground: String,
    onApply: (String, String?) -> Unit
) {
    var amount by remember(title) { mutableFloatStateOf(1f) }
    var selectedFilter by remember(title) { mutableStateOf(initialFilter) }
    var filterIntensity by remember(title) { mutableFloatStateOf(initialFilterIntensity) }
    var filterCategory by remember(title) { mutableStateOf(FilterPresets.find(initialFilter)?.category ?: "Popular") }
    val filterItems = remember(filterCategory) { listOf(VideoFilterPreset("None", "Popular")) + FilterPresets.forCategory(filterCategory) }
    val filterListState = rememberLazyListState()
    val filterCategoryListState = rememberLazyListState()
    val speedListState = rememberLazyListState()
    val canvasChoiceListState = rememberLazyListState()
    val platformListState = rememberLazyListState()
    val canvasFitListState = rememberLazyListState()
    val canvasBackgroundListState = rememberLazyListState()
    val adjustChoiceListState = rememberLazyListState()
    val choiceListState = rememberLazyListState()
    LaunchedEffect(title, selectedFilter, filterCategory) {
        if (title == "Filter") {
            val index = filterItems.indexOfFirst { it.name == selectedFilter }
            if (index >= 0) filterListState.animateScrollToItem(index)
        }
    }
    var choice by remember(title) { mutableStateOf(if (title == "Canvas") initialCanvasRatio else "Fade") }
    var canvasFit by remember(title) { mutableStateOf(initialCanvasFit) }
    var canvasBackground by remember(title) { mutableStateOf(initialCanvasBackground) }
    var canvasTab by remember(title) { mutableStateOf("Ratio") }
    var adjustChoice by remember(title) { mutableStateOf("Brightness") }
    LaunchedEffect(title, amount) {
        if (title == "Speed") {
            val speeds = listOf(.25f, .5f, 1f, 1.5f, 2f, 3f, 4f)
            val index = speeds.indexOf(amount)
            if (index >= 0) speedListState.animateScrollToItem(index)
        }
    }
    LaunchedEffect(title, choice) {
        if (title == "Canvas") {
            val ratios = CanvasPresets.all.map { it.ratio } + "Original"
            val index = ratios.indexOf(choice)
            if (index >= 0) canvasChoiceListState.animateScrollToItem(index)
        } else if (title == "Transition" || title == "Sticker") {
            val options = if (title == "Transition") listOf("Fade", "Slide", "Zoom") else listOf("⭐", "❤️", "🔥", "✨", "😂")
            val index = options.indexOf(choice)
            if (index >= 0) choiceListState.animateScrollToItem(index)
        }
    }
    LaunchedEffect(title, canvasTab, choice) {
        if (title == "Canvas" && canvasTab == "Platform") {
            val platforms = listOf(
                "TikTok" to "9:16", "YouTube" to "16:9", "YouTube Shorts" to "9:16",
                "Instagram Reels" to "9:16", "Instagram Post" to "1:1", "Instagram Story" to "9:16",
                "Facebook" to "16:9", "WhatsApp Status" to "9:16", "Pinterest" to "2:3"
            )
            val index = platforms.indexOfFirst { it.second == choice }
            if (index >= 0) platformListState.animateScrollToItem(index)
        }
    }
    LaunchedEffect(title, canvasFit) {
        if (title == "Canvas") {
            val index = listOf("FIT", "FILL", "STRETCH").indexOf(canvasFit)
            if (index >= 0) canvasFitListState.animateScrollToItem(index)
        }
    }
    LaunchedEffect(title, canvasBackground) {
        if (title == "Canvas") {
            val index = listOf("BLUR", "COLOR", "GRADIENT", "IMAGE").indexOf(canvasBackground)
            if (index >= 0) canvasBackgroundListState.animateScrollToItem(index)
        }
    }
    LaunchedEffect(title, adjustChoice) {
        if (title == "Adjust") {
            val index = listOf("Brightness", "Contrast", "Saturation").indexOf(adjustChoice)
            if (index >= 0) adjustChoiceListState.animateScrollToItem(index)
        }
    }
    LaunchedEffect(title, filterCategory) {
        if (title == "Filter") {
            val index = FilterPresets.categories.indexOf(filterCategory)
            if (index >= 0) filterCategoryListState.animateScrollToItem(index)
        }
    }
    val action = when (title) {
        "Trim" -> "trimStart"
        "Speed" -> "speed"
        "Volume" -> "volume"
        "Filter" -> "filter"
        "Adjust" -> "brightness"
        "Transition" -> "transition"
        "Canvas" -> "aspect"
        "Rotate" -> "rotate"
        "Flip" -> "flip"
        "Duplicate" -> "duplicate"
        "Delete" -> "delete"
        "Split" -> "split"
        "Reverse" -> "reverse"
        "Crop" -> "crop"
        "Text" -> "text"
        "Sticker" -> "sticker"
        else -> title.lowercase()
    }
    Column(
        Modifier.fillMaxWidth().height(280.dp).background(Surface, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .border(1.dp, Stroke, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ZelvoText(title, TextPrimary, 16, FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            RoundIconButton("close", onCancel, TextMuted, Modifier.size(30.dp))
        }
        Spacer(Modifier.height(2.dp))
        when (title) {
            "Trim" -> {
                ZelvoText("Cut at the center playhead.", TextMuted, 10)
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    item { ToolOptionItem("delete", "Delete Left", false) { onApply("trimDeleteLeft", null) } }
                    item { ToolOptionItem("delete", "Delete Right", false) { onApply("trimDeleteRight", null) } }
                    item { ToolOptionItem("split", "Keep Both", true) { onApply("trimKeepBoth", null) } }
                    item { ToolOptionItem("close", "Cancel", false) { onCancel() } }
                    item { ToolOptionItem("repeat", "Ripple", ripple) { onRippleChange(!ripple) } }
                }
            }
            "Speed" -> {
                ZelvoText("${String.format("%.2f", amount.coerceIn(.25f,4f))}×", Accent, 16, FontWeight.Bold)
                LazyRow(state = speedListState, horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
                    items(listOf(.25f, .5f, 1f, 1.5f, 2f, 3f, 4f)) { speed ->
                        ToolOptionItem("speed", "${speed}×", amount == speed) { amount = speed }
                    }
                }
                PanelSlider(amount, .25f, 4f) { amount = it }
            }
            "Volume" -> {
                ZelvoText("${(amount.coerceIn(0f,2f)*100).roundToInt()}%", Accent, 16, FontWeight.Bold)
                PanelSlider(amount, 0f, 2f) { amount = it }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
                    item { ToolOptionItem("fade-in", "Fade In", false) { onApply("fadeIn", "500") } }
                    item { ToolOptionItem("fade-out", "Fade Out", false) { onApply("fadeOut", "500") } }
                }
            }
            "Canvas" -> {
                val haptics = LocalHapticFeedback.current
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    RoundIconButton("copy", {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onApply("canvasApplyAll", "$choice|$canvasFit|$canvasBackground")
                    }, Accent, Modifier.size(30.dp))
                    Spacer(Modifier.weight(1f))
                    ZelvoText("Apply to all", TextMuted, 9)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ZelvoText("Video zoom", TextMuted, 10)
                    Spacer(Modifier.width(8.dp))
                    PanelSlider(amount.coerceIn(1f, 5f), 1f, 5f) { amount = it; onApply("canvasZoom", it.toString()) }
                    ToolOptionItem("fit", "Fit", canvasFit == "FIT") { canvasFit = "FIT"; onApply("fitMode", "FIT") }
                    ToolOptionItem("crop", "Fill", canvasFit == "FILL") { canvasFit = "FILL"; onApply("fitMode", "FILL") }
                    RoundIconButton("refresh", { amount = 1f; onApply("canvasReset", null) }, TextMuted, Modifier.size(30.dp))
                }
                ZelvoText("Pinch to zoom in.", TextMuted, 9)
                Spacer(Modifier.height(4.dp))
                LazyRow(state = canvasChoiceListState, horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 4.dp)) {
                    item { CanvasRatioCard("Fit", choice == "Fit" || choice == "Original", 1f) { choice = "Fit"; haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onApply("aspect", "Fit") } }
                    items(listOf("1:1","4:5","9:16","16:9","9:16","3:4","4:3","2:3","3:2","2.35:1","2:1","1:2")) { ratio ->
                        val aspect = ratio.split(":").let { if (it.size == 2) it[0].toFloat()/it[1].toFloat() else 2.35f }
                        CanvasRatioCard(ratio, choice == ratio, aspect) {
                            choice = ratio
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onApply("aspect", ratio)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                LazyRow(state = canvasBackgroundListState, horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 4.dp)) {
                    items(listOf("BLUR","COLOR","GRADIENT","IMAGE")) { mode ->
                        ToolOptionItem("image", mode.lowercase().replaceFirstChar { it.uppercase() }, canvasBackground == mode) {
                            canvasBackground = mode; onApply("backgroundMode", mode)
                        }
                    }
                }
                if (canvasBackground == "COLOR") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf(0xFF000000,0xFFFFFFFF,0xFF202040,0xFFFF3B5C,0xFF1565C0,0xFF00A884).forEach { color ->
                            Box(Modifier.size(26.dp).clip(CircleShape).background(Color(color)).border(1.dp, Color.White.copy(alpha=.5f), CircleShape)
                                .clickable { onApply("backgroundColor", color.toString()) })
                        }
                    }
                }
            }
            "Text" -> {
                BasicTextField(
                    value = textValue, onValueChange = onTextChange,
                    modifier = Modifier.fillMaxWidth().background(SurfaceRaised, RoundedCornerShape(9.dp)).padding(12.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(color = TextPrimary, fontSize = 14.sp),
                    decorationBox = { inner -> if (textValue.isEmpty()) ZelvoText("Enter text", TextMuted, 13); inner() }
                )
            }
            "Filter" -> {
                LazyRow(state = filterCategoryListState, horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
                    items(FilterPresets.categories) { category ->
                        ToolOptionItem("filter", category, filterCategory == category) { filterCategory = category }
                    }
                }
                Spacer(Modifier.height(2.dp))
                LazyRow(
                    state = filterListState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    items(filterItems, key = { it.name }) { preset ->
                        val selected = selectedFilter == preset.name
                        Box(
                            Modifier.width(50.dp).height(100.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .border(if (selected) 2.dp else 0.dp, if (selected) Accent else Color.Transparent, RoundedCornerShape(9.dp))
                                .clickable {
                                    selectedFilter = preset.name
                                    onFilterPreview(selectedFilter, filterIntensity)
                                }
                        ) {
                            FilterPreviewThumbnail(
                                previewClip?.uri.orEmpty(), previewFrameTimeMs, preset, filterIntensity,
                                Modifier.fillMaxSize()
                            )
                            Box(
                                Modifier.fillMaxWidth().height(38.dp).align(Alignment.BottomCenter)
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = .70f))))
                            )
                            androidx.compose.foundation.text.BasicText(
                                text = preset.name,
                                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 2.dp, vertical = 5.dp),
                                style = androidx.compose.ui.text.TextStyle(
                                    color = if (selected) Accent else Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                ),
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    ZelvoText("Intensity", TextMuted, 11, FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    ZelvoText("${filterIntensity.roundToInt()}%", Accent, 11, FontWeight.Bold)
                }
                FilterIntensitySlider(filterIntensity) {
                    filterIntensity = it
                    onFilterPreview(selectedFilter, it)
                }
            }
            "Adjust" -> {
                LazyRow(state = adjustChoiceListState, horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
                    items(listOf("Brightness", "Contrast", "Saturation")) { option ->
                        ToolOptionItem("adjust", option, adjustChoice == option) { adjustChoice = option }
                    }
                }
                ZelvoText(adjustChoice, TextMuted, 10)
                PanelSlider(amount, 0f, 2f) { amount = it }
            }
            "Transition" -> LazyRow(state = choiceListState, horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
                items(listOf("Fade", "Slide", "Zoom")) { option ->
                    ToolOptionItem("transition", option, choice == option) { choice = option }
                }
            }
            "Sticker" -> LazyRow(state = choiceListState, horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
                items(listOf("⭐", "❤️", "🔥", "✨", "😂")) { option ->
                    ToolOptionItem("sticker", option, choice == option) { choice = option }
                }
            }
            "Rotate" -> ZelvoText("Rotate selected clip by 90 degrees.", TextMuted, 11)
            "Flip" -> ZelvoText("Flip the selected clip horizontally.", TextMuted, 11)
            "Split" -> ZelvoText("Split the selected clip at the playhead.", TextMuted, 11)
            "Reverse" -> ZelvoText("Reverse export is not available in the current media engine.", TextMuted, 11)
            "Crop" -> ZelvoText("Choose a canvas ratio in Canvas. Crop rendering is not yet connected.", TextMuted, 11)
            "Delete", "Duplicate" -> ZelvoText("Apply this action to the selected timeline clip.", TextMuted, 11)
            else -> ZelvoText("Choose an option for the selected clip.", TextMuted, 11)
        }
        Spacer(Modifier.height(3.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundIconButton("close", onCancel, TextMuted)
            Spacer(Modifier.weight(1f))
            RoundIconButton("check", {
                val value = when(title) {
                    "Speed","Volume","Adjust" -> amount.toString()
                    "Canvas" -> "$choice|$canvasFit|$canvasBackground"
                    "Filter" -> "$selectedFilter|${filterIntensity.roundToInt()}"
                    "Transition","Sticker" -> choice
                    "Text" -> textValue
                    else -> null
                }
                val mapped = when(title) {
                    "Trim" -> "trimKeepBoth"
                    "Canvas" -> "canvasSettings"
                    "Adjust" -> adjustChoice.lowercase()
                    "Sticker" -> "sticker"
                    else -> action
                }
                onApply(mapped, value)
            }, Accent)
        }
    }
}


private object FilterFrameCache {
    private val cache = object : LruCache<String, Bitmap>(6 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }
    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bitmap: Bitmap) { cache.put(key, bitmap) }
}

@Composable
private fun FilterPreviewThumbnail(uri: String, frameTimeMs: Long, preset: VideoFilterPreset, intensity: Float, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val frameBucket = (frameTimeMs.coerceAtLeast(0L) / 250L) * 250L
    val amount = intensity.roundToInt()
    val bitmap by produceState<Bitmap?>(null, uri, frameBucket, preset.name, amount) {
        value = withContext(Dispatchers.IO) {
            if (uri.isBlank()) null else {
                val key = "$uri|$frameBucket|${preset.name}|$amount"
                FilterFrameCache.get(key) ?: runCatching {
                    val decoded = runCatching {
                        val retriever = MediaMetadataRetriever()
                        try {
                            retriever.setDataSource(context, Uri.parse(uri))
                            retriever.getFrameAtTime(frameBucket * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                        } finally { runCatching { retriever.release() } }
                    }.getOrNull() ?: context.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it) }
                    decoded?.let { original ->
                        // Crop the source frame to the card's 1:2 portrait ratio, then
                        // generate a small fixed-size bitmap off the UI thread.
                        val targetWidth = 100
                        val targetHeight = 200
                        val sourceRatio = original.width.toFloat() / original.height.coerceAtLeast(1)
                        val targetRatio = targetWidth.toFloat() / targetHeight
                        val cropWidth: Int
                        val cropHeight: Int
                        if (sourceRatio > targetRatio) {
                            cropHeight = original.height
                            cropWidth = (cropHeight * targetRatio).roundToInt().coerceIn(1, original.width)
                        } else {
                            cropWidth = original.width
                            cropHeight = (cropWidth / targetRatio).roundToInt().coerceIn(1, original.height)
                        }
                        val cropLeft = ((original.width - cropWidth) / 2).coerceAtLeast(0)
                        val cropTop = ((original.height - cropHeight) / 2).coerceAtLeast(0)
                        val cropped = Bitmap.createBitmap(original, cropLeft, cropTop, cropWidth, cropHeight)
                        if (cropped !== original) original.recycle()
                        val small = Bitmap.createScaledBitmap(cropped, targetWidth, targetHeight, true)
                        if (small !== cropped) cropped.recycle()
                        val result = applyFilterToBitmap(small, preset, amount)
                        small.recycle()
                        FilterFrameCache.put(key, result)
                        result
                    }
                }.getOrNull()
            }
        }
    }
    if (bitmap != null) Image(bitmap!!.asImageBitmap(), null, modifier = modifier, contentScale = ContentScale.Crop)
    else Box(modifier.background(SurfaceSoft), contentAlignment = Alignment.Center) {
        ZelvoIcon("film", tint = TextMuted, modifier = Modifier.size(24.dp))
    }
}

private fun applyFilterToBitmap(source: Bitmap, preset: VideoFilterPreset, intensity: Int): Bitmap {
    val amount = intensity.coerceIn(0, 100) / 100f
    val pixels = IntArray(source.width * source.height)
    source.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
    val hsv = FloatArray(3)
    for (i in pixels.indices) {
        val color = pixels[i]
        AndroidColor.colorToHSV(color, hsv)
        hsv[0] = (hsv[0] + preset.hue * amount + 360f) % 360f
        hsv[1] = (hsv[1] * (1f + preset.saturation / 100f * amount)).coerceIn(0f, 1f)
        hsv[2] = (hsv[2] + preset.lightness / 100f * amount).coerceIn(0f, 1f)
        val adjusted = AndroidColor.HSVToColor(AndroidColor.alpha(color), hsv)
        val red = (AndroidColor.red(adjusted) * (1f + (preset.red - 1f) * amount)).roundToInt().coerceIn(0, 255)
        val green = (AndroidColor.green(adjusted) * (1f + (preset.green - 1f) * amount)).roundToInt().coerceIn(0, 255)
        val blue = (AndroidColor.blue(adjusted) * (1f + (preset.blue - 1f) * amount)).roundToInt().coerceIn(0, 255)
        pixels[i] = AndroidColor.argb(AndroidColor.alpha(adjusted), red, green, blue)
    }
    return Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
    }
}

@Composable
private fun FilterIntensitySlider(value: Float, onValue: (Float) -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(28.dp)
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    onValue((change.position.x / size.width.coerceAtLeast(1) * 100f).coerceIn(0f, 100f))
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { point ->
                    onValue((point.x / size.width.coerceAtLeast(1) * 100f).coerceIn(0f, 100f))
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(SurfaceSoft, CircleShape))
        Box(Modifier.fillMaxWidth((value / 100f).coerceIn(0f, 1f)).height(4.dp).background(Accent, CircleShape))
        Box(Modifier.offset(x = (value / 100f * 280f).dp).size(14.dp).background(Accent, CircleShape))
    }
}

@Composable
private fun PanelSlider(value: Float, min: Float, max: Float, onValue: (Float) -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(34.dp).pointerInput(min,max) {
            detectDragGestures { change, drag ->
                change.consume()
                onValue((value + drag.x / size.width * (max-min)).coerceIn(min,max))
            }
        }.clickable { onValue((value + (max-min)*.1f).coerceIn(min,max)) },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(SurfaceSoft, CircleShape))
        Box(Modifier.fillMaxWidth(((value-min)/(max-min)).coerceIn(0f,1f)).height(4.dp).background(Accent, CircleShape))
        Box(Modifier.offset(x = (((value-min)/(max-min))*280f).dp).size(14.dp).background(Accent, CircleShape))
    }
}

@Composable
private fun ExportOverlay(
    exporting: Boolean,
    progress: Int,
    exported: Boolean,
    resolution: String,
    fps: String,
    quality: Float,
    onResolution: (String) -> Unit,
    onFps: (String) -> Unit,
    onQuality: (Float) -> Unit,
    onClose: () -> Unit,
    onExport: () -> Unit,
    onShare: (String) -> Unit
) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha=.72f)), contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(topStart=20.dp,topEnd=20.dp))
                .padding(horizontal=18.dp, vertical=16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ZelvoText(if (exported) "Export complete" else if (exporting) "Exporting video" else "Export settings", TextPrimary, 18, FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                RoundIconButton("delete", onClose, TextMuted, Modifier.size(30.dp))
            }
            Spacer(Modifier.height(15.dp))
            if (exporting) {
                ZelvoText("$progress%", Accent, 30, FontWeight.ExtraBold)
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(7.dp).background(SurfaceRaised, CircleShape)) {
                    Box(Modifier.fillMaxWidth(progress.coerceIn(0,100)/100f).fillMaxHeight().background(Accent, CircleShape))
                }
                Spacer(Modifier.height(10.dp))
                ZelvoText("Rendering your video…", TextMuted, 11)
            } else if (exported) {
                ZelvoText("Your video has been saved to the gallery.", TextMuted, 12)
                Spacer(Modifier.height(16.dp))
                ZelvoText("Share to", TextPrimary, 13, FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement=Arrangement.SpaceEvenly) {
                    listOf("WhatsApp","YouTube","TikTok","Instagram","More").forEach { item ->
                        Column(Modifier.width(58.dp).clickable { onShare(item) }.padding(vertical=8.dp), horizontalAlignment=Alignment.CenterHorizontally) {
                            Box(Modifier.size(38.dp).background(SurfaceRaised,CircleShape),contentAlignment=Alignment.Center) {
                                ZelvoText(item.take(1),Accent,16,FontWeight.Bold)
                            }
                            ZelvoText(item,TextMuted,8)
                        }
                    }
                }
                ZelvoAction("Done", Modifier.fillMaxWidth(), onClose)
            } else {
                ZelvoText("Resolution", TextMuted, 10, FontWeight.Bold)
                Row(Modifier.fillMaxWidth().padding(vertical=8.dp), horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                    listOf("720p","1080p","2K","4K").forEach { option -> ToolChip(option,resolution==option) { onResolution(option) } }
                }
                ZelvoText("Frame rate", TextMuted, 10, FontWeight.Bold)
                Row(Modifier.fillMaxWidth().padding(vertical=8.dp), horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                    listOf("24","30","60").forEach { option -> ToolChip("$option FPS",fps==option) { onFps(option) } }
                }
                ZelvoText("Quality  ${(quality*100).roundToInt()}%", TextMuted, 10, FontWeight.Bold)
                PanelSlider(quality,.2f,1f,onQuality)
                ZelvoText("Estimated file size: depends on clip duration and source bitrate.", TextMuted, 9)
                Spacer(Modifier.height(12.dp))
                ZelvoAction("Export video", Modifier.fillMaxWidth(), onExport)
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val seconds = (ms.coerceAtLeast(0L) / 1000L)
    return "%02d:%02d".format(seconds / 60, seconds % 60)
}

private fun saveExportToGallery(context: Context, file: File): Uri? {
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, "Zelvo-${System.currentTimeMillis()}.mp4")
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Zelvo")
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
    resolver.openOutputStream(uri)?.use { output -> file.inputStream().use { it.copyTo(output) } }
    return uri
}

private fun shareVideo(context: Context, uri: Uri, target: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val packageName = when (target) {
        "WhatsApp" -> "com.whatsapp"
        "YouTube" -> "com.google.android.youtube"
        "TikTok" -> "com.zhiliaoapp.musically"
        "Instagram" -> "com.instagram.android"
        else -> null
    }
    if (packageName != null) intent.setPackage(packageName)
    runCatching { context.startActivity(if (packageName == null) Intent.createChooser(intent,"Share Zelvo video") else intent) }
        .onFailure { context.startActivity(Intent.createChooser(intent,"Share Zelvo video")) }
}

@Composable
private fun TransitionPanel(
    selectedName: String,
    durationMs: Float,
    maxDurationMs: Float,
    onSelect: (String) -> Unit,
    onDurationChange: (Float) -> Unit,
    onApplyAll: () -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit
) {
    val catalog = listOf(
        "Basic" to listOf("None", "Fade", "Dissolve", "Fade to Black", "Fade to White", "Cross Zoom"),
        "Slide" to listOf("Slide Left", "Slide Right", "Slide Up", "Slide Down", "Push", "Cover", "Reveal"),
        "Zoom" to listOf("Zoom In", "Zoom Out", "Zoom Blur", "Pulse"),
        "Wipe" to listOf("Wipe Left", "Wipe Right", "Wipe Up", "Wipe Down", "Circle Wipe", "Clock Wipe", "Diamond Wipe"),
        "Glitch" to listOf("Glitch", "RGB Split", "Shake", "VHS"),
        "Light" to listOf("Flash", "Light Leak", "Glow Blur"),
        "Spin" to listOf("Spin", "Rotate", "Whirl", "Flip"),
        "3D" to listOf("Cube", "Page Turn", "Fold")
    )
    var category by remember { mutableStateOf("Basic") }
    Column(
        Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .border(1.dp, Stroke, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ZelvoText("TRANSITIONS", TextPrimary, 12, FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            ZelvoText("✕", TextMuted, 20, FontWeight.Medium, Modifier.clickable(onClick = onCancel).padding(horizontal = 8.dp))
            ZelvoText("✓", Accent, 22, FontWeight.Bold, Modifier.clickable(onClick = onConfirm).padding(horizontal = 8.dp))
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            catalog.forEach { entry ->
                val active = category == entry.first
                Box(
                    Modifier.clip(RoundedCornerShape(16.dp))
                        .background(if (active) Accent.copy(alpha = .18f) else SurfaceRaised)
                        .border(1.dp, if (active) Accent else Stroke, RoundedCornerShape(16.dp))
                        .clickable { category = entry.first }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) { ZelvoText(entry.first, if (active) Accent else TextMuted, 10, FontWeight.SemiBold) }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 9.dp, bottom = 7.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            catalog.first { it.first == category }.second.forEach { name ->
                val active = selectedName == name
                Column(Modifier.width(70.dp).clickable { onSelect(name) }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(64.dp).clip(RoundedCornerShape(13.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF252633), Color(0xFF111218))))
                            .border(if (active) 2.dp else 1.dp, if (active) Accent else Stroke, RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        ZelvoText(if (name == "None") "∅" else name.take(1).uppercase(), if (active) Accent else Color.White, 23, FontWeight.Bold)
                    }
                    ZelvoText(name, if (active) Accent else TextPrimary, 11, FontWeight.Medium, Modifier.padding(top = 4.dp), maxLines = 2)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ZelvoText("Duration", TextPrimary, 11, FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            ZelvoText(String.format("%.1fs", durationMs / 1000f), Accent, 11, FontWeight.Bold)
        }
        Box(
            Modifier.fillMaxWidth().height(30.dp).pointerInput(maxDurationMs) {
                detectTapGestures { onDurationChange((it.x / size.width.coerceAtLeast(1) * (maxDurationMs - 100f) + 100f).coerceIn(100f, maxDurationMs)) }
            }.pointerInput(maxDurationMs) {
                detectDragGestures { change, _ ->
                    change.consume()
                    onDurationChange((change.position.x / size.width.coerceAtLeast(1) * (maxDurationMs - 100f) + 100f).coerceIn(100f, maxDurationMs))
                }
            },
            contentAlignment = Alignment.CenterStart
        ) {
            Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(SurfaceRaised))
            Box(Modifier.fillMaxWidth(((durationMs - 100f) / (maxDurationMs - 100f).coerceAtLeast(1f)).coerceIn(0f, 1f)).height(5.dp).clip(CircleShape).background(Accent))
            Box(Modifier.offset(x = (((durationMs - 100f) / (maxDurationMs - 100f).coerceAtLeast(1f)).coerceIn(0f, 1f) * 270f).dp).size(14.dp).background(Accent, CircleShape).border(2.dp, Color.White, CircleShape))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            ZelvoText("0.1s", TextMuted, 9, FontWeight.Normal)
            Spacer(Modifier.weight(1f))
            ZelvoText(String.format("%.1fs", maxDurationMs / 1000f), TextMuted, 9, FontWeight.Normal)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.clip(RoundedCornerShape(8.dp)).background(SurfaceRaised).clickable(onClick = onApplyAll).padding(horizontal = 12.dp, vertical = 8.dp)) {
                ZelvoText("Apply to all", Accent, 10, FontWeight.Bold)
            }
        }
    }
}
