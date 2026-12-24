package com.elysifyre.runner.data.aria2

import android.content.Context
import android.util.Log
import java.io.File

/**
 * Locates the aria2c executable shipped inside the APK.
 *
 * aria2c is packaged as `jniLibs/<abi>/libaria2c.so` so Android extracts it
 * into `nativeLibraryDir` (the only directory from which an app may execute a
 * file on Android 11+ — the W^X rule). See docs/PLAN.md §4 rule 10.
 */
class Aria2BinaryProvider(
    private val context: Context,
) {
    /** Absolute path of the extracted binary, or null when it is not there. */
    fun binaryFile(): File? {
        val dir = context.applicationInfo.nativeLibraryDir ?: return null
        val file = File(dir, BINARY_NAME)
        return file.takeIf { it.isFile && it.canExecute() }
    }

    /**
     * Runs `aria2c --version` and returns true when it prints a version banner.
     * This is the smoke test the engine runs before it trusts the binary.
     */
    fun probe(): Boolean {
        val file = binaryFile() ?: return false
        return runCatching {
            val process =
                ProcessBuilder(file.absolutePath, "--version")
                    .redirectErrorStream(true)
                    .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            val ok = process.waitFor() == 0 && output.contains("aria2 version")
            if (!ok) Log.w(TAG, "aria2c probe failed: exit=${process.exitValue()} out=$output")
            ok
        }.getOrElse {
            Log.w(TAG, "aria2c probe threw", it)
            false
        }
    }

    companion object {
        private const val TAG = "Aria2Binary"
        const val BINARY_NAME = "libaria2c.so"
    }
}
