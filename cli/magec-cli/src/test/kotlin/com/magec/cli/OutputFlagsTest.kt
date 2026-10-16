package com.magec.cli

import com.github.ajalt.clikt.core.CliktError
import com.github.ajalt.clikt.core.parse
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The `--verbose`/`--quiet` flags live on the root *and* on every subcommand
 * (so both `magec --quiet build` and `magec build --quiet` work) and feed one
 * global output state. This pins that contract without running a real build.
 */
class OutputFlagsTest {

    @AfterEach
    fun reset() {
        CliOutput.quiet = false
        CliOutput.verbose = false
    }

    private class Probe : MagecSubcommand("probe") {
        var ran = false
        override fun runCommand() {
            ran = true
        }
    }

    @Test
    fun `quiet is applied before the command body runs`() {
        val probe = Probe()
        probe.parse(arrayOf("--quiet"))
        assertTrue(probe.ran)
        assertTrue(CliOutput.quiet)
        assertFalse(CliOutput.verbose)
    }

    @Test
    fun `verbose is applied before the command body runs`() {
        val probe = Probe()
        probe.parse(arrayOf("--verbose"))
        assertTrue(probe.ran)
        assertTrue(CliOutput.verbose)
        assertFalse(CliOutput.quiet)
    }

    @Test
    fun `verbose and quiet together is rejected`() {
        assertThrows(CliktError::class.java) {
            Probe().parse(arrayOf("--verbose", "--quiet"))
        }
    }
}
