package com.elysifyre.runner.data

import android.content.Context
import android.util.Log
import com.elysifyre.runner.domain.TrafficStats
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate

/**
 * Traffic totals kept in `filesDir/stats.json` (docs/PLAN.md stage 12.7).
 *
 * One instance per process ([get]): the download service writes it and the screens read it, so
 * the numbers on screen follow the download without re-reading the file. [add] is called every
 * second by the service, so the file is only written every [SAVE_EVERY] samples and on [flush] —
 * a JSON write per second would be pure churn.
 */
class StatsStore private constructor(
    context: Context,
) {
    private val file = File(context.applicationContext.filesDir, "stats.json")
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    private var stats: TrafficStats = load()
    private var dirty = false
    private var sinceSave = 0

    private fun load(): TrafficStats =
        runCatching { json.decodeFromString<TrafficStats>(file.readText()) }
            .onFailure { if (file.exists()) Log.w(TAG, "could not read ${file.name}", it) }
            .getOrDefault(TrafficStats())

    /** The totals as of now. */
    fun current(): TrafficStats = stats

    /** Adds one sample; [today] is `yyyy-MM-dd` so a new day resets the daily counters. */
    fun add(
        downBytes: Long,
        upBytes: Long,
        today: String = LocalDate.now().toString(),
    ) {
        stats = stats.plus(downBytes, upBytes, today)
        dirty = true
        sinceSave++
        if (sinceSave >= SAVE_EVERY) flush()
    }

    /** Writes the file when something changed since the last write. */
    fun flush() {
        if (!dirty) return
        runCatching {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(json.encodeToString(TrafficStats.serializer(), stats))
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
            dirty = false
            sinceSave = 0
        }.onFailure { Log.w(TAG, "could not write ${file.name}", it) }
    }

    companion object {
        private const val TAG = "StatsStore"
        private const val SAVE_EVERY = 30

        @Volatile
        private var instance: StatsStore? = null

        /** The store for this process. */
        fun get(context: Context): StatsStore =
            instance ?: synchronized(this) {
                instance ?: StatsStore(context.applicationContext).also { instance = it }
            }
    }
}
