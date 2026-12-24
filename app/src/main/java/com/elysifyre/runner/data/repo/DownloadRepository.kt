package com.elysifyre.runner.data.repo

import com.elysifyre.runner.data.aria2.Aria2RpcClient
import com.elysifyre.runner.domain.DownloadSnapshot
import com.elysifyre.runner.domain.DownloadStatus
import com.elysifyre.runner.domain.DownloadTask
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
        val name = filePath.substringAfterLast('/').ifEmpty { str("gid") }
        val uri =
            (
                (first?.get("uris") as? JsonArray)
                    ?.firstOrNull() as? JsonObject
            )?.let { (it["uri"] as? JsonPrimitive)?.content }.orEmpty()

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
        val stopped = runCatching { client.tellStopped(0, 100).map(Aria2TaskMapper::map) }.getOrDefault(emptyList())
        val stat = runCatching { client.getGlobalStat() }.getOrNull()
        val down = (stat?.get("downloadSpeed") as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L
        val up = (stat?.get("uploadSpeed") as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L
        return DownloadSnapshot(active, waiting, stopped, down, up)
    }

    fun addUri(uri: String): String = client.addUri(listOf(uri))

    fun pause(gid: String) = client.pause(gid)

    fun unpause(gid: String) = client.unpause(gid)

    fun remove(gid: String) = client.remove(gid)

    /**
     * Removes a finished task from the result list.
     *
     * A `complete` task is not an active download any more, so `aria2.remove`
     * fails with "Active Download not found for GID#…"; `removeDownloadResult`
     * is the call that works for it.
     */
    fun removeCompleted(gid: String) = client.removeDownloadResult(gid)

    fun pauseAll() = client.pauseAll()

    fun unpauseAll() = client.unpauseAll()
}
