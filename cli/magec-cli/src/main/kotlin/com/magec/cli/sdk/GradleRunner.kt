package com.magec.cli.sdk

import java.io.File

/**
 * Single entry point for running Gradle tasks in generated projects.
 *
 * Replaces the three ad-hoc ProcessBuilder sites (build/run/test): output is
 * always captured for error mapping, and optionally streamed line-by-line so
 * long builds show progress instead of silence.
 */
object GradleRunner {

    data class Result(val exitCode: Int, val output: String, val timedOut: Boolean = false) {
        val success: Boolean get() = exitCode == 0 && !timedOut
    }

    /**
     * Wall-clock limit for a Gradle invocation. A hung daemon would otherwise
     * block the CLI forever; overridable with `MAGEC_BUILD_TIMEOUT` (seconds,
     * `0` disables).
     */
    val timeoutSeconds: Long =
        System.getenv("MAGEC_BUILD_TIMEOUT")?.toLongOrNull()?.coerceAtLeast(0L) ?: 900L

    fun run(
        vararg args: String,
        projectDir: File,
        env: Map<String, String> = SdkManager.gradleEnvironment(),
        onLine: ((String) -> Unit)? = null,
        timeoutSeconds: Long = this.timeoutSeconds,
    ): Result {
        val pb = ProcessBuilder("./gradlew", *args, "--no-configuration-cache")
            .directory(projectDir)
            .redirectErrorStream(true)
        pb.environment().putAll(env)

        val process = pb.start()
        var timedOut = false
        val watchdog = if (timeoutSeconds > 0) {
            Thread {
                try {
                    Thread.sleep(timeoutSeconds * 1000)
                } catch (_: InterruptedException) {
                    return@Thread
                }
                if (process.isAlive) {
                    timedOut = true
                    process.destroyForcibly()
                }
            }.apply { isDaemon = true; start() }
        } else {
            null
        }

        val transcript = StringBuilder()
        process.inputStream.bufferedReader().forEachLine { line ->
            transcript.appendLine(line)
            onLine?.invoke(line)
        }
        val exitCode = process.waitFor()
        watchdog?.interrupt()
        return Result(exitCode, transcript.toString(), timedOut)
    }

    /** Progress-relevant lines: task starts, kotlinc errors, failures. */
    val PROGRESS_FILTER: (String) -> Boolean = { line ->
        line.startsWith("> Task ") ||
            line.startsWith("e: ") ||
            line.contains("error:", ignoreCase = true) ||
            line.startsWith("FAILURE") ||
            line.startsWith("BUILD ")
    }
}
