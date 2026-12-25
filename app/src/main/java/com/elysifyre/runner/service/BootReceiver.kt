package com.elysifyre.runner.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.elysifyre.runner.data.RunnerEngine

/**
 * Brings unfinished downloads back after a reboot.
 *
 * Only starts the service when aria2's session file still lists downloads from the last run —
 * an empty session does nothing, so a phone that was rebooted with nothing to resume shows no
 * notification. Android 15+ may refuse a `dataSync` foreground service from a boot broadcast;
 * the start is best-effort and a refusal is only logged.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        RunnerEngine.init(context)
        val hasSession = RunnerEngine.processManager.hasSavedSession()
        Log.i(TAG, "boot received, saved session=$hasSession")
        if (!hasSession) return
        runCatching { DownloadService.start(context) }
            .onFailure { Log.w(TAG, "could not start the service at boot", it) }
    }

    private companion object {
        const val TAG = "BootReceiver"
    }
}
