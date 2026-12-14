package com.electricion.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.electricion.app.data.ProjectStore
import com.electricion.app.ui.EditorScreen
import com.electricion.app.ui.ProjectListScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = ProjectStore(applicationContext)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF1E3A5F),
                    secondary = Color(0xFFFFB300),
                    primaryContainer = Color(0xFFD6E4F5),
                ),
            ) {
                var openId by rememberSaveable { mutableStateOf<String?>(null) }
                val id = openId
                if (id == null) {
                    ProjectListScreen(store = store, onOpen = { openId = it })
                } else {
                    BackHandler { openId = null }
                    EditorScreen(store = store, projectId = id, onBack = { openId = null })
                }
            }
        }
    }
}
