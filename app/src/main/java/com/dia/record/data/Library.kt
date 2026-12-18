package com.dia.record.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Folder(val id: String, val name: String)

data class Recording(
    val id: String,
    val fileName: String,
    val title: String,
    val createdAt: Long,
    val durationMs: Long,
    val format: AudioFormatType,
    val sampleRate: Int,
    val channels: Int,
    val deviceName: String,
    val folderId: String? = null,
    val note: String = "",
    val transcript: String = "",
    /** Чем расшифровано: "groq:<модель>" или "vosk:<язык>"; пусто — не расшифровано. */
    val transcriptSource: String = "",
)

data class LibraryState(val folders: List<Folder> = emptyList(), val recordings: List<Recording> = emptyList())

/**
 * Записи и папки. Аудио лежит одним списком в Android/data/<app>/files/Recordings,
 * а папки, заметки и расшифровки хранятся в library.json рядом: так перенос записи
 * между папками не трогает сам файл.
 */
class Library(context: Context) {
    val audioDir: File = File(context.getExternalFilesDir(null) ?: context.filesDir, "Recordings").apply { mkdirs() }
    private val indexFile = File(context.filesDir, "library.json")
    private val _state = MutableStateFlow(load())
    val state: StateFlow<LibraryState> = _state.asStateFlow()

    fun file(r: Recording) = File(audioDir, r.fileName)

    fun get(id: String) = _state.value.recordings.firstOrNull { it.id == id }

    @Synchronized
    fun add(r: Recording) = mutate { it.copy(recordings = listOf(r) + it.recordings) }

    @Synchronized
    fun update(id: String, block: (Recording) -> Recording) = mutate { s ->
        s.copy(recordings = s.recordings.map { if (it.id == id) block(it) else it })
    }

    @Synchronized
    fun delete(id: String) {
        get(id)?.let { file(it).delete() }
        mutate { s -> s.copy(recordings = s.recordings.filterNot { it.id == id }) }
    }

    @Synchronized
    fun addFolder(name: String): Folder {
        val f = Folder(UUID.randomUUID().toString(), name.trim())
        mutate { it.copy(folders = it.folders + f) }
        return f
    }

    @Synchronized
    fun renameFolder(id: String, name: String) = mutate { s ->
        s.copy(folders = s.folders.map { if (it.id == id) it.copy(name = name.trim()) else it })
    }

    /** Удаляет только папку: её записи остаются, просто без папки. */
    @Synchronized
    fun deleteFolder(id: String) = mutate { s ->
        s.copy(
            folders = s.folders.filterNot { it.id == id },
            recordings = s.recordings.map { if (it.folderId == id) it.copy(folderId = null) else it },
        )
    }

    private fun mutate(block: (LibraryState) -> LibraryState) {
        val next = block(_state.value)
        _state.value = next
        save(next)
    }

    private fun load(): LibraryState {
        if (!indexFile.exists()) return LibraryState()
        return runCatching {
            val root = JSONObject(indexFile.readText())
            val folders = root.optJSONArray("folders").objects().map { Folder(it.getString("id"), it.getString("name")) }
            val recs = root.optJSONArray("recordings").objects().mapNotNull { o ->
                Recording(
                    id = o.getString("id"),
                    fileName = o.getString("file"),
                    title = o.optString("title"),
                    createdAt = o.getLong("createdAt"),
                    durationMs = o.optLong("durationMs"),
                    format = runCatching { AudioFormatType.valueOf(o.getString("format")) }.getOrDefault(AudioFormatType.M4A),
                    sampleRate = o.optInt("sampleRate", 44100),
                    channels = o.optInt("channels", 1),
                    deviceName = o.optString("device"),
                    folderId = o.optString("folderId").ifEmpty { null },
                    note = o.optString("note"),
                    transcript = o.optString("transcript"),
                    transcriptSource = o.optString("transcriptSource"),
                ).takeIf { File(audioDir, it.fileName).exists() }
            }
            LibraryState(folders, recs.sortedByDescending { it.createdAt })
        }.getOrDefault(LibraryState())
    }

    private fun save(s: LibraryState) {
        val root = JSONObject()
        root.put("folders", JSONArray().apply {
            s.folders.forEach { put(JSONObject().put("id", it.id).put("name", it.name)) }
        })
        root.put("recordings", JSONArray().apply {
            s.recordings.forEach { r ->
                put(
                    JSONObject()
                        .put("id", r.id).put("file", r.fileName).put("title", r.title)
                        .put("createdAt", r.createdAt).put("durationMs", r.durationMs)
                        .put("format", r.format.name).put("sampleRate", r.sampleRate)
                        .put("channels", r.channels).put("device", r.deviceName)
                        .put("folderId", r.folderId ?: "").put("note", r.note)
                        .put("transcript", r.transcript).put("transcriptSource", r.transcriptSource)
                )
            }
        })
        // Пишем во временный файл и переименовываем, чтобы сбой посреди записи не обнулил библиотеку.
        val tmp = File(indexFile.path + ".tmp")
        tmp.writeText(root.toString())
        tmp.renameTo(indexFile)
    }
}

private fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).map { getJSONObject(it) }
