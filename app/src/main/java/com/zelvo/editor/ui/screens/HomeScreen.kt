package com.zelvo.editor.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.zelvo.editor.ui.components.*
import com.zelvo.editor.ui.theme.*
import com.zelvo.editor.ui.viewmodel.SavedProjectCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(
    projects: List<SavedProjectCard>,
    onNewProject: () -> Unit,
    onOpenProject: (String) -> Unit,
    onImport: () -> Unit,
    onProjectAction: (String, String, String?) -> Unit = { _, _, _ -> }
) {
    var menuFor by remember { mutableStateOf<String?>(null) }
    var renameFor by remember { mutableStateOf<String?>(null) }
    var renameText by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().background(Canvas).statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZelvoText("Zelvo", TextPrimary, 27, FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(38.dp).background(Surface, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                ZelvoText("Z", Accent, 20, FontWeight.ExtraBold)
            }
        }
        Spacer(Modifier.height(22.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HomeCreateCard("Video", "video", Modifier.weight(1f), onImport)
            HomeCreateCard("Photo", "photo", Modifier.weight(1f), onImport)
            HomeCreateCard("Collage", "collage", Modifier.weight(1f), onNewProject)
        }
        Spacer(Modifier.height(26.dp))
        SectionLabel("My Projects", if (projects.isEmpty()) "0 PROJECTS" else "${projects.size} PROJECTS")
        Spacer(Modifier.height(13.dp))
        if (projects.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().weight(1f).background(Surface, RoundedCornerShape(14.dp)).padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ZelvoIcon("film", Modifier.size(24.dp), TextMuted)
                Spacer(Modifier.height(12.dp))
                ZelvoText("No projects yet", TextPrimary, 16, FontWeight.SemiBold)
                Spacer(Modifier.height(5.dp))
                ZelvoText("Start with a video, photo, or collage.", TextMuted, 12)
                Spacer(Modifier.height(16.dp))
                ZelvoAction("Create a project", onClick = onNewProject)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(projects, key = { it.name }) { project ->
                    Column(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(13.dp))) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(1.35f)
                                .background(SurfaceRaised, RoundedCornerShape(topStart = 13.dp, topEnd = 13.dp))
                                .clickable { onOpenProject(project.name) },
                            contentAlignment = Alignment.Center
                        ) {
                            ProjectThumbnail(project.thumbnailUri, Modifier.fillMaxSize())
                            Box(
                                Modifier.align(Alignment.BottomEnd).padding(7.dp)
                                    .background(Color.Black.copy(alpha = .72f), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) { ZelvoText(formatDuration(project.durationMs), Color.White, 9, FontWeight.Bold) }
                        }
                        Row(Modifier.fillMaxWidth().padding(start = 9.dp, end = 6.dp, top = 5.dp, bottom = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                            ZelvoText(project.name, TextPrimary, 12, FontWeight.SemiBold, Modifier.weight(1f).clickable { onOpenProject(project.name) })
                            Box {
                                ZelvoText("⋮", TextMuted, 20, modifier = Modifier.clickable { menuFor = if(menuFor == project.name) null else project.name }.padding(horizontal=5.dp))
                                if (menuFor == project.name) {
                                    Column(
                                        Modifier.align(Alignment.TopEnd).width(116.dp).background(SurfaceSoft, RoundedCornerShape(9.dp)).padding(5.dp)
                                    ) {
                                        listOf("Rename","Duplicate","Delete").forEach { item ->
                                            ZelvoText(item, if(item=="Delete") Color(0xFFFF7777) else TextPrimary, 11,
                                                modifier = Modifier.fillMaxWidth().clickable {
                                                    menuFor = null
                                                    if (item == "Rename") { renameFor = project.name; renameText = project.name }
                                                    else onProjectAction(item.lowercase(), project.name, null)
                                                }.padding(8.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (renameFor != null) {
        Dialog(onDismissRequest = { renameFor = null }) {
            Column(Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(14.dp)).padding(16.dp)) {
                ZelvoText("Rename project", TextPrimary, 16, FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                BasicTextField(
                    value = renameText, onValueChange = { renameText = it },
                    modifier = Modifier.fillMaxWidth().background(SurfaceRaised, RoundedCornerShape(9.dp)).padding(12.dp),
                    textStyle = TextStyle(color = TextPrimary, fontSize = 14.sp)
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolChip("Cancel") { renameFor = null }
                    ToolChip("Rename", true) {
                        renameFor?.let { onProjectAction("rename", it, renameText.trim()) }
                        renameFor = null
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectThumbnail(uri: String?, modifier: Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val bitmap by produceState<Bitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            if (uri.isNullOrBlank()) null
            else runCatching {
                val parsed = Uri.parse(uri)
                if (context.contentResolver.getType(parsed)?.startsWith("image/") == true) {
                    context.contentResolver.openInputStream(parsed)?.use { BitmapFactory.decodeStream(it) }
                } else {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, parsed)
                        retriever.getFrameAtTime(500_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    } finally { runCatching { retriever.release() } }
                }
            }.getOrNull()
        }
    }
    if (bitmap != null) Image(bitmap!!.asImageBitmap(), null, modifier, contentScale = ContentScale.Crop)
    else Box(modifier, contentAlignment = Alignment.Center) { ZelvoIcon("video", Modifier.size(24.dp), TextMuted) }
}

private fun formatDuration(ms: Long): String {
    val seconds = ms.coerceAtLeast(0L) / 1000L
    return "%02d:%02d".format(seconds / 60, seconds % 60)
}

@Composable
private fun HomeCreateCard(title: String, icon: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(112.dp).background(Surface, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(Modifier.size(38.dp).background(AccentSoft, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
            ZelvoIcon(icon, tint = Accent, modifier = Modifier.size(24.dp))
        }
        ZelvoText(title, TextPrimary, 14, FontWeight.SemiBold)
    }
}
