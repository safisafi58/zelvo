package com.zelvo.editor.ui.viewmodel

import androidx.lifecycle.ViewModel
import com.zelvo.editor.data.model.EditorProject
import com.zelvo.editor.data.model.ProjectAspectRatio
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class EditorUiState(
    val project: EditorProject = EditorProject(UUID.randomUUID().toString(), "Untitled project"),
    val isExporting: Boolean = false,
    val exportProgress: Float = 0f,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false
)

class EditorViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    fun setAspectRatio(ratio: ProjectAspectRatio) {
        _uiState.value = _uiState.value.copy(project = _uiState.value.project.copy(aspectRatio = ratio))
    }
}
