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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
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
    tint: Color = Color(0xFFA0A0A8),
    strokeWidth: Float = 2.1f,
    enabled: Boolean = true
) {
    Canvas(modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val c = tint.copy(alpha = tint.alpha * if (enabled) 1f else .4f)
        fun rect(x: Float, y: Float, rw: Float, rh: Float, r: Float = .12f) {
            drawRoundRect(c, Offset(x*w, y*h), Size(rw*w, rh*h), androidx.compose.ui.geometry.CornerRadius(r*w))
        }
        fun dot(x: Float, y: Float, r: Float) { drawCircle(c, r*w, Offset(x*w, y*h)) }
        fun poly(vararg points: Pair<Float, Float>) {
            val p = Path().apply {
                moveTo(points.first().first*w, points.first().second*h)
                points.drop(1).forEach { lineTo(it.first*w, it.second*h) }
                close()
            }
            drawPath(p, c)
        }
        fun ring(cx: Float, cy: Float, outer: Float, inner: Float) {
            val p = Path().apply {
                fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
                addOval(androidx.compose.ui.geometry.Rect((cx-outer)*w,(cy-outer)*h,(cx+outer)*w,(cy+outer)*h))
                addOval(androidx.compose.ui.geometry.Rect((cx-inner)*w,(cy-inner)*h,(cx+inner)*w,(cy+inner)*h))
            }
            drawPath(p,c)
        }
        when (name.lowercase().replace(" ", "").replace("-", "")) {
            "play" -> poly(.31f to .16f, .82f to .5f, .31f to .84f)
            "pause" -> { rect(.24f,.17f,.2f,.66f,.08f); rect(.56f,.17f,.2f,.66f,.08f) }
            "plus", "add" -> { rect(.42f,.14f,.16f,.72f,.08f); rect(.14f,.42f,.72f,.16f,.08f) }
            "video", "film" -> { rect(.08f,.2f,.84f,.6f,.13f); rect(.17f,.31f,.66f,.38f,.05f); rect(.28f,.22f,.1f,.56f,.04f); rect(.62f,.22f,.1f,.56f,.04f) }
            "photo", "image" -> { rect(.08f,.12f,.84f,.76f,.13f); dot(.32f,.35f,.07f); poly(.16f to .76f,.39f to .49f,.54f to .64f,.69f to .46f,.86f to .76f) }
            "collage", "grid", "canvas" -> { rect(.1f,.1f,.8f,.8f,.12f); rect(.46f,.16f,.08f,.68f,.04f); rect(.16f,.46f,.68f,.08f,.04f) }
            "trim", "scissors" -> { ring(.28f,.28f,.17f,.075f); ring(.28f,.72f,.17f,.075f); rect(.42f,.45f,.48f,.1f,.05f); poly(.42f to .48f,.9f to .18f,.9f to .38f,.53f to .56f); poly(.42f to .52f,.9f to .62f,.9f to .82f,.53f to .44f) }
            "split", "blade" -> { rect(.46f,.1f,.08f,.8f,.04f); poly(.12f to .23f,.43f to .42f,.43f to .55f,.12f to .77f); poly(.88f to .23f,.57f to .42f,.57f to .55f,.88f to .77f) }
            "speed" -> { poly(.1f to .5f,.48f to .17f,.48f to .38f,.9f to .38f,.9f to .62f,.48f to .62f,.48f to .83f); rect(.12f,.76f,.76f,.1f,.05f) }
            "volume", "music", "speaker" -> { poly(.08f to .4f,.32f to .4f,.58f to .18f,.58f to .82f,.32f to .6f,.08f to .6f); ring(.59f,.5f,.27f,.18f) }
            "mute", "speakeroff" -> { poly(.08f to .4f,.32f to .4f,.58f to .18f,.58f to .82f,.32f to .6f,.08f to .6f); poly(.65f to .34f,.73f to .42f,.82f to .33f,.9f to .42f,.81f to .5f,.9f to .58f,.82f to .67f,.73f to .58f,.65f to .66f,.57f to .58f,.66f to .5f,.57f to .42f) }
            "text" -> { rect(.12f,.18f,.76f,.14f,.06f); rect(.43f,.28f,.14f,.58f,.06f); rect(.28f,.78f,.44f,.1f,.05f) }
            "sticker" -> { rect(.1f,.1f,.8f,.8f,.28f); dot(.35f,.4f,.055f); dot(.65f,.4f,.055f); rect(.32f,.62f,.36f,.08f,.04f) }
            "filter" -> { dot(.35f,.36f,.24f); dot(.65f,.36f,.24f); dot(.5f,.66f,.24f) }
            "adjust", "sliders" -> { rect(.12f,.2f,.76f,.1f,.05f); rect(.12f,.45f,.76f,.1f,.05f); rect(.12f,.7f,.76f,.1f,.05f); dot(.38f,.25f,.13f); dot(.66f,.5f,.13f); dot(.44f,.75f,.13f) }
            "rotate" -> { ring(.5f,.53f,.34f,.16f); poly(.48f to .08f,.88f to .22f,.65f to .43f) }
            "crop" -> { rect(.18f,.12f,.1f,.68f,.05f); rect(.18f,.7f,.68f,.1f,.05f); rect(.7f,.2f,.1f,.6f,.05f); rect(.2f,.18f,.6f,.1f,.05f) }
            "flip", "mirror", "fliphorizontal", "flipvertical" -> { rect(.46f,.12f,.08f,.76f,.04f); poly(.12f to .25f,.42f to .5f,.12f to .75f); poly(.88f to .25f,.58f to .5f,.88f to .75f) }
            "reverse" -> { ring(.5f,.5f,.36f,.18f); poly(.14f to .36f,.14f to .08f,.43f to .22f); poly(.86f to .64f,.86f to .92f,.57f to .78f) }
            "duplicate", "copy" -> { rect(.28f,.1f,.6f,.62f,.08f); rect(.12f,.28f,.6f,.62f,.08f) }
            "delete", "trash" -> { rect(.22f,.28f,.56f,.58f,.08f); rect(.16f,.17f,.68f,.12f,.06f); rect(.36f,.08f,.28f,.1f,.05f); rect(.37f,.4f,.08f,.34f,.04f); rect(.55f,.4f,.08f,.34f,.04f) }
            "transition" -> { rect(.08f,.18f,.48f,.64f,.1f); rect(.44f,.18f,.48f,.64f,.1f); poly(.43f to .38f,.62f to .5f,.43f to .62f) }
            "mic", "voice", "voiceover" -> { rect(.37f,.1f,.26f,.53f,.13f); rect(.2f,.44f,.1f,.18f,.05f); rect(.7f,.44f,.1f,.18f,.05f); rect(.44f,.66f,.12f,.2f,.05f); rect(.3f,.84f,.4f,.08f,.04f) }
            "waveform", "soundeffects" -> { rect(.12f,.4f,.1f,.2f,.05f); rect(.29f,.23f,.1f,.54f,.05f); rect(.46f,.1f,.1f,.8f,.05f); rect(.63f,.28f,.1f,.44f,.05f); rect(.8f,.4f,.1f,.2f,.05f) }
            "captions", "cc" -> { rect(.08f,.2f,.84f,.6f,.12f); rect(.2f,.37f,.25f,.1f,.04f); rect(.55f,.37f,.25f,.1f,.04f); rect(.29f,.56f,.42f,.1f,.04f) }
            "draw", "pen" -> { poly(.18f to .72f,.62f to .18f,.82f to .38f,.38f to .82f); rect(.12f,.78f,.34f,.1f,.04f) }
            "watermark", "stamp" -> { rect(.14f,.14f,.72f,.72f,.14f); dot(.5f,.38f,.14f); rect(.28f,.62f,.44f,.1f,.05f) }
            "sparkles", "effects", "effect" -> { poly(.5f to .04f,.62f to .38f,.96f to .5f,.62f to .62f,.5f to .96f,.38f to .62f,.04f to .5f,.38f to .38f); dot(.19f,.2f,.08f); dot(.82f,.78f,.08f) }
            "blur" -> { dot(.5f,.5f,.36f); dot(.37f,.4f,.1f); dot(.62f,.59f,.12f) }
            "zoom", "scale" -> { ring(.42f,.42f,.3f,.16f); rect(.64f,.62f,.29f,.12f,.06f) }
            "position", "move" -> { poly(.5f to .04f,.7f to .34f,.57f to .34f,.57f to .43f,.66f to .43f,.66f to .57f,.57f to .57f,.57f to .66f,.7f to .66f,.5f to .96f,.3f to .66f,.43f to .66f,.43f to .57f,.34f to .57f,.34f to .43f,.43f to .43f,.43f to .34f,.3f to .34f); }
            "musicnote", "note" -> { rect(.56f,.12f,.12f,.62f,.05f); rect(.56f,.12f,.3f,.1f,.05f); dot(.38f,.76f,.16f); dot(.7f,.66f,.14f) }
            "export" -> { rect(.44f,.12f,.12f,.52f,.05f); poly(.2f to .43f,.5f to .72f,.8f to .43f,.65f to .43f,.65f to .58f,.35f to .58f,.35f to .43f); rect(.14f,.78f,.72f,.1f,.05f) }
            "undo" -> { ring(.52f,.53f,.34f,.17f); poly(.12f to .4f,.42f to .12f,.42f to .32f,.7f to .32f) }
            "redo" -> { ring(.48f,.53f,.34f,.17f); poly(.88f to .4f,.58f to .12f,.58f to .32f,.3f to .32f) }
            "fullscreen" -> { rect(.12f,.12f,.26f,.1f,.04f); rect(.12f,.12f,.1f,.26f,.04f); rect(.62f,.12f,.26f,.1f,.04f); rect(.78f,.12f,.1f,.26f,.04f); rect(.12f,.78f,.26f,.1f,.04f); rect(.12f,.62f,.1f,.26f,.04f); rect(.62f,.78f,.26f,.1f,.04f); rect(.78f,.62f,.1f,.26f,.04f) }
            else -> { dot(.5f,.5f,.34f) }
        }
    }
}
@Composable
fun IconLabel(
    name: String,
    label: String,
    selected: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val iconColor = if (selected) Accent else Color(0xFFA0A0A8)
    val shape = RoundedCornerShape(12.dp)
    Column(
        Modifier.width(62.dp).clip(shape)
            .then(if (selected) Modifier.background(Accent.copy(alpha = .12f), shape)
                .border(1.dp, Accent.copy(alpha = .2f), shape) else Modifier)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.size(34.dp)
                .then(if (selected) Modifier.shadow(8.dp, CircleShape, ambientColor = Accent.copy(alpha = .3f), spotColor = Accent.copy(alpha = .24f)) else Modifier),
            contentAlignment = Alignment.Center
        ) {
            ZelvoIcon(name, tint = iconColor, enabled = enabled)
        }
        Spacer(Modifier.height(4.dp))
        ZelvoText(label, if (selected) Accent else Color(0xFFA0A0A8).copy(alpha = if (enabled) 1f else .4f), 11, FontWeight.Medium)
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
