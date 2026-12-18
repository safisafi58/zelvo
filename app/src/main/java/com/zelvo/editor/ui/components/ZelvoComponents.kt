package com.zelvo.editor.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import com.adamglin.PhosphorIcons
import com.adamglin.phosphoricons.Fill
import com.adamglin.phosphoricons.fill.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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

private fun phosphorIcon(name: String): androidx.compose.ui.graphics.vector.ImageVector {
    return when (name.lowercase().replace(" ", "").replace("-", "").replace("_", "")) {
        "trim", "scissors" -> PhosphorIcons.Fill.Scissors
        "split", "splithorizontal", "blade" -> PhosphorIcons.Fill.SplitHorizontal
        "delete", "trash" -> PhosphorIcons.Fill.Trash
        "duplicate", "copy" -> PhosphorIcons.Fill.Copy
        "merge", "arrowsmerge" -> PhosphorIcons.Fill.ArrowsMerge
        "freeze", "snowflake" -> PhosphorIcons.Fill.Snowflake
        "reverse", "arrowcounterclockwise" -> PhosphorIcons.Fill.ArrowCounterClockwise
        "replace", "transition", "arrowsleftright" -> PhosphorIcons.Fill.ArrowsLeftRight
        "rotate", "arrowclockwise" -> PhosphorIcons.Fill.ArrowClockwise
        "flip", "fliphorizontal" -> PhosphorIcons.Fill.FlipHorizontal
        "flipvertical" -> PhosphorIcons.Fill.FlipVertical
        "crop" -> PhosphorIcons.Fill.Crop
        "zoom", "magnifyingglassplus" -> PhosphorIcons.Fill.MagnifyingGlassPlus
        "position", "move", "arrowsoutcardinal" -> PhosphorIcons.Fill.ArrowsOutCardinal
        "canvas", "grid", "framecorners" -> PhosphorIcons.Fill.FrameCorners
        "speed", "gauge" -> PhosphorIcons.Fill.Gauge
        "slowmotion", "timer" -> PhosphorIcons.Fill.Timer
        "music", "musicnote", "note", "musicnotes" -> PhosphorIcons.Fill.MusicNotes
        "soundeffect", "soundeffects", "waveform" -> PhosphorIcons.Fill.Waveform
        "mic", "voice", "voiceover", "microphone" -> PhosphorIcons.Fill.Microphone
        "volume", "speaker", "speakerhigh" -> PhosphorIcons.Fill.SpeakerHigh
        "mute", "speakeroff", "speakerslash" -> PhosphorIcons.Fill.SpeakerSlash
        "fadein", "trendup" -> PhosphorIcons.Fill.TrendUp
        "fadeout", "trenddown" -> PhosphorIcons.Fill.TrendDown
        "text", "textt" -> PhosphorIcons.Fill.TextT
        "captions", "caption", "cc", "closedcaptioning" -> PhosphorIcons.Fill.ClosedCaptioning
        "sticker" -> PhosphorIcons.Fill.Sticker
        "emoji", "smiley" -> PhosphorIcons.Fill.Smiley
        "draw", "pen", "pencilsimple" -> PhosphorIcons.Fill.PencilSimple
        "eraser" -> PhosphorIcons.Fill.Eraser
        "filter", "circles", "circlesthree" -> PhosphorIcons.Fill.CirclesThree
        "selectionbackground" -> PhosphorIcons.Fill.SelectionBackground
        "adjust", "sliders" -> PhosphorIcons.Fill.SlidersHorizontal
        "sparkles", "effects", "effect", "sparkle" -> PhosphorIcons.Fill.Sparkle
        "blur", "drop" -> PhosphorIcons.Fill.Drop
        "chroma", "chromakey", "person" -> PhosphorIcons.Fill.Person
        "opacity", "circlehalf" -> PhosphorIcons.Fill.CircleHalf
        "animation", "playcircle" -> PhosphorIcons.Fill.PlayCircle
        "keyframe", "diamond" -> PhosphorIcons.Fill.Diamond
        "overlay", "stack" -> PhosphorIcons.Fill.Stack
        "background", "paintbucket" -> PhosphorIcons.Fill.PaintBucket
        "undo", "arrowuopleft" -> PhosphorIcons.Fill.ArrowUUpLeft
        "redo", "arrowuoupright" -> PhosphorIcons.Fill.ArrowUUpRight
        "play" -> PhosphorIcons.Fill.Play
        "pause" -> PhosphorIcons.Fill.Pause
        "export" -> PhosphorIcons.Fill.Export
        "share", "sharenetwork" -> PhosphorIcons.Fill.ShareNetwork
        "plus", "add" -> PhosphorIcons.Fill.Plus
        "back", "caretleft" -> PhosphorIcons.Fill.CaretLeft
        "close", "x" -> PhosphorIcons.Fill.X
        "check" -> PhosphorIcons.Fill.Check
        "more", "dots", "dotsthree" -> PhosphorIcons.Fill.DotsThree
        "film", "filmstrip" -> PhosphorIcons.Fill.FilmStrip
        "video", "videocamera" -> PhosphorIcons.Fill.VideoCamera
        "photo", "image" -> PhosphorIcons.Fill.Image
        "fullscreen", "cornersout" -> PhosphorIcons.Fill.CornersOut
        else -> PhosphorIcons.Fill.Sparkle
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
    val icon = phosphorIcon(name)
    val iconTint = tint.copy(alpha = tint.alpha * if (enabled) 1f else .4f)
    Image(
        painter = rememberVectorPainter(image = icon),
        contentDescription = name,
        modifier = modifier.size(24.dp),
        colorFilter = ColorFilter.tint(iconTint)
    )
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
            ZelvoIcon(name, tint = iconColor, enabled = enabled, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(4.dp))
        ZelvoText(label, if (selected) Accent else Color(0xFFA0A0A8).copy(alpha = if (enabled) 1f else .4f), 11, FontWeight.Medium)
    }
}

@Composable
fun RoundIconButton(name: String, onClick: () -> Unit, tint: Color = Color(0xFFA0A0A8), modifier: Modifier = Modifier) {
    Box(modifier.size(38.dp).background(SurfaceRaised, CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        ZelvoIcon(name, tint = tint, modifier = Modifier.size(24.dp))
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
