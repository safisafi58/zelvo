package com.zelvo.editor.ui.screens

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

@Stable
class TimelineState(initialPixelsPerSecond: Float = 90f) {
    var positionMs by mutableLongStateOf(0L)
    private var scaleState by mutableFloatStateOf(initialPixelsPerSecond.coerceIn(10f, 500f))
    var pixelsPerSecond: Float
        get() = scaleState
        set(value) { scaleState = value.coerceIn(10f, 500f) }
    var scrollPx by mutableFloatStateOf(0f)
    var isUserSeeking by mutableStateOf(false)
    val pixelsPerMs: Float get() = pixelsPerSecond / 1000f
    fun timeToPixels(timeMs: Long): Float = timeMs.coerceAtLeast(0L) * pixelsPerMs
    fun pixelsToTime(pixels: Float): Long = (pixels.coerceAtLeast(0f) / pixelsPerMs).toLong()
}
