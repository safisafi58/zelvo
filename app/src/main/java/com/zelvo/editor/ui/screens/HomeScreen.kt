package com.zelvo.editor.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zelvo.editor.ui.components.ZelvoAction
import com.zelvo.editor.ui.components.ZelvoCard
import com.zelvo.editor.ui.components.ZelvoText
import com.zelvo.editor.ui.components.SectionLabel
import com.zelvo.editor.ui.theme.*

@Composable
fun HomeScreen(
    projects: List<String>,
    onNewProject: () -> Unit,
    onOpenProject: (String) -> Unit,
    onImport: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(Canvas).statusBarsPadding().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column {
                BasicText("ZELVO", style = TextStyle(color = Accent, fontSize = 13.sp, letterSpacing = 3.sp, fontWeight = FontWeight.Bold))
                BasicText("Create something\nunforgettable.", style = TextStyle(color = TextPrimary, fontSize = 29.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold))
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(46.dp).background(SurfaceRaised, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                ZelvoText("Z", Accent, 24, FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(24.dp))
        ZelvoCard(Modifier.fillMaxWidth()) {
            ZelvoText("YOUR NEXT STORY STARTS HERE", TextMuted, 10, FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            BasicText("Turn clips into\nsomething cinematic.", style = TextStyle(color = TextPrimary, fontSize = 22.sp, lineHeight = 27.sp, fontWeight = FontWeight.SemiBold))
            Spacer(Modifier.height(18.dp))
            ZelvoAction("＋   New Project", Modifier.fillMaxWidth(), onNewProject)
            Spacer(Modifier.height(10.dp))
            ZelvoAction("Import from Gallery", Modifier.fillMaxWidth(), onImport)
        }
        Spacer(Modifier.height(28.dp))
        SectionLabel("Recent projects", "LOCAL")
        Spacer(Modifier.height(14.dp))
        if (projects.isEmpty()) {
            ZelvoCard(Modifier.fillMaxWidth()) {
                ZelvoText("No saved projects yet", TextMuted, 14)
                Spacer(Modifier.height(4.dp))
                ZelvoText("Create a project and tap Save to keep it here.", TextMuted, 12)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2), modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(projects) { name ->
                    ZelvoCard(Modifier.fillMaxWidth().clickable { onOpenProject(name) }) {
                        Box(Modifier.fillMaxWidth().height(94.dp).background(SurfaceRaised, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                            ZelvoText("▶", Accent, 26, FontWeight.Bold)
                        }
                        Spacer(Modifier.height(10.dp))
                        ZelvoText(name, size = 14, weight = FontWeight.SemiBold)
                        ZelvoText("Tap to reopen", TextMuted, 11)
                    }
                }
            }
        }
    }
}
