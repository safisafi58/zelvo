package com.zelvo.editor.ui

import androidx.compose.runtime.*
import com.zelvo.editor.ui.screens.EditorScreen
import com.zelvo.editor.ui.screens.HomeScreen

@Composable
fun ZelvoApp() {
    var editing by remember { mutableStateOf(false) }
    if (editing) EditorScreen(onBack = { editing = false })
    else HomeScreen(onNewProject = { editing = true })
}
