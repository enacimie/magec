package com.magec.cli

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class RuntimeArtifactTest {
    @Test
    fun `detects published runtime artifact`() {
        val dir = File(
            System.getProperty("user.home"),
            ".m2/repository/com/magec/magec-runtime-android/0.3.0",
        )
        val names = dir.listFiles()?.map { it.name } ?: emptyList()
        println("path=${dir.absolutePath} exists=${dir.exists()} names=$names")
        assertTrue(dir.exists(), "expected ${dir.absolutePath} to exist")
        val anyAar = names.any { it.endsWith(".aar") }
        println("anyAar=$anyAar  fn=${CodegenPipeline.runtimeArtifactInstalled()}")
        assertTrue(anyAar)
        assertTrue(CodegenPipeline.runtimeArtifactInstalled())
    }
}
