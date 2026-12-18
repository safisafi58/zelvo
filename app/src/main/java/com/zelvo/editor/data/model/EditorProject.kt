package com.zelvo.editor.data.model

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class TrackKind { VIDEO, PHOTO, AUDIO, TEXT, STICKER }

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
    val rotation: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val text: String = "",
    val textColor: Long = 0xFFFFFFFF,
    val textSizeSp: Float = 28f,
    val animation: String = "None",
    val transition: String = "None"
) {
    val durationMs: Long get() = ((trimEndMs - trimStartMs).coerceAtLeast(0L) / speed.coerceAtLeast(.25f)).toLong()
    val endOnTimelineMs: Long get() = startMs + durationMs
}

data class EditorProject(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Untitled project",
    val aspectRatio: String = "9:16",
    val width: Int = 1080,
    val height: Int = 1920,
    val clips: List<TimelineClip> = emptyList(),
    val playheadMs: Long = 0L
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("name", name); put("aspectRatio", aspectRatio)
        put("width", width); put("height", height); put("playheadMs", playheadMs)
        put("clips", JSONArray().also { array ->
            clips.forEach { clip ->
                array.put(JSONObject().apply {
                    put("id", clip.id); put("uri", clip.uri); put("kind", clip.kind.name)
                    put("sourceDurationMs", clip.sourceDurationMs); put("startMs", clip.startMs)
                    put("trimStartMs", clip.trimStartMs); put("trimEndMs", clip.trimEndMs)
                    put("speed", clip.speed.toDouble()); put("volume", clip.volume.toDouble())
                    put("rotation", clip.rotation); put("flipHorizontal", clip.flipHorizontal)
                    put("flipVertical", clip.flipVertical); put("brightness", clip.brightness.toDouble())
                    put("contrast", clip.contrast.toDouble()); put("saturation", clip.saturation.toDouble())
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
                        id = c.optString("id", UUID.randomUUID().toString()),
                        uri = c.getString("uri"),
                        kind = TrackKind.valueOf(c.optString("kind", "VIDEO")),
                        sourceDurationMs = c.optLong("sourceDurationMs"),
                        startMs = c.optLong("startMs"),
                        trimStartMs = c.optLong("trimStartMs"),
                        trimEndMs = c.optLong("trimEndMs"),
                        speed = c.optDouble("speed", 1.0).toFloat(),
                        volume = c.optDouble("volume", 1.0).toFloat(),
                        rotation = c.optInt("rotation"),
                        flipHorizontal = c.optBoolean("flipHorizontal"),
                        flipVertical = c.optBoolean("flipVertical"),
                        brightness = c.optDouble("brightness").toFloat(),
                        contrast = c.optDouble("contrast", 1.0).toFloat(),
                        saturation = c.optDouble("saturation", 1.0).toFloat(),
                        text = c.optString("text"),
                        textColor = c.optLong("textColor", 0xFFFFFFFF),
                        textSizeSp = c.optDouble("textSizeSp", 28.0).toFloat(),
                        animation = c.optString("animation", "None"),
                        transition = c.optString("transition", "None")
                    )
                }.getOrNull()
            }
            return EditorProject(
                id = json.optString("id", UUID.randomUUID().toString()),
                name = json.optString("name", "Untitled project"),
                aspectRatio = json.optString("aspectRatio", "9:16"),
                width = json.optInt("width", 1080),
                height = json.optInt("height", 1920),
                clips = clips,
                playheadMs = json.optLong("playheadMs")
            )
        }
    }
}

fun Uri.isVideo(mimeType: String?): Boolean =
    mimeType?.startsWith("video/") == true
