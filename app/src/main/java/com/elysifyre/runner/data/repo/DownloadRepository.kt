package com.elysifyre.runner.data.repo

import android.util.Log
import com.elysifyre.runner.data.DownloadFiles
import com.elysifyre.runner.data.aria2.Aria2RpcClient
import com.elysifyre.runner.domain.DownloadSnapshot
import com.elysifyre.runner.domain.DownloadStatus
import com.elysifyre.runner.domain.DownloadTask
import com.elysifyre.runner.domain.SpeedLimits
import com.elysifyre.runner.domain.TaskOptions
import com.elysifyre.runner.domain.TorrentFile
import com.elysifyre.runner.domain.TorrentFiles
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Maps one aria2 `tellStatus`-shaped JSON object to a [DownloadTask]. */
object Aria2TaskMapper {
    fun map(obj: JsonObject): DownloadTask {
        fun str(key: String): String = (obj[key] as? JsonPrimitive)?.content.orEmpty()

        fun num(key: String): Long = str(key).toLongOrNull() ?: 0L

        val files = obj["files"] as? JsonArray
        val first = files?.firstOrNull() as? JsonObject
        val filePath = (first?.get("path") as? JsonPrimitive)?.content.orEmpty()
        val uri =
            (
                (first?.get("uris") as? JsonArray)
                    ?.firstOrNull() as? JsonObject
            )?.let { (it["uri"] as? JsonPrimitive)?.content }.orEmpty()
        // A task that has not written a file yet — a paused download restored from the session,
        // or one that failed before the response headers arrived — has no path. The last URI
        // segment is what the file will be called, so show that before falling back to the GID.
        val uriName = if (uri.startsWith("magnet:")) "" else uri.substringBefore('?').substringAfterLast('/')
        val name = filePath.substringAfterLast('/').ifEmpty { uriName }.ifEmpty { str("gid") }

        return DownloadTask(
            gid = str("gid"),
            name = name,
            status = DownloadStatus.from(str("status")),
            totalLength = num("totalLength"),
            completedLength = num("completedLength"),
            downloadSpeed = num("downloadSpeed"),
            uploadSpeed = num("uploadSpeed"),
            dir = str("dir"),
            uri = uri,
            errorCode = str("errorCode").ifEmpty { null },
            errorMessage = str("errorMessage").ifEmpty { null },
            numConnections = num("connections").toInt(),
            isTorrent = obj.containsKey("bittorrent"),
            checksum = str("checksum"),
        )
    }
}

/**
 * Polls aria2 and publishes a merged [DownloadSnapshot] as a flow.
 *
 * aria2 is the only source of truth; this never keeps a second task list.
 */
class DownloadRepository(
    private val client: Aria2RpcClient,
) {
    /** One synchronous poll: active + waiting + stopped + global stats. */
    fun snapshot(): DownloadSnapshot {
        val active = runCatching { client.tellActive().map(Aria2TaskMapper::map) }.getOrDefault(emptyList())
        val waiting = runCatching { client.tellWaiting(0, 100).map(Aria2TaskMapper::map) }.getOrDefault(emptyList())
        val stoppedAll =
            runCatching { client.tellStopped(0, HISTORY_LIMIT + 1).map(Aria2TaskMapper::map) }
                .getOrDefault(emptyList())
        // `aria2.remove` on a running task leaves it in tellStopped as "removed". Runner shows
        // only complete and failed tasks, so those records are invisible — drop them instead
        // of letting them pile up in aria2's (capped) result list.
        stoppedAll
            .filter { it.status == DownloadStatus.Removed }
            .forEach { task ->
                runCatching { client.removeDownloadResult(task.gid) }
                    .onFailure { Log.w(TAG, "could not drop removed result ${task.gid}", it) }
            }
        val stopped = stoppedAll.filter { it.status != DownloadStatus.Removed }
        val stat = runCatching { client.getGlobalStat() }.getOrNull()
        val down = (stat?.get("downloadSpeed") as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L
        val up = (stat?.get("uploadSpeed") as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L
        // A download that changed state between the three calls above comes back twice; merge
        // keeps it in one section so the gid-keyed lists never see the same key.
        return DownloadSnapshot.merge(active, waiting, stopped, down, up)
    }

    /** The aria2 version from ``aria2.getVersion`` ("1.37.0"), or null when the engine is down. */
    fun engineVersion(): String? =
        runCatching { (client.getVersion()["version"] as? JsonPrimitive)?.content }
            .onFailure { Log.w(TAG, "getVersion failed", it) }
            .getOrNull()

    fun addUri(
        uri: String,
        options: TaskOptions = TaskOptions(),
    ): String = client.addUri(listOf(uri), options.toAria2Options())

    /** Adds a BitTorrent download from a `.torrent` file's base64 content. */
    fun addTorrent(
        torrentBase64: String,
        options: TaskOptions = TaskOptions(),
    ): String = client.addTorrent(torrentBase64, options.toAria2Options())

    /** Adds the downloads a Metalink document describes; returns the GIDs aria2 created. */
    fun addMetalink(metalinkBase64: String): List<String> = client.addMetalink(metalinkBase64)

    /**
     * Renames a download that has not finished yet.
     *
     * aria2 identifies a task by the path it writes to, so `aria2.changeOption(out=…)` is the
     * only supported rename. The bytes already on disk — the partial file and its `*.aria2`
     * control file — are renamed first, so the download resumes instead of starting over.
     * Only waiting/paused single-file downloads are handled: a torrent's file names come from
     * the torrent itself, and changing an option of an *active* download restarts it.
     */
    fun rename(
        task: DownloadTask,
        newName: String,
    ): Boolean {
        if (task.isTorrent) return false
        if (task.status != DownloadStatus.Waiting && task.status != DownloadStatus.Paused) return false
        val target = newName.trim()
        if (!DownloadFiles.isValidName(target)) return false
        if (target == task.name) return true
        if (!DownloadFiles.renamePartial(task.dir, task.name, target)) return false
        try {
            client.changeOption(task.gid, mapOf("out" to target))
        } catch (e: Exception) {
            // Put the bytes back under the old name so the task can still resume.
            DownloadFiles.renamePartial(task.dir, target, task.name)
            throw e
        }
        return true
    }

    /**
     * Starts a failed task again.
     *
     * aria2 keeps the old `error` record in tellStopped, so it is dropped first and the
     * original URI is added as a fresh download — otherwise the failed row would stay
     * next to the new one.
     */
    fun retry(
        task: DownloadTask,
        options: TaskOptions = TaskOptions(),
    ): String {
        runCatching { client.removeDownloadResult(task.gid) }
            .onFailure { Log.w(TAG, "could not drop the failed record ${task.gid}", it) }
        return client.addUri(listOf(task.uri), options.toAria2Options())
    }

    fun pause(gid: String) = client.pause(gid)

    fun unpause(gid: String) = client.unpause(gid)

    /**
     * The files a torrent/magnet currently lists, in aria2's 1-based order.
     *
     * A magnet link has no file list until aria2 has fetched the metadata (`bittorrent.metadata`
     * becomes true); the caller polls this to fill the file picker. Blocking (RPC).
     */
    fun torrentFiles(gid: String): TorrentFiles {
        val obj = client.tellStatus(gid)
        val files =
            (obj["files"] as? JsonArray).orEmpty().mapIndexedNotNull { index, element ->
                val file = element as? JsonObject ?: return@mapIndexedNotNull null
                val path = (file["path"] as? JsonPrimitive)?.content.orEmpty()
                val length = ((file["length"] as? JsonPrimitive)?.content ?: "0").toLongOrNull() ?: 0L
                TorrentFile(index + 1, path, length)
            }
        val metadata = (obj["bittorrent"] as? JsonObject)?.get("metadata")?.let { (it as JsonPrimitive).content }
        return TorrentFiles(files = files, metadataReady = metadata == "true")
    }

    /**
     * Removes the files of a torrent that were not selected.
     *
     * aria2's `select-file` only decides what is downloaded; the rest stay on disk as
     * zero-length placeholders. `bt-remove-unselected-file` is the option that deletes them and
     * it can only be set on a torrent after its metadata is known — so this is a separate call
     * made once the user has picked files. Blocking (RPC).
     */
    fun removeUnselectedTorrentFiles(gid: String): Boolean =
        runCatching {
            client.changeOption(gid, mapOf("bt-remove-unselected-file" to "true"))
            true
        }.getOrDefault(false)

    /** Changes options on a running/waiting task (`aria2.changeOption`); answers `OK`. Blocking. */
    fun changeOption(
        gid: String,
        options: Map<String, String>,
    ): String = client.changeOption(gid, options)

    fun remove(gid: String) = client.remove(gid)

    /**
     * Removes a finished task from the result list.
     *
     * A `complete` task is not an active download any more, so `aria2.remove`
     * fails with "Active Download not found for GID#…"; `removeDownloadResult`
     * is the call that works for it.
     */
    fun removeCompleted(gid: String) = client.removeDownloadResult(gid)

    /**
     * Drops several finished/failed records at once (the "clear" actions on both lists).
     * Returns how many aria2 accepted; a failure on one GID does not stop the rest.
     */
    fun removeCompleted(gids: List<String>): Int =
        gids.count { gid ->
            runCatching { client.removeDownloadResult(gid) }
                .onFailure { Log.w(TAG, "could not drop the result of $gid", it) }
                .isSuccess
        }

    fun pauseAll() = client.pauseAll()

    /**
     * Pushes the global limits to a running engine (`aria2.changeGlobalOption`), so a new
     * speed cap or parallel count applies to the downloads already in flight.
     *
     * [speedLimitKb] of 0 means unlimited — aria2 spells that as `0`.
     */
    fun applyLimits(
        speedLimitKb: Int,
        maxConcurrent: Int,
    ) {
        client.changeGlobalOption(
            mapOf(
                "max-overall-download-limit" to SpeedLimits.aria2Value(speedLimitKb),
                "max-concurrent-downloads" to maxConcurrent.toString(),
            ),
        )
    }

    fun unpauseAll() = client.unpauseAll()

    /**
     * Moves a waiting download one place in the queue (`aria2.changePosition` `POS_CUR` ±1).
     * aria2 only reorders waiting downloads; anything else answers an error.
     */
    fun moveInQueue(
        gid: String,
        delta: Int,
    ): Int = client.changePosition(gid, delta, "POS_CUR")

    /** Moves a waiting download to the front of the queue (`aria2.changePosition` `POS_SET` 0). */
    fun moveToTop(gid: String): Int = client.changePosition(gid, 0, "POS_SET")

    /**
     * Caps one download on top of the global cap (`aria2.changeOption` `max-download-limit`).
     * 0 removes the per-task cap — aria2 spells that as `0`.
     */
    fun setTaskSpeedLimit(
        gid: String,
        kbps: Int,
    ) {
        client.changeOption(gid, mapOf("max-download-limit" to SpeedLimits.aria2Value(kbps)))
    }

    /** The per-task cap in KB/s as aria2 reports it (`0` = none), or null when unavailable. */
    fun taskSpeedLimitKb(gid: String): Int? {
        val option =
            runCatching {
                (client.getOption(gid)["max-download-limit"] as? JsonPrimitive)?.content
            }.onFailure { Log.w(TAG, "getOption failed for $gid", it) }
                .getOrNull()
        return option?.let { SpeedLimits.kbPerSecond(it) }
    }

    companion object {
        /** How many finished / failed records the app keeps; the service trims the rest. */
        const val HISTORY_LIMIT = 200

        private const val TAG = "DownloadRepository"
    }
}
