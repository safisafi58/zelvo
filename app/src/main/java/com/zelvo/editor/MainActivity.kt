package com.zelvo.editor

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.zelvo.editor.ui.ZelvoApp
import com.zelvo.editor.ui.theme.ZelvoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ZelvoTheme { ZelvoApp() } }
    }
}
