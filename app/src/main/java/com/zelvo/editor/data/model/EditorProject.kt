package com.zelvo.editor.data.model

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

const val MIN_CLIP_DURATION_MS = 200L

enum class TrackKind { VIDEO, PHOTO, AUDIO, VOICE_OVER, TEXT, STICKER }
enum class CanvasFitMode { FIT, FILL, STRETCH }
enum class CanvasBackgroundMode { BLUR, COLOR, GRADIENT, IMAGE }

data class CanvasPreset(val ratio: String, val width: Int, val height: Int, val platform: String) {
    val aspect: Float get() = width.toFloat() / height.toFloat()
}

object CanvasPresets {
    val all = listOf(
        CanvasPreset("1:1",1080,1080,"Instagram Post"),
        CanvasPreset("4:5",1080,1350,"Instagram Feed"),
        CanvasPreset("9:16",1080,1920,"Reels / TikTok"),
        CanvasPreset("16:9",1920,1080,"YouTube"),
        CanvasPreset("3:4",1080,1440,"Portrait"),
        CanvasPreset("4:3",1440,1080,"Classic"),
        CanvasPreset("2:3",1080,1620,"Portrait Pin"),
        CanvasPreset("3:2",1620,1080,"Landscape"),
        CanvasPreset("2.35:1",1920,818,"Cinema"),
        CanvasPreset("2:1",1920,960,"Wide"),
        CanvasPreset("1:2",1080,2160,"Tall")
    )
    fun find(ratio: String): CanvasPreset? = all.firstOrNull { it.ratio == ratio }
    fun closest(width: Int, height: Int): CanvasPreset {
        val portrait = height >= width
        val input = if (portrait) width.toFloat()/height.coerceAtLeast(1) else width.toFloat()/height.coerceAtLeast(1)
        return all.minByOrNull { kotlin.math.abs(kotlin.math.ln(it.aspect / input)) } ?: all[if(portrait) 0 else 1]
    }
    fun dimensions(ratio: String, sourceWidth: Int, sourceHeight: Int): Pair<Int,Int> {
        if ((ratio == "Original" || ratio == "Fit") && sourceWidth > 0 && sourceHeight > 0) return even(sourceWidth) to even(sourceHeight)
        val p = find(ratio) ?: all.firstOrNull { it.ratio == "9:16" } ?: all[0]
        return p.width to p.height
    }
    fun even(value: Int): Int = (value.coerceAtLeast(2) / 2) * 2
}

data class TimelineClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: String,
    val kind: TrackKind,
    val sourceDurationMs: Long = 0L,
    val startMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val rotation: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val filterName: String = "None",
    val filterIntensity: Float = 100f,
    val text: String = "",
    val textColor: Long = 0xFFFFFFFF,
    val textSizeSp: Float = 28f,
    val animation: String = "None",
    val transition: String = "None"
) {
    val durationMs: Long get() = ((trimEndMs - trimStartMs).coerceAtLeast(0L) / speed.coerceAtLeast(.25f)).toLong()
    val endOnTimelineMs: Long get() = startMs + durationMs
}

data class ClipTransition(
    val fromClipId: String,
    val toClipId: String,
    val name: String = "None",
    val durationMs: Long = 500L
)

data class EditorProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Untitled project",
    val aspectRatio: String = "9:16",
    val width: Int = 1080,
    val height: Int = 1920,
    val fitMode: String = CanvasFitMode.FIT.name,
    val backgroundMode: String = CanvasBackgroundMode.BLUR.name,
    val backgroundColor: Long = 0xFF000000,
    val gradientStartColor: Long = 0xFF24243E,
    val gradientEndColor: Long = 0xFF302B63,
    val backgroundImageUri: String = "",
    val blurIntensity: Float = 24f,
    val canvasZoom: Float = 1f,
    val canvasOffsetX: Float = 0f,
    val canvasOffsetY: Float = 0f,
    val clips: List<TimelineClip> = emptyList(),
    val transitions: List<ClipTransition> = emptyList(),
    val playheadMs: Long = 0L
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("name", name); put("aspectRatio", aspectRatio)
        put("width", width); put("height", height); put("fitMode", fitMode)
        put("backgroundMode", backgroundMode); put("backgroundColor", backgroundColor)
        put("gradientStartColor", gradientStartColor); put("gradientEndColor", gradientEndColor)
        put("backgroundImageUri", backgroundImageUri); put("blurIntensity", blurIntensity.toDouble())
        put("canvasZoom", canvasZoom.toDouble()); put("canvasOffsetX", canvasOffsetX.toDouble())
        put("canvasOffsetY", canvasOffsetY.toDouble()); put("playheadMs", playheadMs)
        put("transitions", JSONArray().also { array -> transitions.forEach { t -> array.put(JSONObject().apply { put("fromClipId", t.fromClipId); put("toClipId", t.toClipId); put("name", t.name); put("durationMs", t.durationMs) }) } })
        put("clips", JSONArray().also { array ->
            clips.forEach { clip ->
                array.put(JSONObject().apply {
                    put("id", clip.id); put("uri", clip.uri); put("kind", clip.kind.name)
                    put("sourceDurationMs", clip.sourceDurationMs); put("startMs", clip.startMs)
                    put("trimStartMs", clip.trimStartMs); put("trimEndMs", clip.trimEndMs)
                    put("speed", clip.speed.toDouble()); put("volume", clip.volume.toDouble())
                    put("fadeInMs", clip.fadeInMs); put("fadeOutMs", clip.fadeOutMs)
                    put("rotation", clip.rotation); put("flipHorizontal", clip.flipHorizontal)
                    put("flipVertical", clip.flipVertical); put("brightness", clip.brightness.toDouble())
                    put("contrast", clip.contrast.toDouble()); put("saturation", clip.saturation.toDouble())
                    put("filterName", clip.filterName); put("filterIntensity", clip.filterIntensity.toDouble())
                    put("text", clip.text); put("textColor", clip.textColor)
                    put("textSizeSp", clip.textSizeSp.toDouble()); put("animation", clip.animation)
                    put("transition", clip.transition)
                })
            }
        })
    }

    companion object {
        fun fromJson(json: JSONObject): EditorProject {
            val array = json.optJSONArray("clips") ?: JSONArray()
            val clips = (0 until array.length()).mapNotNull { index ->
                val c = array.optJSONObject(index) ?: return@mapNotNull null
                runCatching {
                    TimelineClip(
                        id = c.optString("id", UUID.randomUUID().toString()), uri = c.getString("uri"),
                        kind = TrackKind.valueOf(c.optString("kind", "VIDEO")),
                        sourceDurationMs = c.optLong("sourceDurationMs"), startMs = c.optLong("startMs"),
                        trimStartMs = c.optLong("trimStartMs"), trimEndMs = c.optLong("trimEndMs"),
                        speed = c.optDouble("speed", 1.0).toFloat(), volume = c.optDouble("volume", 1.0).toFloat(),
                        fadeInMs = c.optLong("fadeInMs", 0L), fadeOutMs = c.optLong("fadeOutMs", 0L),
                        rotation = c.optInt("rotation"), flipHorizontal = c.optBoolean("flipHorizontal"),
                        flipVertical = c.optBoolean("flipVertical"), brightness = c.optDouble("brightness").toFloat(),
                        contrast = c.optDouble("contrast", 1.0).toFloat(), saturation = c.optDouble("saturation", 1.0).toFloat(),
                        filterName = c.optString("filterName", "None"), filterIntensity = c.optDouble("filterIntensity", 100.0).toFloat(),
                        text = c.optString("text"), textColor = c.optLong("textColor", 0xFFFFFFFF),
                        textSizeSp = c.optDouble("textSizeSp", 28.0).toFloat(),
                        animation = c.optString("animation", "None"), transition = c.optString("transition", "None")
                    )
                }.getOrNull()
            }
            val transitionsJson = json.optJSONArray("transitions") ?: JSONArray()
            val transitions = (0 until transitionsJson.length()).mapNotNull { i -> transitionsJson.optJSONObject(i)?.let { t -> ClipTransition(t.optString("fromClipId"), t.optString("toClipId"), t.optString("name", "None"), t.optLong("durationMs", 500L)) } }
            return EditorProject(
                id = json.optString("id", UUID.randomUUID().toString()),
                name = json.optString("name", "Untitled project"),
                aspectRatio = json.optString("aspectRatio", "9:16"),
                width = json.optInt("width", 1080), height = json.optInt("height", 1920),
                fitMode = json.optString("fitMode", CanvasFitMode.FIT.name),
                backgroundMode = json.optString("backgroundMode", CanvasBackgroundMode.BLUR.name),
                backgroundColor = json.optLong("backgroundColor", 0xFF000000),
                gradientStartColor = json.optLong("gradientStartColor", 0xFF24243E),
                gradientEndColor = json.optLong("gradientEndColor", 0xFF302B63),
                backgroundImageUri = json.optString("backgroundImageUri", ""),
                blurIntensity = json.optDouble("blurIntensity", 24.0).toFloat(),
                canvasZoom = json.optDouble("canvasZoom", 1.0).toFloat(),
                canvasOffsetX = json.optDouble("canvasOffsetX").toFloat(),
                canvasOffsetY = json.optDouble("canvasOffsetY").toFloat(),
                clips = clips, transitions = transitions, playheadMs = json.optLong("playheadMs")
            )
        }
    }
}

fun Uri.isVideo(mimeType: String?): Boolean = mimeType?.startsWith("video/") == true
