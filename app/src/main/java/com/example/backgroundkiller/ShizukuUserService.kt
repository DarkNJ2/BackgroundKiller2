package com.example.backgroundkiller

import android.os.RemoteException
import androidx.annotation.Keep

/** Runs with Shizuku's shell (ADB) identity. */
class ShizukuUserService : IBackgroundService.Stub() {
    @Keep
    @Throws(RemoteException::class)
    override fun forceStopPackages(packageNames: Array<out String>): String {
        val output = StringBuilder()
        for (pkg in packageNames) {
            // Strict package-name validation prevents shell injection.
            if (!pkg.matches(Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+"))) {
                output.append("SKIP ").append(pkg).append("\n")
                continue
            }
            try {
                val process = ProcessBuilder("sh", "-c", "am force-stop --user 0 '$pkg'")
                    .redirectErrorStream(true).start()
                val text = process.inputStream.bufferedReader().readText()
                val code = process.waitFor()
                output.append(if (code == 0) "OK " else "ERR ")
                    .append(pkg).append(if (text.isNotBlank()) ": $text" else "").append("\n")
            } catch (t: Throwable) {
                output.append("ERR ").append(pkg).append(": ").append(t.message).append("\n")
            }
        }
        return output.toString()
    }
}
