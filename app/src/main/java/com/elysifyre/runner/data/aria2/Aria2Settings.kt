package com.elysifyre.runner.data.aria2

import android.content.Context
import android.content.SharedPreferences

/**
 * Persisted aria2 runtime settings: the RPC port, the secret and the last
 * session file path. Generated once and kept stable so a restarted engine
 * can be re-attached with the same credentials.
 */
class Aria2Settings(
    context: Context,
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("aria2", Context.MODE_PRIVATE)

    val rpcPort: Int
        get() = prefs.getInt(KEY_PORT, 0).takeIf { it > 0 } ?: newPort()

    val rpcSecret: String
        get() = prefs.getString(KEY_SECRET, null) ?: newSecret()

    fun sessionFile(dir: String): String = "$dir/aria2.session"

    private fun newPort(): Int {
        // High, ephemeral-range port. Kept stable after the first pick.
        val port = (41000..49000).random()
        prefs.edit().putInt(KEY_PORT, port).apply()
        return port
    }

    private fun newSecret(): String {
        val secret = (1..32).map { (('a'..'z') + ('A'..'Z') + ('0'..'9')).random() }.joinToString("")
        prefs.edit().putString(KEY_SECRET, secret).apply()
        return secret
    }

    private companion object {
        const val KEY_PORT = "rpc_port"
        const val KEY_SECRET = "rpc_secret"
    }
}
