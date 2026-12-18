package com.zelvo.editor.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zelvo.editor.ui.theme.*

@Composable
fun ZelvoText(text: String, color: Color = TextPrimary, size: Int = 14, weight: FontWeight = FontWeight.Medium, modifier: Modifier = Modifier) {
    BasicText(text, modifier = modifier, style = TextStyle(color = color, fontSize = size.sp, fontWeight = weight), maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
fun ZelvoCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.background(Surface, RoundedCornerShape(22.dp))
        .border(1.dp, Stroke.copy(alpha = .65f), RoundedCornerShape(22.dp))
        .padding(16.dp), content = content)
}

@Composable
fun ZelvoAction(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.height(54.dp).background(Accent, RoundedCornerShape(17.dp))
        .clickable(onClick = onClick).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
        ZelvoText(label, Color.White, 15, FontWeight.Bold)
    }
}

@Composable
fun SectionLabel(title: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ZelvoText(title, size = 18, weight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        if (trailing != null) ZelvoText(trailing, Accent, 12)
    }
}
