package com.zelvo.editor.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zelvo.editor.ui.components.*
import com.zelvo.editor.ui.theme.*

@Composable
fun HomeScreen(
    projects: List<String>,
    onNewProject: () -> Unit,
    onOpenProject: (String) -> Unit,
    onImport: () -> Unit
) {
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
            HomeCreateCard("Photo", "photo", Modifier.weight(1f), onNewProject)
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
                ZelvoIcon("film", Modifier.size(34.dp), TextMuted)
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
                items(projects) { name ->
                    Column(
                        Modifier.fillMaxWidth().background(Surface, RoundedCornerShape(13.dp))
                            .clickable { onOpenProject(name) }
                    ) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(1.35f)
                                .background(SurfaceRaised, RoundedCornerShape(topStart = 13.dp, topEnd = 13.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            ZelvoIcon("video", Modifier.size(30.dp), TextMuted)
                            Box(
                                Modifier.align(Alignment.BottomEnd).padding(7.dp)
                                    .background(Color.Black.copy(alpha = .72f), RoundedCornerShape(5.dp))
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            ) { ZelvoText("00:00", Color.White, 9, FontWeight.Bold) }
                        }
                        Row(Modifier.fillMaxWidth().padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                            ZelvoText(name, TextPrimary, 12, FontWeight.SemiBold, Modifier.weight(1f))
                            ZelvoText("⋮", TextMuted, 19, modifier = Modifier.clickable { })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeCreateCard(title: String, icon: String, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(112.dp).background(Surface, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(Modifier.size(38.dp).background(AccentSoft, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
            ZelvoIcon(icon, tint = Accent, modifier = Modifier.size(21.dp))
        }
        ZelvoText(title, TextPrimary, 14, FontWeight.SemiBold)
    }
}
