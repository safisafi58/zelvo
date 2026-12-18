package com.zelvo.editor.ui.viewmodel

import android.app.Application
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import com.zelvo.editor.data.model.EditorProject
import com.zelvo.editor.data.model.TimelineClip
import com.zelvo.editor.data.model.TrackKind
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
    }

    private fun durationOf(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(getApplication<Application>(), uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L
        } catch (_: Exception) { 0L } finally { runCatching { retriever.release() } }
    }

    fun addMedia(uri: Uri) {
        val context = getApplication<Application>()
        val mime = context.contentResolver.getType(uri)
        val kind = if (mime?.startsWith("image/") == true) TrackKind.PHOTO else TrackKind.VIDEO
        val duration = if (kind == TrackKind.VIDEO) durationOf(uri) else 5000L
        snapshot()
        val clip = TimelineClip(
            uri = uri.toString(), kind = kind, sourceDurationMs = duration,
            trimEndMs = duration.coerceAtLeast(1L),
            startMs = _uiState.value.project.clips.filter { it.kind == kind }.maxOfOrNull { it.endOnTimelineMs } ?: 0L
        )
        updateProject { it.copy(clips = it.clips + clip) }
        _uiState.value = _uiState.value.copy(selectedClipId = clip.id)
    }

    fun addAudio(uri: Uri) {
        val duration = durationOf(uri)
        snapshot()
        val clip = TimelineClip(uri = uri.toString(), kind = TrackKind.AUDIO,
            sourceDurationMs = duration, trimEndMs = duration.coerceAtLeast(1L))
        updateProject { it.copy(clips = it.clips + clip) }
        _uiState.value = _uiState.value.copy(selectedClipId = clip.id)
    }

    private fun updateProject(transform: (EditorProject) -> EditorProject) {
        _uiState.value = _uiState.value.copy(project = transform(_uiState.value.project))
    }

    private fun updateClip(id: String, transform: (TimelineClip) -> TimelineClip) {
        updateProject { p -> p.copy(clips = p.clips.map { if (it.id == id) transform(it) else it }) }
    }

    fun perform(action: String, value: String? = null) {
        if (action == "select") { _uiState.value = _uiState.value.copy(selectedClipId = value); return }
        if (action == "playhead") { _uiState.value = _uiState.value.copy(project = _uiState.value.project.copy(playheadMs = value?.toLongOrNull() ?: 0L)); return }
        if (action.startsWith("move:")) {
            val id = action.removePrefix("move:")
            val start = value?.toLongOrNull() ?: return
            snapshot(); updateClip(id) { it.copy(startMs = start.coerceAtLeast(0L)) }; return
        }
        if (action == "audioUri") { value?.let { addAudio(Uri.parse(it)) }; return }
        val selected = _uiState.value.project.clips.firstOrNull { it.id == _uiState.value.selectedClipId }
        when (action) {
            "undo" -> undo()
            "redo" -> redo()
            "save" -> saveProject()
            "duplicate" -> selected?.let { snapshot(); updateProject { p -> p.copy(clips = p.clips + it.copy(id = UUID.randomUUID().toString(), startMs = it.endOnTimelineMs)) } }
            "delete" -> selected?.let { snapshot(); updateProject { p -> p.copy(clips = p.clips.filterNot { c -> c.id == it.id }) }; selectClip(null) }
            "split" -> selected?.let { clip ->
                val splitAt = (_uiState.value.project.playheadMs - clip.startMs + clip.trimStartMs).coerceIn(clip.trimStartMs + 1, clip.trimEndMs - 1)
                if (clip.trimEndMs - clip.trimStartMs > 2) {
                    snapshot()
                    val first = clip.copy(trimEndMs = splitAt)
                    val second = clip.copy(id = UUID.randomUUID().toString(), trimStartMs = splitAt, startMs = clip.startMs + first.durationMs)
                    updateProject { p -> p.copy(clips = p.clips.flatMap { if (it.id == clip.id) listOf(first, second) else listOf(it) }) }
                }
            }
            "merge" -> mergeSelected()
            "speed" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(speed = (value?.toFloatOrNull() ?: 1f).coerceIn(.25f, 4f)) } }
            "volume" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(volume = (value?.toFloatOrNull() ?: 1f).coerceIn(0f, 2f)) } }
            "rotate" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(rotation = (it.rotation + 90) % 360) } }
            "flip" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(flipHorizontal = !it.flipHorizontal) } }
            "trimStart" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(trimStartMs = (it.trimStartMs + 500).coerceAtMost(it.trimEndMs - 250)) } }
            "trimEnd" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(trimEndMs = (it.trimEndMs - 500).coerceAtLeast(it.trimStartMs + 250)) } }
            "brightness" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(brightness = ((value?.toFloatOrNull()?.minus(1f)) ?: (it.brightness + .1f)).coerceIn(-1f, 1f)) } }
            "contrast" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(contrast = (it.contrast + .1f).coerceIn(0f, 2f)) } }
            "saturation" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(saturation = (it.saturation + .1f).coerceIn(0f, 2f)) } }
            "aspect" -> value?.let { ratio ->
                snapshot()
                val size = when (ratio) { "16:9" -> 1920 to 1080; "1:1" -> 1080 to 1080; "4:5" -> 1080 to 1350; "3:4" -> 1080 to 1440; "4:3" -> 1440 to 1080; else -> 1080 to 1920 }
                updateProject { it.copy(aspectRatio = ratio, width = size.first, height = size.second) }
            }
            "text", "sticker" -> {
                snapshot()
                val kind = if (action == "sticker") TrackKind.STICKER else TrackKind.TEXT
                val clip = TimelineClip(kind = kind, uri = "", text = value ?: if (kind == TrackKind.STICKER) "⭐" else "Your text", sourceDurationMs = 3000, trimEndMs = 3000)
                updateProject { it.copy(clips = it.clips + clip) }; selectClip(clip.id)
            }
            "transition" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(transition = value ?: "Fade") } }
            "animation" -> selected?.let { clip -> snapshot(); updateClip(clip.id) { it.copy(animation = value ?: "Fade In") } }
        }
        publishHistory()
    }

    private fun selectClip(id: String?) { _uiState.value = _uiState.value.copy(selectedClipId = id) }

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
        val project = _uiState.value.project
        val json = JSONObject(prefs.getString("projects", "{}") ?: "{}").put(project.name, project.toJson())
        val names = prefs.getStringSet("names", emptySet()).orEmpty().toMutableSet().apply { add(project.name) }
        prefs.edit().putString("projects", json.toString()).putStringSet("names", names).apply()
        _uiState.value = _uiState.value.copy(savedProjectNames = names.sorted(), savedProjects = readProjectCards(), message = "Project saved")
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
