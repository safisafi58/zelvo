package com.zelvo.editor.data.model

data class EditorProject(
    val id: String,
    val name: String,
    val aspectRatio: ProjectAspectRatio = ProjectAspectRatio.PORTRAIT,
    val clips: List<MediaClip> = emptyList()
)

enum class ProjectAspectRatio(val label: String) {
    PORTRAIT("9:16"), LANDSCAPE("16:9"), SQUARE("1:1"), FOUR_FIVE("4:5")
}

data class MediaClip(
    val id: String,
    val uri: String,
    val startMs: Long = 0L,
    val endMs: Long,
    val speed: Float = 1f,
    val rotationDegrees: Int = 0
)
