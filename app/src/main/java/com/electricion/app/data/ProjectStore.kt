package com.electricion.app.data

import android.content.Context
import com.electricion.app.model.Project
import kotlinx.serialization.json.Json
import java.io.File

/** Saves each apartment project as a JSON file in the app's private storage. */
class ProjectStore(context: Context) {
    private val dir = File(context.filesDir, "projects").apply { mkdirs() }
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun file(id: String) = File(dir, "$id.json")

    fun list(): List<Project> =
        dir.listFiles { f -> f.extension == "json" }
            ?.mapNotNull { f -> runCatching { json.decodeFromString<Project>(f.readText()) }.getOrNull() }
            ?.sortedByDescending { it.updatedAt }
            ?: emptyList()

    fun load(id: String): Project? =
        file(id).takeIf { it.exists() }?.let { runCatching { json.decodeFromString<Project>(it.readText()) }.getOrNull() }

    fun save(project: Project) {
        val tmp = File(dir, "${project.id}.tmp")
        tmp.writeText(json.encodeToString(Project.serializer(), project))
        tmp.renameTo(file(project.id))
    }

    fun toJson(project: Project): String = json.encodeToString(Project.serializer(), project)

    /** Reads a project file shared from another phone. It gets a new id so it never replaces an existing project. */
    fun importJson(text: String): Project? =
        runCatching { json.decodeFromString(Project.serializer(), text) }.getOrNull()
            ?.copy(id = com.electricion.app.model.newId(), updatedAt = System.currentTimeMillis())
            ?.also { save(it) }

    fun delete(id: String) {
        file(id).delete()
    }
}
