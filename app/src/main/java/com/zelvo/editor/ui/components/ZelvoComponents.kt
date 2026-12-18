package com.zelvo.editor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zelvo.editor.ui.theme.*

@Composable
fun ZelvoText(
    text: String,
    color: Color = TextPrimary,
    size: Int = 14,
    weight: FontWeight = FontWeight.Medium,
    modifier: Modifier = Modifier
) {
    BasicText(
        text = text,
        modifier = modifier,
        style = TextStyle(color = color, fontSize = size.sp, fontWeight = weight),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun ZelvoCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier.background(Surface, RoundedCornerShape(14.dp))
            .border(1.dp, Stroke.copy(alpha = .55f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        content = content
    )
}

@Composable
fun ZelvoAction(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(48.dp).background(Accent, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) { ZelvoText(label, Color(0xFF17180F), 14, FontWeight.Bold) }
}

@Composable
fun SectionLabel(title: String, trailing: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        ZelvoText(title, size = 17, weight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        if (trailing != null) ZelvoText(trailing, TextMuted, 10, FontWeight.Bold)
    }
}

@Composable
fun ZelvoIcon(
    name: String,
    modifier: Modifier = Modifier,
    tint: Color = TextPrimary,
    strokeWidth: Float = 2.1f
) {
    Canvas(modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val s = DrawStroke(width = strokeWidth * density, cap = StrokeCap.Round)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(tint, Offset(x1*w, y1*h), Offset(x2*w, y2*h), strokeWidth*density, StrokeCap.Round)
        fun circle(cx: Float, cy: Float, r: Float) =
            drawCircle(tint, r*w, Offset(cx*w, cy*h), style = s)
        when (name.lowercase()) {
            "video", "film" -> {
                drawRoundRect(tint, Offset(.08f*w,.2f*h), Size(.84f*w,.62f*h), androidx.compose.ui.geometry.CornerRadius(3f*density), style=s)
                line(.08f,.36f,.92f,.36f); line(.28f,.2f,.28f,.82f); line(.72f,.2f,.72f,.82f)
            }
            "photo", "image" -> {
                drawRoundRect(tint, Offset(.08f*w,.13f*h), Size(.84f*w,.74f*h), androidx.compose.ui.geometry.CornerRadius(3f*density), style=s)
                circle(.32f,.36f,.055f)
                val p=Path().apply { moveTo(.16f*w,.76f*h); lineTo(.42f*w,.49f*h); lineTo(.58f*w,.64f*h); lineTo(.72f*w,.48f*h); lineTo(.86f*w,.76f*h) }
                drawPath(p,tint,style=s)
            }
            "collage", "grid" -> {
                drawRoundRect(tint, Offset(.1f*w,.1f*h), Size(.8f*w,.8f*h), androidx.compose.ui.geometry.CornerRadius(3f*density), style=s)
                line(.5f,.1f,.5f,.9f); line(.1f,.5f,.9f,.5f)
            }
            "play" -> {
                val p=Path().apply { moveTo(.34f*w,.2f*h); lineTo(.78f*w,.5f*h); lineTo(.34f*w,.8f*h); close() }
                drawPath(p,tint)
            }
            "pause" -> { line(.36f,.2f,.36f,.8f); line(.64f,.2f,.64f,.8f) }
            "back" -> { line(.78f,.5f,.2f,.5f); line(.2f,.5f,.48f,.22f); line(.2f,.5f,.48f,.78f) }
            "undo" -> { line(.2f,.42f,.48f,.18f); line(.2f,.42f,.5f,.42f); line(.5f,.42f,.8f,.68f); line(.8f,.68f,.8f,.82f) }
            "redo" -> { line(.8f,.42f,.52f,.18f); line(.8f,.42f,.5f,.42f); line(.5f,.42f,.2f,.68f); line(.2f,.68f,.2f,.82f) }
            "fullscreen" -> { line(.16f,.38f,.16f,.16f); line(.16f,.16f,.38f,.16f); line(.62f,.16f,.84f,.16f); line(.84f,.16f,.84f,.38f); line(.16f,.62f,.16f,.84f); line(.16f,.84f,.38f,.84f); line(.62f,.84f,.84f,.84f); line(.84f,.62f,.84f,.84f) }
            "plus" -> { line(.5f,.18f,.5f,.82f); line(.18f,.5f,.82f,.5f) }
            "trim" -> { line(.2f,.18f,.2f,.82f); line(.8f,.18f,.8f,.82f); line(.2f,.5f,.8f,.5f) }
            "split" -> { line(.5f,.12f,.5f,.88f); line(.16f,.28f,.42f,.42f); line(.84f,.72f,.58f,.58f) }
            "speed" -> { line(.16f,.5f,.84f,.5f); line(.56f,.2f,.84f,.5f); line(.56f,.8f,.84f,.5f) }
            "volume", "music" -> { line(.12f,.42f,.34f,.42f); line(.34f,.42f,.58f,.22f); line(.34f,.42f,.58f,.62f); line(.58f,.22f,.58f,.78f); line(.7f,.34f,.82f,.5f); line(.82f,.5f,.7f,.66f) }
            "text" -> { line(.16f,.24f,.84f,.24f); line(.5f,.24f,.5f,.82f); line(.34f,.82f,.66f,.82f) }
            "sticker" -> { drawRoundRect(tint,Offset(.16f*w,.16f*h),Size(.68f*w,.68f*h),androidx.compose.ui.geometry.CornerRadius(5f*density),style=s); circle(.38f,.4f,.04f); circle(.64f,.4f,.04f); line(.34f,.64f,.66f,.64f) }
            "filter" -> { line(.16f,.2f,.84f,.2f); line(.28f,.5f,.72f,.5f); line(.4f,.8f,.6f,.8f) }
            "adjust" -> { line(.16f,.28f,.84f,.28f); line(.16f,.5f,.84f,.5f); line(.16f,.72f,.84f,.72f); circle(.38f,.28f,.07f); circle(.66f,.5f,.07f); circle(.46f,.72f,.07f) }
            "rotate" -> { circle(.5f,.5f,.32f); line(.5f,.12f,.76f,.2f); line(.76f,.2f,.7f,.42f) }
            "crop" -> { line(.28f,.12f,.28f,.72f); line(.28f,.72f,.88f,.72f); line(.12f,.28f,.72f,.28f); line(.72f,.28f,.72f,.88f) }
            "flip" -> { line(.5f,.12f,.5f,.88f); line(.14f,.24f,.4f,.5f); line(.4f,.5f,.14f,.76f); line(.86f,.24f,.6f,.5f); line(.6f,.5f,.86f,.76f) }
            "reverse" -> { line(.18f,.5f,.82f,.5f); line(.18f,.5f,.4f,.28f); line(.18f,.5f,.4f,.72f); line(.82f,.5f,.6f,.28f); line(.82f,.5f,.6f,.72f) }
            "duplicate" -> { drawRoundRect(tint,Offset(.12f*w,.24f*h),Size(.58f*w,.58f*h),androidx.compose.ui.geometry.CornerRadius(3f*density),style=s); drawRoundRect(tint,Offset(.3f*w,.1f*h),Size(.58f*w,.58f*h),androidx.compose.ui.geometry.CornerRadius(3f*density),style=s) }
            "delete" -> { line(.24f,.28f,.76f,.28f); line(.36f,.18f,.64f,.18f); line(.3f,.34f,.36f,.82f); line(.7f,.34f,.64f,.82f); line(.36f,.82f,.64f,.82f) }
            "export" -> { line(.5f,.12f,.5f,.62f); line(.3f,.42f,.5f,.62f); line(.7f,.42f,.5f,.62f); line(.18f,.78f,.82f,.78f) }
            "mic", "voice" -> {
                drawRoundRect(tint, Offset(.36f*w,.12f*h), Size(.28f*w,.5f*h), androidx.compose.ui.geometry.CornerRadius(.14f*w), style=s)
                line(.2f,.48f,.2f,.58f); line(.2f,.58f,.35f,.74f); line(.35f,.74f,.65f,.74f); line(.65f,.74f,.8f,.58f); line(.8f,.58f,.8f,.48f); line(.5f,.74f,.5f,.9f)
            }
            else -> circle(.5f,.5f,.3f)
        }
    }
}

@Composable
fun IconLabel(name: String, label: String, selected: Boolean = false, onClick: () -> Unit) {
    Column(
        Modifier.width(62.dp).clickable(onClick = onClick).padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        ZelvoIcon(name, tint = if (selected) Accent else TextPrimary)
        Spacer(Modifier.height(5.dp))
        ZelvoText(label, if (selected) Accent else TextMuted, 9, FontWeight.Medium)
    }
}

@Composable
fun ToolChip(label: String, active: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.background(if (active) AccentSoft else SurfaceRaised, RoundedCornerShape(10.dp))
            .border(1.dp, if (active) Accent else Stroke, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 8.dp)
    ) { ZelvoText(label, if (active) Accent else TextPrimary, 10, FontWeight.SemiBold) }
}

@Composable
fun RoundIconButton(name: String, onClick: () -> Unit, tint: Color = TextPrimary, modifier: Modifier = Modifier) {
    Box(modifier.size(38.dp).background(SurfaceRaised, CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        ZelvoIcon(name, tint = tint, modifier = Modifier.size(19.dp))
    }
}
