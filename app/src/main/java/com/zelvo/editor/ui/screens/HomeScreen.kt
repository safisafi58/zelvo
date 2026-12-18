package com.zelvo.editor.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zelvo.editor.ui.components.*
import com.zelvo.editor.ui.theme.*

@Composable
fun HomeScreen(onNewProject: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Canvas).statusBarsPadding().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(22.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column {
                BasicText("ZELVO", style = TextStyle(color = Accent, fontSize = 13.sp, letterSpacing = 3.sp))
                BasicText("Create something\nunforgettable.", style = TextStyle(color = TextPrimary, fontSize = 29.sp, lineHeight = 34.sp))
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(46.dp).background(SurfaceRaised, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                BasicText("Z", style = TextStyle(color = Accent, fontSize = 24.sp))
            }
        }
        Spacer(Modifier.height(24.dp))
        ZelvoCard(Modifier.fillMaxWidth()) {
            ZelvoText("YOUR NEXT STORY STARTS HERE", TextMuted, 10)
            Spacer(Modifier.height(10.dp))
            BasicText("Turn clips into\nsomething cinematic.", style = TextStyle(color = TextPrimary, fontSize = 22.sp, lineHeight = 27.sp))
            Spacer(Modifier.height(18.dp))
            ZelvoAction("＋   New Project", Modifier.fillMaxWidth(), onNewProject)
        }
        Spacer(Modifier.height(28.dp))
        SectionLabel("Recent projects", "See all")
        Spacer(Modifier.height(14.dp))
        val projects = listOf("Summer memories" to "00:32  •  9:16", "City at night" to "01:14  •  16:9", "Travel diary" to "00:48  •  1:1")
        LazyVerticalGrid(columns = GridCells.Fixed(2), modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(projects) { project ->
                ZelvoCard(Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().height(104.dp).background(SurfaceRaised, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        BasicText("▶", style = TextStyle(color = Accent, fontSize = 26.sp))
                    }
                    Spacer(Modifier.height(10.dp))
                    ZelvoText(project.first)
                    ZelvoText(project.second, TextMuted, 11)
                }
            }
        }
    }
}
