package com.electricion.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.electricion.app.data.ProjectStore
import com.electricion.app.ui.EditorScreen
import com.electricion.app.ui.ElectricionTheme
import com.electricion.app.ui.HomeScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = ProjectStore(applicationContext)
        setContent {
            ElectricionTheme {
                var openId by rememberSaveable { mutableStateOf<String?>(null) }
                var homeTab by rememberSaveable { mutableIntStateOf(0) }
                val id = openId
                if (id == null) {
                    HomeScreen(store = store, tab = homeTab, onTab = { homeTab = it }, onOpen = { openId = it })
                } else {
                    BackHandler { openId = null }
                    EditorScreen(store = store, projectId = id, onBack = { openId = null })
                }
            }
        }
    }
}
