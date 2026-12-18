package com.zelvo.editor.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zelvo.editor.ui.components.ZelvoAction
import com.zelvo.editor.ui.components.ZelvoText
import com.zelvo.editor.ui.theme.*

@Composable
fun EditorScreen(onBack: () -> Unit) {
    val tools = listOf("Trim", "Split", "Speed", "Text", "Audio", "Filter", "Crop", "Doodle")
    var selectedTool by remember { mutableStateOf("Trim") }
    Column(Modifier.fillMaxSize().background(Canvas).statusBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicText("‹", modifier = Modifier.clickable { onBack() }, style = TextStyle(color = TextPrimary, fontSize = 30.sp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                ZelvoText("New project", size = 17)
                ZelvoText("All changes saved locally", TextMuted, 11)
            }
            ZelvoText("Export", Accent, 14)
        }
        Spacer(Modifier.height(16.dp))
        Box(Modifier.fillMaxWidth().weight(1f).background(Color(0xFF08090D), RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText("▶", style = TextStyle(color = Accent, fontSize = 42.sp))
                ZelvoText("Preview", TextMuted, 12)
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZelvoText("00:00", size = 12)
            Spacer(Modifier.weight(1f))
            ZelvoText("00:32", TextMuted, 12)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(100.dp).background(Surface, RoundedCornerShape(16.dp)).border(1.dp, Stroke, RoundedCornerShape(16.dp)), contentAlignment = Alignment.CenterStart) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(3.dp).height(70.dp).background(Accent, RoundedCornerShape(4.dp)))
                Spacer(Modifier.width(8.dp))
                ZelvoText("＋  Add video or photo", TextMuted, 13)
            }
        }
        Spacer(Modifier.height(14.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tools) { tool ->
                val active = selectedTool == tool
                Box(Modifier.background(if (active) AccentSoft else Surface, RoundedCornerShape(13.dp))
                    .border(1.dp, if (active) Accent else Stroke, RoundedCornerShape(13.dp))
                    .clickable { selectedTool = tool }.padding(horizontal = 15.dp, vertical = 12.dp)) {
                    ZelvoText(tool, if (active) Accent else TextPrimary, 12)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        ZelvoText("$selectedTool tools", TextMuted, 12)
        Spacer(Modifier.height(10.dp))
        ZelvoAction("＋   Add media", Modifier.fillMaxWidth(), onClick = {})
    }
}
