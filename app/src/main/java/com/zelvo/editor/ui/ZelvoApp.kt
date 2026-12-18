package com.zelvo.editor.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zelvo.editor.ui.screens.EditorScreen
import com.zelvo.editor.ui.screens.HomeScreen
import com.zelvo.editor.ui.viewmodel.EditorViewModel

@Composable
fun ZelvoApp() {
    val context = LocalContext.current
    val viewModel: EditorViewModel = viewModel()
    val state by viewModel.uiState.collectAsState()
    var editing by remember { mutableStateOf(false) }

    val mediaPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.addMedia(uri)
        }
        if (uris.isNotEmpty()) editing = true
    }

    val audioPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.addAudio(uri)
            editing = true
        }
    }

    if (editing) {
        EditorScreen(
            state = state,
            onBack = { editing = false },
            onImportMedia = {
                mediaPicker.launch(arrayOf("video/*", "image/*"))
            },
            onImportAudio = { audioPicker.launch(arrayOf("audio/*")) },
            onAction = viewModel::perform
        )
    } else {
        HomeScreen(
            projects = state.savedProjectNames,
            onNewProject = { viewModel.newProject(); editing = true },
            onOpenProject = { name -> viewModel.openProject(name); editing = true },
            onImport = { mediaPicker.launch(arrayOf("video/*", "image/*")) },
            onProjectAction = viewModel::manageProject
        )
    }
}
