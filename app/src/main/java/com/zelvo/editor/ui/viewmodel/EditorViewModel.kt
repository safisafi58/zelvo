package com.zelvo.editor.ui.viewmodel

import android.app.Application
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import com.zelvo.editor.data.model.EditorProject
import com.zelvo.editor.data.model.ClipTransition
import com.zelvo.editor.data.model.CanvasPresets
import com.zelvo.editor.data.model.TimelineClip
import com.zelvo.editor.data.model.TrackKind
import com.zelvo.editor.data.model.MIN_CLIP_DURATION_MS
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.util.UUID

data class SavedProjectCard(val name: String, val thumbnailUri: String?, val durationMs: Long)

data class EditorUiState(
    val project: EditorProject = EditorProject(),
    val savedProjectNames: List<String> = emptyList(),
    val savedProjects: List<SavedProjectCard> = emptyList(),
    val selectedClipId: String? = null,
    val message: String? = null,
    val undoAvailable: Boolean = false,
    val redoAvailable: Boolean = false
)

class EditorViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("zelvo_projects", 0)
    private val undoStack = ArrayDeque<EditorProject>()
    private val redoStack = ArrayDeque<EditorProject>()
    private var autosaveJob: Job? = null
    private val _uiState = MutableStateFlow(EditorUiState(savedProjectNames = readProjectNames(), savedProjects = readProjectCards()))
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private fun readProjectNames(): List<String> = prefs.getStringSet("names", emptySet()).orEmpty().toList().sorted()

    private fun readProjectCards(): List<SavedProjectCard> {
        val projects = JSONObject(prefs.getString("projects", "{}") ?: "{}")
        return readProjectNames().mapNotNull { name ->
            val project = projects.optJSONObject(name) ?: return@mapNotNull null
            val clips = project.optJSONArray("clips") ?: org.json.JSONArray()
            var thumbnail: String? = null
            var duration = 0L
            for (index in 0 until clips.length()) {
                val clip = clips.optJSONObject(index) ?: continue
                val kind = clip.optString("kind")
                if (thumbnail == null && (kind == "VIDEO" || kind == "PHOTO")) {
                    thumbnail = clip.optString("uri").takeIf { it.isNotBlank() }
                }
                val speed = clip.optDouble("speed", 1.0).toFloat().coerceAtLeast(.25f)
                val clipDuration = ((clip.optLong("trimEndMs") - clip.optLong("trimStartMs")).coerceAtLeast(0L) / speed).toLong()
                duration = maxOf(duration, clip.optLong("startMs") + clipDuration)
            }
            SavedProjectCard(name, thumbnail, duration)
        }
    }

    private fun snapshot() {
        undoStack.addLast(_uiState.value.project)
        while (undoStack.size > 60) undoStack.removeFirst()
        redoStack.clear()
        publishHistory()
    }

    private fun publishHistory() {
        _uiState.value = _uiState.value.copy(undoAvailable = undoStack.isNotEmpty(), redoAvailable = redoStack.isNotEmpty())
    }

    fun newProject() {
        undoStack.clear(); redoStack.clear()
        val names = readProjectNames().toSet()
        var projectName = "Untitled project"
        var suffix = 2
        while (names.contains(projectName)) {
            projectName = "Untitled project $suffix"
            suffix++
        }
        _uiState.value = EditorUiState(
            project = EditorProject(name = projectName),
            savedProjectNames = readProjectNames(),
            savedProjects = readProjectCards()
        )
        scheduleAutosave()
    }

    private fun durationOf(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(getApplication<Application>(), uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L
        } catch (_: Exception) { 0L } finally { runCatching { retriever.release() } }
    }

    private fun videoDimensions(uri: Uri): Pair<Int, Int> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(getApplication<Application>(), uri)
            var width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            var height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rotation % 180 != 0) { val swap = width; width = height; height = swap }
            width to height
        } catch (_: Exception) { 0 to 0 } finally { runCatching { retriever.release() } }
    }

    fun addMedia(uri: Uri) {
        val context = getApplication<Application>()
        val mime = context.contentResolver.getType(uri)
        val kind = if (mime?.startsWith("image/") == true) TrackKind.PHOTO else TrackKind.VIDEO
        val duration = if (kind == TrackKind.VIDEO) durationOf(uri) else 5000L
        val firstVideo = kind == TrackKind.VIDEO && _uiState.value.project.clips.none { it.kind == TrackKind.VIDEO }
        val dimensions = if (kind == TrackKind.VIDEO) videoDimensions(uri) else 0 to 0
        snapshot()
        val clip = TimelineClip(
            uri = uri.toString(), kind = kind, sourceDurationMs = duration,
            trimEndMs = duration.coerceAtLeast(1L),
            startMs = _uiState.value.project.clips.filter { it.kind == kind }.maxOfOrNull { it.endOnTimelineMs } ?: 0L
        )
        updateProject { project ->
            val updated = project.copy(clips = project.clips + clip)
            if (firstVideo && dimensions.first > 0 && dimensions.second > 0) {
                val ratio = if (dimensions.second >= dimensions.first) "9:16" else "16:9"
                val preset = CanvasPresets.find(ratio)!!
                updated.copy(aspectRatio = ratio, width = preset.width, height = preset.height)
            } else updated
        }
        _uiState.value = _uiState.value.copy(selectedClipId = clip.id)
    }

    fun addAudio(uri: Uri) {
        val duration = durationOf(uri)
        snapshot()
        val clip = TimelineClip(uri = uri.toString(), kind = TrackKind.AUDIO,
            sourceDurationMs = duration, trimEndMs = duration.coerceAtLeast(1L),
            startMs = _uiState.value.project.playheadMs, fadeInMs = 250L, fadeOutMs = 500L)
        updateProject { it.copy(clips = it.clips + clip) }
        _uiState.value = _uiState.value.copy(selectedClipId = clip.id)
    }

    fun addVoiceOver(uri: Uri, startMs: Long) {
        val duration = durationOf(uri)
        if (duration <= 0L) return
        snapshot()
        val clip = TimelineClip(uri = uri.toString(), kind = TrackKind.VOICE_OVER,
            sourceDurationMs = duration, trimEndMs = duration, startMs = startMs.coerceAtLeast(0L),
            fadeInMs = 120L, fadeOutMs = 180L)
        updateProject { it.copy(clips = it.clips + clip) }
        _uiState.value = _uiState.value.copy(selectedClipId = clip.id, message = "Voice-over added to timeline")
    }

    private fun scheduleAutosave() {
        autosaveJob?.cancel()
        autosaveJob = viewModelScope.launch {
            delay(650L)
            persistProject(_uiState.value.project, showMessage = false)
        }
    }

    private fun persistProject(project: EditorProject, showMessage: Boolean) {
        val projects = JSONObject(prefs.getString("projects", "{}") ?: "{}")
        projects.put(project.name, project.toJson())
        val names = prefs.getStringSet("names", emptySet()).orEmpty().toMutableSet().apply { add(project.name) }
        prefs.edit().putString("projects", projects.toString()).putStringSet("names", names).apply()
        _uiState.value = _uiState.value.copy(
            savedProjectNames = names.sorted(),
            savedProjects = readProjectCards(),
            message = if (showMessage) "Project saved" else _uiState.value.message
        )
    }

    private fun updateProject(transform: (EditorProject) -> EditorProject) {
        val updated = transform(_uiState.value.project)
        val main = updated.clips.filter { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }.sortedBy { it.startMs }
        val validPairs = main.zipWithNext().filter { (a, b) -> kotlin.math.abs(a.endOnTimelineMs - b.startMs) <= 50L }
            .map { it.first.id to it.second.id }.toSet()
        val validTransitions = updated.transitions.filter { (it.fromClipId to it.toClipId) in validPairs }.map { transition ->
            val left = main.first { it.id == transition.fromClipId }
            val right = main.first { it.id == transition.toClipId }
            val maximum = minOf(2000L, minOf(left.durationMs, right.durationMs) / 2L).coerceAtLeast(100L)
            transition.copy(durationMs = transition.durationMs.coerceIn(100L, maximum))
        }
        _uiState.value = _uiState.value.copy(project = updated.copy(transitions = validTransitions))
        scheduleAutosave()
    }

    private fun updateClip(id: String, transform: (TimelineClip) -> TimelineClip) {
        updateProject { p -> p.copy(clips = p.clips.map { if (it.id == id) transform(it) else it }) }
    }

    fun perform(action: String, value: String? = null) {
        if (action == "select") { _uiState.value = _uiState.value.copy(selectedClipId = value); return }
        if (action == "playhead") { updateProject { it.copy(playheadMs = (value?.toLongOrNull() ?: 0L).coerceAtLeast(0L)) }; return }
        if (action == "setJunctionTransition" || action == "removeJunctionTransition") {
            val parts = value.orEmpty().split("|")
            if (parts.size >= 2) {
                val fromId = parts[0]
                val toId = parts[1]
                val current = _uiState.value.project
                val left = current.clips.firstOrNull { it.id == fromId } ?: return
                val right = current.clips.firstOrNull { it.id == toId } ?: return
                val maxDuration = minOf(2000L, minOf(left.durationMs, right.durationMs) / 2L)
                val name = if (action == "removeJunctionTransition") "None" else parts.getOrNull(2) ?: "None"
                val duration = (parts.getOrNull(3)?.toLongOrNull() ?: 500L).coerceIn(100L, maxDuration.coerceAtLeast(100L))
                snapshot()
                updateProject { project ->
                    val without = project.transitions.filterNot { it.fromClipId == fromId && it.toClipId == toId }
                    project.copy(transitions = if (name == "None") without else without + ClipTransition(fromId, toId, name, duration))
                }
                publishHistory()
            }
            return
        }
        if (action == "applyAllTransitions") {
            val parts = value.orEmpty().split("|")
            val name = parts.getOrNull(0) ?: "None"
            val requestedDuration = parts.getOrNull(1)?.toLongOrNull() ?: 500L
            val current = _uiState.value.project
            val main = current.clips.filter { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }.sortedBy { it.startMs }
            val pairs = main.zipWithNext().filter { (a, b) -> kotlin.math.abs(a.endOnTimelineMs - b.startMs) <= 50L }
            snapshot()
            updateProject { project ->
                val kept = project.transitions.filterNot { old -> pairs.any { it.first.id == old.fromClipId && it.second.id == old.toClipId } }
                val added = if (name == "None") emptyList() else pairs.map { (a, b) ->
                    ClipTransition(a.id, b.id, name, requestedDuration.coerceIn(100L, minOf(2000L, minOf(a.durationMs, b.durationMs) / 2L).coerceAtLeast(100L)))
                }
                project.copy(transitions = kept + added)
            }
            publishHistory()
            return
        }
        if (action == "moveClip") {
            val parts = value.orEmpty().split("|")
            if (parts.size == 2) moveClip(parts[0], parts[1].toLongOrNull() ?: return)
            return
        }
        if (action == "splitAtPlayhead") {
            val parts = value.orEmpty().split("|")
            if (parts.size == 3) {
                val clipId = parts[0]
                val rightId = parts[1]
                val cutTimelineMs = parts[2].toLongOrNull()
                val clip = _uiState.value.project.clips.firstOrNull { it.id == clipId }
                if (clip != null && cutTimelineMs != null) {
                    val offsetMs = cutTimelineMs - clip.startMs
                    if (offsetMs >= MIN_CLIP_DURATION_MS && clip.durationMs - offsetMs >= MIN_CLIP_DURATION_MS) {
                        val sourceCut = (clip.trimStartMs + kotlin.math.ceil(offsetMs * clip.speed.toDouble()).toLong())
                            .coerceIn(clip.trimStartMs + 1L, clip.trimEndMs - 1L)
                        if (sourceCut > clip.trimStartMs && sourceCut < clip.trimEndMs) {
                            snapshot()
                            val left = clip.copy(trimEndMs = sourceCut)
                            val right = clip.copy(
                                id = rightId,
                                trimStartMs = sourceCut,
                                startMs = cutTimelineMs
                            )
                            updateProject { project ->
                                project.copy(
                                    clips = project.clips.flatMap { item ->
                                        if (item.id == clipId) listOf(left, right) else listOf(item)
                                    },
                                    playheadMs = cutTimelineMs
                                )
                            }
                            _uiState.value = _uiState.value.copy(selectedClipId = rightId)
                        }
                    }
                }
            }
            return
        }
        if (action == "trimAtPlayhead") {
            val parts = value.orEmpty().split("|")
            if (parts.size == 3) {
                val clipId = parts[0]
                val rightId = parts[1]
                val cutTimelineMs = parts[2].toLongOrNull()
                val clip = _uiState.value.project.clips.firstOrNull { it.id == clipId }
                if (clip != null && cutTimelineMs != null &&
                    cutTimelineMs - clip.startMs >= MIN_CLIP_DURATION_MS && clip.endOnTimelineMs - cutTimelineMs >= MIN_CLIP_DURATION_MS &&
                    (clip.kind == TrackKind.VIDEO || clip.kind == TrackKind.PHOTO)
                ) {
                    val sourceCut = (clip.trimStartMs + kotlin.math.ceil((cutTimelineMs - clip.startMs) * clip.speed.toDouble()).toLong())
                        .coerceIn(clip.trimStartMs + 1L, clip.trimEndMs - 1L)
                    if (sourceCut > clip.trimStartMs && sourceCut < clip.trimEndMs) {
                        snapshot()
                        val left = clip.copy(trimEndMs = sourceCut)
                        val right = clip.copy(
                            id = rightId,
                            trimStartMs = sourceCut,
                            startMs = cutTimelineMs
                        )
                        updateProject { project ->
                            project.copy(clips = project.clips.flatMap { item ->
                                if (item.id == clipId) listOf(left, right) else listOf(item)
                            }, playheadMs = cutTimelineMs)
                        }
                        _uiState.value = _uiState.value.copy(selectedClipId = rightId)
                    }
                }
            }
            return
        }
        if (action == "trimDeleteLeft" || action == "trimDeleteRight") {
            val parts = value.orEmpty().split("|")
            if (parts.size == 3) {
                val leftId = parts[0]
                val rightId = parts[1]
                val ripple = parts[2].toBooleanStrictOrNull() ?: true
                val project = _uiState.value.project
                val left = project.clips.firstOrNull { it.id == leftId }
                val right = project.clips.firstOrNull { it.id == rightId }
                val remaining = if (action == "trimDeleteLeft") right?.durationMs else left?.durationMs
                if (left != null && right != null && remaining != null && remaining >= MIN_CLIP_DURATION_MS) {
                    snapshot()
                    val cut = right.startMs
                    val originalStart = left.startMs
                    val originalEnd = right.endOnTimelineMs
                    val removedDuration = if (action == "trimDeleteLeft") cut - originalStart else originalEnd - cut
                    val updated = when (action) {
                        "trimDeleteLeft" -> project.clips.mapNotNull { clip ->
                            when (clip.id) {
                                leftId -> null
                                rightId -> clip.copy(startMs = if (ripple) originalStart else cut)
                                else -> if (ripple && clip.startMs >= originalStart) clip.copy(startMs = (clip.startMs - removedDuration).coerceAtLeast(originalStart)) else clip
                            }
                        }
                        else -> project.clips.mapNotNull { clip ->
                            when (clip.id) {
                                rightId -> null
                                leftId -> clip
                                else -> if (ripple && clip.startMs >= cut) clip.copy(startMs = (clip.startMs - removedDuration).coerceAtLeast(cut)) else clip
                            }
                        }
                    }
                    val newPlayhead = if (action == "trimDeleteLeft" && ripple) originalStart else cut
                    updateProject { it.copy(clips = updated, playheadMs = newPlayhead) }
                    _uiState.value = _uiState.value.copy(selectedClipId = if (action == "trimDeleteLeft") rightId else leftId)
                }
            }
            publishHistory()
            return
        }
        if (action == "trimGestureStart") { snapshot(); return }
        if (action == "trimGestureEnd") return
        if (action == "trimGestureDelta") {
            val parts = value.orEmpty().split("|")
            if (parts.size == 3) {
                val id = parts[0]
                val isLeft = parts[1] == "left"
                val deltaMs = parts[2].toLongOrNull() ?: 0L
                updateClip(id) { clip ->
                    val speed = clip.speed.coerceAtLeast(.25f)
                    val minSourceDuration = kotlin.math.ceil(MIN_CLIP_DURATION_MS * speed.toDouble()).toLong().coerceAtLeast(1L)
                    if (isLeft) {
                        val maxStart = (clip.trimEndMs - minSourceDuration).coerceAtLeast(0L)
                        var target = (clip.trimStartMs + (deltaMs * speed).toLong()).coerceIn(0L, maxStart)
                        var shiftedStart = clip.startMs + ((target - clip.trimStartMs) / speed).toLong()
                        if (kotlin.math.abs(shiftedStart - _uiState.value.project.playheadMs) <= 70L) {
                            target = (clip.trimStartMs + ((_uiState.value.project.playheadMs - clip.startMs) * speed).toLong()).coerceIn(0L, maxStart)
                            shiftedStart = clip.startMs + ((target - clip.trimStartMs) / speed).toLong()
                        }
                        clip.copy(trimStartMs = target, startMs = shiftedStart.coerceAtLeast(0L))
                    } else {
                        val maximumEnd = clip.sourceDurationMs.coerceAtLeast(clip.trimEndMs)
                        val minimumEnd = (clip.trimStartMs + minSourceDuration).coerceAtMost(maximumEnd)
                        var target = (clip.trimEndMs + (deltaMs * speed).toLong()).coerceIn(minimumEnd, maximumEnd)
                        val proposedEnd = clip.startMs + ((target - clip.trimStartMs) / speed).toLong()
                        if (kotlin.math.abs(proposedEnd - _uiState.value.project.playheadMs) <= 70L) {
                            target = (clip.trimStartMs + ((_uiState.value.project.playheadMs - clip.startMs) * speed).toLong()).coerceIn(minimumEnd, maximumEnd)
                        }
                        clip.copy(trimEndMs = target)
                    }
                }
            }
            return
        }
        if (action.startsWith("move:")) {
            val id = action.removePrefix("move:")
            val start = value?.toLongOrNull() ?: return
            snapshot(); updateClip(id) { it.copy(startMs = start.coerceAtLeast(0L)) }; return
        }
        if (action == "audioUri") { value?.let { addAudio(Uri.parse(it)) }; return }
        if (action == "voiceUri") {
            value?.let { encoded ->
                val parts = encoded.split("|", limit = 2)
                addVoiceOver(Uri.parse(parts[0]), parts.getOrNull(1)?.toLongOrNull() ?: _uiState.value.project.playheadMs)
            }
            return
        }
        val selected = _uiState.value.project.clips.firstOrNull { it.id == _uiState.value.selectedClipId }
        when (action) {
            "undo" -> undo()
            "redo" -> redo()
            "save" -> saveProject()
            "duplicate" -> selected?.let { snapshot(); updateProject { p -> p.copy(clips = p.clips + it.copy(id = UUID.randomUUID().toString(), startMs = it.endOnTimelineMs)) } }
            "delete" -> selected?.let { snapshot(); updateProject { p -> p.copy(clips = p.clips.filterNot { c -> c.id == it.id }) }; selectClip(null) }
            "split" -> selected?.let { clip ->
                val timelineOffset = _uiState.value.project.playheadMs - clip.startMs
                val splitAt = (clip.trimStartMs + kotlin.math.ceil(timelineOffset * clip.speed.toDouble()).toLong())
                if (timelineOffset >= MIN_CLIP_DURATION_MS &&
                    clip.durationMs - timelineOffset >= MIN_CLIP_DURATION_MS &&
                    splitAt > clip.trimStartMs && splitAt < clip.trimEndMs) {
                    snapshot()
                    val first = clip.copy(trimEndMs = splitAt)
                    val second = clip.copy(id = UUID.randomUUID().toString(), trimStartMs = splitAt, startMs = clip.startMs + first.durationMs)
                    updateProject { p -> p.copy(clips = p.clips.flatMap { if (it.id == clip.id) listOf(first, second) else listOf(it) }) }
                }
            }
            "merge" -> mergeSelected()
            "speed" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(speed = (value?.toFloatOrNull() ?: 1f).coerceIn(.25f, 4f)) } }
            "volume" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(volume = (value?.toFloatOrNull() ?: 1f).coerceIn(0f, 2f)) } }
            "fadeIn" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(fadeInMs = (value?.toLongOrNull() ?: 500L).coerceIn(0L, 10000L)) } }
            "fadeOut" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(fadeOutMs = (value?.toLongOrNull() ?: 500L).coerceIn(0L, 10000L)) } }
            "rotate" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(rotation = (it.rotation + 90) % 360) } }
            "flip" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(flipHorizontal = !it.flipHorizontal) } }
            "trimStart" -> selected?.let { clip ->
                val minimumSource = kotlin.math.ceil(MIN_CLIP_DURATION_MS * clip.speed.toDouble()).toLong().coerceAtLeast(1L)
                if (clip.trimEndMs - clip.trimStartMs > minimumSource) {
                    snapshot()
                    updateClip(clip.id) { it.copy(trimStartMs = (it.trimStartMs + minimumSource).coerceAtMost(it.trimEndMs - minimumSource)) }
                }
            }
            "trimEnd" -> selected?.let { clip ->
                val minimumSource = kotlin.math.ceil(MIN_CLIP_DURATION_MS * clip.speed.toDouble()).toLong().coerceAtLeast(1L)
                if (clip.trimEndMs - clip.trimStartMs > minimumSource) {
                    snapshot()
                    updateClip(clip.id) { it.copy(trimEndMs = (it.trimEndMs - minimumSource).coerceAtLeast(it.trimStartMs + minimumSource)) }
                }
            }
            "brightness" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(brightness = ((value?.toFloatOrNull()?.minus(1f)) ?: (it.brightness + .1f)).coerceIn(-1f, 1f)) } }
            "contrast" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(contrast = (value?.toFloatOrNull() ?: (it.contrast + .1f)).coerceIn(0f, 2f)) } }
            "saturation" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(saturation = (value?.toFloatOrNull() ?: (it.saturation + .1f)).coerceIn(0f, 2f)) } }
            "aspect" -> value?.let { ratio ->
                snapshot()
                val source = _uiState.value.project.clips.firstOrNull { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }
                val dimensions = source?.let { videoDimensions(Uri.parse(it.uri)) } ?: (0 to 0)
                val size = if ((ratio == "Original" || ratio == "Fit") && dimensions.first > 0 && dimensions.second > 0) {
                    CanvasPresets.even(dimensions.first) to CanvasPresets.even(dimensions.second)
                } else {
                    val preset = CanvasPresets.find(ratio) ?: CanvasPresets.find("9:16")!!
                    preset.width to preset.height
                }
                updateProject { it.copy(aspectRatio = ratio, width = size.first, height = size.second) }
            }
            "fitMode" -> value?.let { mode ->
                if (mode in listOf("FIT", "FILL", "STRETCH")) { snapshot(); updateProject { it.copy(fitMode = mode) } }
            }
            "backgroundMode" -> value?.let { mode ->
                if (mode in listOf("BLUR", "COLOR", "GRADIENT", "IMAGE")) { snapshot(); updateProject { it.copy(backgroundMode = mode) } }
            }
            "backgroundColor" -> value?.toLongOrNull()?.let { color ->
                snapshot(); updateProject { it.copy(backgroundColor = color) }
            }
            "blurIntensity" -> value?.toFloatOrNull()?.let { amount ->
                snapshot(); updateProject { it.copy(blurIntensity = amount.coerceIn(0f, 40f)) }
            }
            "canvasZoom" -> value?.toFloatOrNull()?.let { zoom ->
                snapshot(); updateProject { it.copy(canvasZoom = zoom.coerceIn(1f, 5f)) }
            }
            "canvasReset" -> {
                snapshot(); updateProject { it.copy(canvasZoom = 1f, canvasOffsetX = 0f, canvasOffsetY = 0f) }
            }
            "canvasTransform" -> {
                val parts = value?.split(",") ?: emptyList()
                if (parts.size == 3) updateProject { it.copy(canvasZoom = (parts[0].toFloatOrNull() ?: 1f).coerceIn(1f, 5f), canvasOffsetX = parts[1].toFloatOrNull() ?: 0f, canvasOffsetY = parts[2].toFloatOrNull() ?: 0f) }
            }
            "text", "sticker" -> {
                snapshot()
                val kind = if (action == "sticker") TrackKind.STICKER else TrackKind.TEXT
                val clip = TimelineClip(kind = kind, uri = "", text = value ?: if (kind == TrackKind.STICKER) "⭐" else "Your text", sourceDurationMs = 3000, trimEndMs = 3000)
                updateProject { it.copy(clips = it.clips + clip) }; selectClip(clip.id)
            }
            "filter" -> {
                val parts = value.orEmpty().split("|")
                val name = parts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: "None"
                val intensity = parts.getOrNull(1)?.toFloatOrNull()?.coerceIn(0f, 100f) ?: 100f
                val targetIds = selected?.takeIf { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }?.let { setOf(it.id) }
                    ?: _uiState.value.project.clips.filter { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }.map { it.id }.toSet()
                if (targetIds.isNotEmpty()) {
                    snapshot()
                    updateProject { p -> p.copy(clips = p.clips.map { clip -> if (clip.id in targetIds) clip.copy(filterName = name, filterIntensity = intensity) else clip }) }
                }
            }
            "transition" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(transition = value ?: "Fade") } }
            "animation" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(animation = value ?: "Fade In") } }
        }
        publishHistory()
    }

    private fun selectClip(id: String?) { _uiState.value = _uiState.value.copy(selectedClipId = id) }

    private fun moveClip(id: String, targetStartMs: Long) {
        val current = _uiState.value.project
        val moving = current.clips.firstOrNull { it.id == id } ?: return
        snapshot()
        val isMainTrack = moving.kind == TrackKind.VIDEO || moving.kind == TrackKind.PHOTO
        if (isMainTrack) {
            val ordered = current.clips
                .filter { it.kind == TrackKind.VIDEO || it.kind == TrackKind.PHOTO }
                .sortedBy { it.startMs }
                .toMutableList()
            val oldIndex = ordered.indexOfFirst { it.id == id }
            if (oldIndex < 0) return
            ordered.removeAt(oldIndex)
            val targetCenter = targetStartMs + moving.durationMs / 2L
            val newIndex = ordered.indexOfFirst { it.startMs + it.durationMs / 2L >= targetCenter }
                .let { if (it < 0) ordered.size else it }
            ordered.add(newIndex, moving)
            var cursor = 0L
            val shifted = ordered.map { clip ->
                clip.copy(startMs = cursor).also { cursor += clip.durationMs }
            }.associateBy { it.id }
            updateProject { project ->
                project.copy(
                    clips = project.clips.map { shifted[it.id] ?: it },
                    playheadMs = project.playheadMs.coerceAtMost(cursor)
                )
            }
        } else {
            updateProject { project ->
                project.copy(clips = project.clips.map {
                    if (it.id == id) it.copy(startMs = targetStartMs.coerceAtLeast(0L)) else it
                })
            }
        }
        selectClip(id)
        publishHistory()
    }

    private fun mergeSelected() {
        val clip = _uiState.value.project.clips.firstOrNull { it.id == _uiState.value.selectedClipId } ?: return
        val sameTrack = _uiState.value.project.clips.filter { it.kind == clip.kind }.sortedBy { it.startMs }
        val index = sameTrack.indexOfFirst { it.id == clip.id }
        if (index < 0 || index == sameTrack.lastIndex) return
        val next = sameTrack[index + 1]
        if (clip.uri != next.uri || clip.endOnTimelineMs > next.startMs) return
        snapshot()
        updateProject { p -> p.copy(clips = p.clips.filterNot { it.id == next.id }.map {
            if (it.id == clip.id) it.copy(trimEndMs = it.trimEndMs + (next.trimEndMs - next.trimStartMs)) else it
        }) }
    }

    fun undo() {
        if (undoStack.isEmpty()) return
        redoStack.addLast(_uiState.value.project); updateProject { undoStack.removeLast() }; publishHistory()
    }

    fun redo() {
        if (redoStack.isEmpty()) return
        undoStack.addLast(_uiState.value.project); updateProject { redoStack.removeLast() }; publishHistory()
    }

    fun saveProject() {
        autosaveJob?.cancel()
        persistProject(_uiState.value.project, showMessage = true)
    }

    fun manageProject(action: String, name: String, newName: String? = null) {
        val projects = JSONObject(prefs.getString("projects", "{}") ?: "{}")
        val names = prefs.getStringSet("names", emptySet()).orEmpty().toMutableSet()
        val source = projects.optJSONObject(name) ?: return
        when (action) {
            "delete" -> { projects.remove(name); names.remove(name) }
            "duplicate" -> {
                var copyName = "$name Copy"
                var suffix = 2
                while (names.contains(copyName)) { copyName = "$name Copy $suffix"; suffix++ }
                val copy = JSONObject(source.toString()).put("name", copyName)
                projects.put(copyName, copy); names.add(copyName)
            }
            "rename" -> {
                val target = newName?.trim().orEmpty()
                if (target.isBlank() || target == name || names.contains(target)) return
                projects.remove(name)
                projects.put(target, JSONObject(source.toString()).put("name", target))
                names.remove(name); names.add(target)
            }
        }
        prefs.edit().putString("projects", projects.toString()).putStringSet("names", names).apply()
        _uiState.value = _uiState.value.copy(savedProjectNames = names.sorted(), savedProjects = readProjectCards())
    }

    fun openProject(name: String) {
        val json = runCatching { JSONObject(prefs.getString("projects", "{}") ?: "{}").getJSONObject(name) }.getOrNull() ?: return
        undoStack.clear(); redoStack.clear()
        _uiState.value = _uiState.value.copy(project = EditorProject.fromJson(json), selectedClipId = null, message = "Project opened")
        publishHistory()
    }
}
