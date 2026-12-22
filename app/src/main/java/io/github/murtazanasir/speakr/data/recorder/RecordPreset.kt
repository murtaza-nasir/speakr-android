package io.github.murtazanasir.speakr.data.recorder

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

private val json = Json { ignoreUnknownKeys = true }

/** What a recording started from a widget is saved with. */
@Serializable
data class RecordPreset(
    val name: String = "",
    val tagIds: List<Long> = emptyList(),
    val folderId: Long? = null,
    val language: String = "",
    val uploadOnStop: Boolean = true,
) {
    fun toJson(): String = json.encodeToString(this)

    companion object {
        fun fromJson(text: String?): RecordPreset? =
            text?.let { runCatching { json.decodeFromString<RecordPreset>(it) }.getOrNull() }
    }
}

/** The presets of the placed home screen widgets, by widget id. */
class WidgetPresets(context: Context) {
    private val store = context.getSharedPreferences("record_widgets", Context.MODE_PRIVATE)

    operator fun get(widgetId: Int): RecordPreset? = RecordPreset.fromJson(store.getString("$widgetId", null))

    operator fun set(widgetId: Int, preset: RecordPreset) = store.edit().putString("$widgetId", preset.toJson()).apply()

    fun remove(widgetId: Int) = store.edit().remove("$widgetId").apply()

    fun move(oldId: Int, newId: Int) {
        val text = store.getString("$oldId", null) ?: return
        store.edit().remove("$oldId").putString("$newId", text).apply()
    }
}

/** A finished recording that has been neither queued for upload nor discarded. */
@Serializable
data class PendingClip(
    val path: String,
    val durationSec: Double,
    val preset: RecordPreset? = null,
    /** False while the recording is only on its way into the upload queue. */
    val review: Boolean = true,
)

/** Finished recordings waiting for review, kept on disk so that they survive the end of the process. */
class PendingClips(context: Context) {
    private val store = context.getSharedPreferences("pending_clips", Context.MODE_PRIVATE)
    private val _clips = MutableStateFlow(load())
    val clips: StateFlow<List<PendingClip>> = _clips.asStateFlow()

    private fun load(): List<PendingClip> = store.getString("clips", null)
        ?.let { runCatching { json.decodeFromString<List<PendingClip>>(it) }.getOrNull() }
        .orEmpty()
        .filter { File(it.path).exists() }

    @Synchronized
    fun add(clip: PendingClip) = save(_clips.value.filter { it.path != clip.path } + clip)

    @Synchronized
    fun remove(path: String) = save(_clips.value.filter { it.path != path })

    private fun save(clips: List<PendingClip>) {
        store.edit().putString("clips", json.encodeToString(clips)).commit()
        _clips.value = clips
    }
}
