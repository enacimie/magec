package com.magec.cli.sdk

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path

/**
 * The Gradle watchdog kills a hung `./gradlew` instead of blocking the CLI
 * forever. Uses a stub `gradlew` so no real Gradle/SDK is needed.
 */
class GradleRunnerTimeoutTest {

    @TempDir
    lateinit var dir: Path

    private fun stubGradlew(body: String): File {
        val file = dir.resolve("gradlew").toFile()
        file.writeText("#!/bin/sh\n$body\n")
        file.setExecutable(true)
        return file
    }

    @Test
    fun `kills a hung gradlew and reports the timeout`() {
        // `exec` so destroyForcibly kills the sleeper itself and closes the pipe.
        stubGradlew("exec sleep 30")

        val result = GradleRunner.run(
            "assembleDebug",
            projectDir = dir.toFile(),
            env = emptyMap(),
            timeoutSeconds = 1,
        )

        assertTrue(result.timedOut, "expected a timeout")
        assertFalse(result.success)
    }

    @Test
    fun `returns normally for a fast gradlew`() {
        stubGradlew("echo hello-from-gradle\nexit 0")

        val result = GradleRunner.run(
            "assembleDebug",
            projectDir = dir.toFile(),
            env = emptyMap(),
            timeoutSeconds = 30,
        )

        assertFalse(result.timedOut)
        assertTrue(result.success)
        assertTrue(result.output.contains("hello-from-gradle"), "got: ${result.output}")
    }

    @Test
    fun `propagates a non-zero exit code`() {
        stubGradlew("echo boom\nexit 7")

        val result = GradleRunner.run(
            "assembleDebug",
            projectDir = dir.toFile(),
            env = emptyMap(),
            timeoutSeconds = 30,
        )

        assertFalse(result.timedOut)
        assertFalse(result.success)
        assertTrue(result.exitCode == 7, "got: ${result.exitCode}")
    }
}
