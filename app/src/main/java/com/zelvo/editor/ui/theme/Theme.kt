package com.zelvo.editor.ui.theme

import androidx.compose.runtime.Composable

@Composable
fun ZelvoTheme(content: @Composable () -> Unit) {
    // Custom dark palette is applied by Zelvo surfaces; no Material theme is installed.
    content()
}
