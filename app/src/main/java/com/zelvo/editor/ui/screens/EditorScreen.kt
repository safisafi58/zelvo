package com.zelvo.editor.ui.screens

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import com.zelvo.editor.data.model.TimelineClip
import com.zelvo.editor.data.model.TrackKind
import com.zelvo.editor.media.MediaEngine
import com.zelvo.editor.ui.components.*
import com.zelvo.editor.ui.theme.*
import com.zelvo.editor.ui.viewmodel.EditorUiState
import java.io.File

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
    fun exportSelectedClip() {
        val clip = state.project.clips.firstOrNull { it.id == state.selectedClipId && it.kind == TrackKind.VIDEO }
            ?: state.project.clips.firstOrNull { it.kind == TrackKind.VIDEO }
        if (clip == null) {
            Toast.makeText(context, "Import a video before exporting.", Toast.LENGTH_SHORT).show()
        } else {
            MediaEngine.exportClip(context, clip.uri,
                onComplete = { file -> saveExportToGallery(context, file) },
                onFailure = { error -> Toast.makeText(context, error.message ?: "Export failed", Toast.LENGTH_LONG).show() })
        }
    }
    val storagePermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) exportSelectedClip()
        else Toast.makeText(context, "Storage permission is required to save exports on this Android version.", Toast.LENGTH_LONG).show()
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val file = File(context.cacheDir, "voiceover-${System.currentTimeMillis()}.m4a")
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
            }
        }
    }
    val playableUris = remember(state.project.clips) {
        state.project.clips.filter { it.kind == TrackKind.VIDEO }.sortedBy { it.startMs }.map { it.uri }
    }
    LaunchedEffect(playableUris) {
        if (playableUris.isNotEmpty()) MediaEngine.setPlaylist(player, playableUris)
        else player.clearMediaItems()
    }
    DisposableEffect(player) {
        onDispose {
            runCatching { recorder?.stop() }
            recorder?.release()
            player.release()
        }
    }

    Column(Modifier.fillMaxSize().background(Canvas).statusBarsPadding().padding(horizontal = 14.dp)) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZelvoText("‹", TextPrimary, 30, modifier = Modifier.clickable { onBack() })
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                ZelvoText(state.project.name, size = 16, weight = FontWeight.SemiBold)
                ZelvoText("${state.project.aspectRatio}  •  ${state.project.clips.size} timeline items", TextMuted, 10)
            }
            ZelvoText("Save", Accent, 13, FontWeight.Bold, Modifier.clickable { onAction("save", null) })
            Spacer(Modifier.width(12.dp))
            ZelvoText("Export", Accent, 13, FontWeight.Bold, Modifier.clickable {
                if (Build.VERSION.SDK_INT <= 28) {
                    storagePermission.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                } else {
                    exportSelectedClip()
                }
            })
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().weight(1f).background(ColorBlack, RoundedCornerShape(18.dp)), contentAlignment = Alignment.Center) {
            if (playableUris.isNotEmpty()) {
                AndroidView(factory = { PlayerView(it).apply { this.player = player; useController = true } }, modifier = Modifier.fillMaxSize())
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ZelvoText("Preview", TextMuted, 13)
                    ZelvoText("Import video to begin editing", TextMuted, 11)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZelvoText("TIMELINE", TextMuted, 10, FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            ZelvoText("Undo", if (state.undoAvailable) Accent else TextMuted, 11, modifier = Modifier.clickable { onAction("undo", null) })
            Spacer(Modifier.width(14.dp))
            ZelvoText("Redo", if (state.redoAvailable) Accent else TextMuted, 11, modifier = Modifier.clickable { onAction("redo", null) })
        }
        Spacer(Modifier.height(6.dp))
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 174.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(state.project.clips, key = { it.id }) { clip ->
                TimelineClipRow(clip, clip.id == state.selectedClipId,
                    onSelect = { onAction("select", clip.id) },
                    onMove = { onAction("move:${clip.id}", it.toString()) })
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("9:16", "16:9", "1:1", "4:5").forEach { ratio ->
                ToolChip(ratio, state.project.aspectRatio == ratio) { onAction("aspect", ratio) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("Trim In" to "trimStart", "Trim Out" to "trimEnd", "Split" to "split",
                "Duplicate" to "duplicate", "Merge" to "merge", "Delete" to "delete",
                "Rotate" to "rotate", "Flip" to "flip", "Undo" to "undo", "Redo" to "redo").forEach { (label, action) ->
                ToolChip(label) { onAction(action, null) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("0.25x", "0.5x", "1x", "2x", "4x").forEach { speed ->
                ToolChip(speed) { onAction("speed", speed.removeSuffix("x")) }
            }
            listOf("Brightness" to "brightness", "Contrast" to "contrast", "Saturation" to "saturation").forEach { (label, action) ->
                ToolChip(label) { onAction(action, null) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("Fade", "Slide", "Zoom").forEach { transition -> ToolChip(transition) { onAction("transition", transition) } }
            listOf("Fade In", "Slide In", "Zoom In").forEach { animation -> ToolChip(animation) { onAction("animation", animation) } }
            ToolChip("Add Text") { onAction("text", "Your text") }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ZelvoAction("＋ Media", Modifier.weight(1f), onImportMedia)
            ZelvoAction("＋ Music", Modifier.weight(1f), onImportAudio)
            ZelvoAction(if (recording) "Stop Voice" else "Voice-over", Modifier.weight(1f)) {
                if (recording) {
                    runCatching { recorder?.stop() }
                    recorder?.release()
                    recorder = null
                    recording = false
                    recordingFile?.let { onAction("audioUri", Uri.fromFile(it).toString()) }
                    recordingFile = null
                } else {
                    micPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

private val ColorBlack = androidx.compose.ui.graphics.Color(0xFF07080C)

@Composable
private fun TimelineClipRow(clip: TimelineClip, selected: Boolean, onSelect: () -> Unit, onMove: (Long) -> Unit) {
    var dragOffset by remember(clip.id) { mutableFloatStateOf(0f) }
    Row(
        Modifier.fillMaxWidth().background(if (selected) AccentSoft else Surface, RoundedCornerShape(10.dp))
            .border(1.dp, if (selected) Accent else Stroke, RoundedCornerShape(10.dp))
            .pointerInput(clip.id) {
                detectDragGestures(onDragEnd = {
                    onMove((clip.startMs + dragOffset.toLong()).coerceAtLeast(0L)); dragOffset = 0f
                }) { change, amount -> change.consume(); dragOffset += amount.x * 35f }
            }
            .clickable(onClick = onSelect).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ZelvoText(clip.kind.name, if (selected) Accent else Cyan, 9, FontWeight.Bold)
        Spacer(Modifier.width(9.dp))
        Column(Modifier.weight(1f)) {
            ZelvoText(if (clip.kind == TrackKind.TEXT) clip.text else clip.uri.substringAfterLast('/').take(24), size = 11)
            ZelvoText("Start ${clip.startMs} ms  •  Duration ${clip.durationMs} ms", TextMuted, 9)
        }
        ZelvoText("⋮", TextMuted, 16)
    }
}

@Composable
private fun ToolChip(label: String, active: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.background(if (active) AccentSoft else SurfaceRaised, RoundedCornerShape(11.dp))
        .border(1.dp, if (active) Accent else Stroke, RoundedCornerShape(11.dp))
        .clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 9.dp)) {
        ZelvoText(label, if (active) Accent else TextPrimary, 10, FontWeight.SemiBold)
    }
}

private fun saveExportToGallery(context: Context, file: File) {
    val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, "Zelvo-${System.currentTimeMillis()}.mp4")
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Zelvo")
    }
    val resolver = context.contentResolver
    val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return
    resolver.openOutputStream(uri)?.use { output -> file.inputStream().use { it.copyTo(output) } }
    val share = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(share, "Share Zelvo video"))
}
