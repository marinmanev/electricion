package com.electricion.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.electricion.app.R
import com.electricion.app.data.ProjectStore

/** Start screen: apartments and the calculations tab. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(store: ProjectStore, tab: Int, onTab: (Int) -> Unit, onOpen: (String) -> Unit) {
    val bottomBar: @Composable () -> Unit = {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
            val colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.secondaryContainer)
            NavigationBarItem(
                selected = tab == 0,
                onClick = { onTab(0) },
                icon = { Text("🏠", fontSize = 20.sp) },
                label = { Text(stringResource(R.string.projects)) },
                colors = colors,
            )
            NavigationBarItem(
                selected = tab == 1,
                onClick = { onTab(1) },
                icon = { Text("🧮", fontSize = 20.sp) },
                label = { Text(stringResource(R.string.calc_title)) },
                colors = colors,
            )
        }
    }
    if (tab == 0) {
        ProjectListScreen(store = store, onOpen = onOpen, bottomBar = bottomBar)
    } else {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("⚡ " + stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                            Text(stringResource(R.string.calc_title), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        titleContentColor = Color.White,
                    ),
                )
            },
            bottomBar = bottomBar,
            containerColor = MaterialTheme.colorScheme.background,
        ) { padding ->
            CalculatorScreen(Modifier.fillMaxSize().padding(padding))
        }
    }
}
