package com.elysifyre.runner.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Runner's own preferences — the switches that are about the app, not about aria2.
 *
 * aria2's runtime settings (port, secret, limits) live in [com.elysifyre.runner.data.aria2.Aria2Settings];
 * these are the ones the UI toggles and the service reads back.
 */
class AppPrefs(
    context: Context,
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("runner", Context.MODE_PRIVATE)

    /** One notification per running download, on top of the single summary one. */
    var taskNotifications: Boolean
        get() = prefs.getBoolean(KEY_TASK_NOTIFICATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_TASK_NOTIFICATIONS, value).apply()

    /** Retry network failures automatically (up to 3 tries, growing wait); on by default. */
    var autoRetry: Boolean
        get() = prefs.getBoolean(KEY_AUTO_RETRY, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_RETRY, value).apply()

    private companion object {
        const val KEY_TASK_NOTIFICATIONS = "task_notifications"
        const val KEY_AUTO_RETRY = "auto_retry"
    }
}
