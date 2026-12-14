package com.electricion.app.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.electricion.app.R
import com.electricion.app.data.ProjectStore
import com.electricion.app.model.Project

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectListScreen(store: ProjectStore, onOpen: (String) -> Unit) {
    var projects by remember { mutableStateOf(store.list()) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Project?>(null) }
    val context = LocalContext.current
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
        val p = text?.let { store.importJson(it) }
        if (p == null) {
            Toast.makeText(context, R.string.import_failed, Toast.LENGTH_LONG).show()
        } else {
            projects = store.list()
            Toast.makeText(context, context.getString(R.string.imported, p.name), Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.projects)) },
                actions = {
                    TextButton(onClick = { importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }) {
                        Text(stringResource(R.string.import_project), color = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White,
                ),
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.new_project))
            }
        },
    ) { padding ->
        if (projects.isEmpty()) {
            Text(stringResource(R.string.no_projects), Modifier.padding(padding).padding(24.dp))
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                items(projects, key = { it.id }) { p ->
                    ListItem(
                        modifier = Modifier.fillMaxWidth().clickable { onOpen(p.id) },
                        headlineContent = { Text(p.name) },
                        supportingContent = {
                            Text(stringResource(R.string.summary_line, p.rooms.size, p.pins.size, p.circuits.size))
                        },
                        trailingContent = {
                            IconButton(onClick = { deleting = p }) {
                                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
                            }
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    if (creating) {
        TextInputDialog(
            title = stringResource(R.string.new_project),
            initial = "",
            onDismiss = { creating = false },
            onOk = { name ->
                val p = Project(name = name)
                store.save(p)
                creating = false
                onOpen(p.id)
            },
        )
    }
    deleting?.let { p ->
        ConfirmDialog(
            text = stringResource(R.string.delete_confirm, p.name),
            onDismiss = { deleting = null },
            onConfirm = {
                store.delete(p.id)
                projects = store.list()
                deleting = null
            },
        )
    }
}
