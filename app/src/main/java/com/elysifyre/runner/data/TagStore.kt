package com.elysifyre.runner.data

import android.content.Context
import android.util.Log
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** The app's own small state file: gid → tag and gid → first-seen time (docs/PLAN.md §9.3 decision 16). */
@Serializable
private data class RunnerState(
    val tags: Map<String, String> = emptyMap(),
    val addedAt: Map<String, Long> = emptyMap(),
)

/**
 * Tags a user put on downloads, kept in `filesDir/runner-state.json`.
 *
 * aria2 stays the source of truth for the tasks themselves; this only remembers which tag the
 * user attached to a gid. Tags of tasks aria2 no longer knows about are dropped by [prune].
 */
class TagStore(
    context: Context,
) {
    private val file = File(context.applicationContext.filesDir, "runner-state.json")
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    private var state: RunnerState = load()

    private fun load(): RunnerState =
        runCatching { json.decodeFromString<RunnerState>(file.readText()) }
            .onFailure { if (file.exists()) Log.w(TAG, "could not read ${file.name}", it) }
            .getOrDefault(RunnerState())

    /** Every gid → tag pair. */
    fun all(): Map<String, String> = state.tags

    /** The tag of [gid], or null when it has none. */
    fun tagOf(gid: String): String? = state.tags[gid]

    /** Sets (or clears, with a blank value) the tag of [gid] and writes the file. */
    fun setTag(
        gid: String,
        tag: String,
    ) {
        val value = tag.trim()
        state =
            if (value.isEmpty()) {
                state.copy(tags = state.tags - gid)
            } else {
                state.copy(tags = state.tags + (gid to value))
            }
        save()
    }

    /** When [gid] was first seen (epoch ms), or 0 when unknown. */
    fun addedAt(gid: String): Long = state.addedAt[gid] ?: 0L

    /** Records [gids] seen at [nowMs]; a gid that is already known keeps its time. */
    fun rememberSeen(
        gids: List<String>,
        nowMs: Long,
    ) {
        val fresh = gids.filter { it !in state.addedAt }
        if (fresh.isEmpty()) return
        state = state.copy(addedAt = state.addedAt + fresh.associateWith { nowMs })
        save()
    }

    /** Drops tags and times whose gid is no longer in [liveGids]; writes only when something changed. */
    fun prune(liveGids: Set<String>) {
        val tags = state.tags.filterKeys { it in liveGids }
        val times = state.addedAt.filterKeys { it in liveGids }
        if (tags.size == state.tags.size && times.size == state.addedAt.size) return
        state = RunnerState(tags = tags, addedAt = times)
        save()
    }

    /** Writes through a temp file so a crash mid-write cannot leave half a JSON document. */
    private fun save() {
        runCatching {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(json.encodeToString(RunnerState.serializer(), state))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        }.onFailure { Log.w(TAG, "could not write ${file.name}", it) }
    }

    private companion object {
        const val TAG = "TagStore"
    }
}
