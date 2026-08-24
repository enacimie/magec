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

    data class Result(val exitCode: Int, val output: String) {
        val success: Boolean get() = exitCode == 0
    }

    fun run(
        vararg args: String,
        projectDir: File,
        env: Map<String, String> = SdkManager.gradleEnvironment(),
        onLine: ((String) -> Unit)? = null,
    ): Result {
        val pb = ProcessBuilder("./gradlew", *args, "--no-configuration-cache")
            .directory(projectDir)
            .redirectErrorStream(true)
        pb.environment().putAll(env)

        val process = pb.start()
        val transcript = StringBuilder()
        process.inputStream.bufferedReader().forEachLine { line ->
            transcript.appendLine(line)
            onLine?.invoke(line)
        }
        val exitCode = process.waitFor()
        return Result(exitCode, transcript.toString())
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
