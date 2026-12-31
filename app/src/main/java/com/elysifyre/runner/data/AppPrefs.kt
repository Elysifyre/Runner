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

    /**
     * Which COUI colour scheme the app follows (docs/DESIGN.md §2): one of
     * `system`, `light`, `dark`, `monet-system`, `monet-light`, `monet-dark`.
     */
    var colorMode: String
        get() = prefs.getString(KEY_COLOR_MODE, COLOR_SYSTEM) ?: COLOR_SYSTEM
        set(value) = prefs.edit().putString(KEY_COLOR_MODE, value).apply()

    /** The list density of the task cards (docs/DESIGN.md §5.2): `standard` or `compact`. */
    var listDensity: String
        get() = prefs.getString(KEY_LIST_DENSITY, DENSITY_STANDARD) ?: DENSITY_STANDARD
        set(value) = prefs.edit().putString(KEY_LIST_DENSITY, value).apply()

    /**
     * ColourOS dark style (docs/DESIGN.md §5.5): `follow`, `enhanced`, `medium` or `gentle`.
     * `follow` keeps the platform style where there is one (COUI's `DarkStyle?` = null).
     */
    var darkStyle: String
        get() = prefs.getString(KEY_DARK_STYLE, DARK_STYLE_FOLLOW) ?: DARK_STYLE_FOLLOW
        set(value) = prefs.edit().putString(KEY_DARK_STYLE, value).apply()

    /** Whether press/appear animations play (docs/DESIGN.md §6); on by default. */
    var animations: Boolean
        get() = prefs.getBoolean(KEY_ANIMATIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_ANIMATIONS, value).apply()

    companion object {
        const val COLOR_SYSTEM = "system"
        const val COLOR_LIGHT = "light"
        const val COLOR_DARK = "dark"
        const val COLOR_MONET_SYSTEM = "monet-system"
        const val COLOR_MONET_LIGHT = "monet-light"
        const val COLOR_MONET_DARK = "monet-dark"
        const val DENSITY_STANDARD = "standard"
        const val DENSITY_COMPACT = "compact"
        const val DARK_STYLE_FOLLOW = "follow"
        const val DARK_STYLE_ENHANCED = "enhanced"
        const val DARK_STYLE_MEDIUM = "medium"
        const val DARK_STYLE_GENTLE = "gentle"

        /** Every dark style, in the order the appearance setting lists them. */
        val DARK_STYLES = listOf(DARK_STYLE_FOLLOW, DARK_STYLE_ENHANCED, DARK_STYLE_MEDIUM, DARK_STYLE_GENTLE)

        /** Every colour mode, in the order the appearance setting lists them. */
        val COLOR_MODES =
            listOf(COLOR_SYSTEM, COLOR_LIGHT, COLOR_DARK, COLOR_MONET_SYSTEM, COLOR_MONET_LIGHT, COLOR_MONET_DARK)

        private const val KEY_TASK_NOTIFICATIONS = "task_notifications"
        private const val KEY_AUTO_RETRY = "auto_retry"
        private const val KEY_COLOR_MODE = "color_mode"
        private const val KEY_LIST_DENSITY = "list_density"
        private const val KEY_ANIMATIONS = "animations"
        private const val KEY_DARK_STYLE = "dark_style"
    }
}
