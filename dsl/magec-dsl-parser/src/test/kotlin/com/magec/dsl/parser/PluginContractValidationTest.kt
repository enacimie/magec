package com.magec.dsl.parser

import com.magec.dsl.model.Action
import com.magec.dsl.model.ActionType
import com.magec.dsl.model.AppInfo
import com.magec.dsl.model.AppSpec
import com.magec.dsl.model.Entity
import com.magec.dsl.model.Field
import com.magec.dsl.model.FieldType
import com.magec.dsl.model.PluginCatalog
import com.magec.dsl.model.PluginContracts
import com.magec.dsl.model.PluginRef
import com.magec.dsl.model.Screen
import com.magec.dsl.model.ScreenType
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Plugin action contracts: an unread parameter or a key the action never returns
 * must be a build error, not a silent runtime no-op.
 *
 * Regression context: in the autonomous-authoring trials a fresh agent passed an
 * invented parameter to `alarms.schedule`; the build succeeded, the spec validated,
 * the APK ran, and the reminder simply lacked what the author asked for. Same class
 * of silent failure as the chart `value:` bug and the empty relation dropdown.
 */
class PluginContractValidationTest {

    private fun spec(plugins: List<String>, screens: Map<String, Screen>) = AppSpec(
        app = AppInfo(name = "T", id = "com.example.t", version = "1.0.0", versionCode = 1),
        entities = mapOf(
            "Nota" to Entity(
                fields = mapOf(
                    "title" to Field(type = FieldType.TEXT, required = true),
                    "extra" to Field(type = FieldType.TEXT, optional = true),
                )
            )
        ),
        screens = screens,
        plugins = plugins.map { PluginRef(it, "1.0.0") },
    )

    private fun detailWith(action: Action) = spec(
        plugins = listOf("alarms", "tts", "openai"),
        screens = mapOf(
            "D" to Screen(type = ScreenType.DETAIL, entity = "Nota", actions = listOf(action))
        ),
    )

    private fun allMessages(errors: List<*>) = errors.joinToString(" | ") { it.toString() }

    @Test
    fun `a parameter the action never reads is rejected with the real names`() {
        val errors = SemanticValidator(
            detailWith(
                Action(
                    type = ActionType.CALL, plugin = "alarms", action = "schedule",
                    params = mapOf("hour" to "8", "minute" to "30"),
                )
            )
        ).validate()
        val msg = allMessages(errors)
        assertTrue(errors.isNotEmpty(), "invented parameters must block the build")
        assertTrue(msg.contains("hour") && msg.contains("minute"), "the error must name the offenders: $msg")
        assertTrue(msg.contains("title"), "the error must list the parameters the action reads: $msg")
    }

    @Test
    fun `declared parameters pass`() {
        val errors = SemanticValidator(
            detailWith(
                Action(
                    type = ActionType.CALL, plugin = "alarms", action = "schedule",
                    params = mapOf("title" to "=title", "body" to "revisar", "inMinutes" to "60"),
                )
            )
        ).validate()
        assertTrue(errors.isEmpty(), "valid parameters were rejected: ${allMessages(errors)}")
    }

    @Test
    fun `a result key the enclosing call never returns is rejected`() {
        val chain = Action(
            type = ActionType.CALL, plugin = "tts", action = "speak",
            params = mapOf("text" to "=title"),
            onSuccess = listOf(
                Action(type = ActionType.SET, field = "extra", value = "\${result.spokenText}")
            ),
        )
        val errors = SemanticValidator(detailWith(chain)).validate()
        val msg = allMessages(errors)
        assertTrue(errors.isNotEmpty(), "an unreachable result key must block")
        assertTrue(msg.contains("spokenText"), "the error must name the key: $msg")
        assertTrue(msg.contains("spoken"), "the error must list the real keys: $msg")
    }

    @Test
    fun `a valid result key passes and nested chains see the inner call`() {
        val outer = Action(
            type = ActionType.CALL, plugin = "alarms", action = "schedule",
            params = mapOf("title" to "=title"),
            onSuccess = listOf(
                Action(
                    type = ActionType.CALL, plugin = "openai", action = "converse",
                    params = mapOf("message" to "hola"),
                    onSuccess = listOf(
                        // innermost call is openai.converse: its keys are the ones in scope
                        Action(type = ActionType.SET, field = "extra", value = "\${result.reply}"),
                    ),
                )
            ),
        )
        val errors = SemanticValidator(detailWith(outer)).validate()
        assertTrue(errors.isEmpty(), "valid nested chain rejected: ${allMessages(errors)}")
    }

    @Test
    fun `a key valid only for the outer call is not accepted inside the inner one`() {
        val outer = Action(
            type = ActionType.CALL, plugin = "alarms", action = "schedule",
            params = mapOf("title" to "=title"),
            onSuccess = listOf(
                Action(
                    type = ActionType.CALL, plugin = "tts", action = "speak",
                    params = mapOf("text" to "=title"),
                    onSuccess = listOf(
                        Action(type = ActionType.SET, field = "extra", value = "\${result.id}"),
                    ),
                )
            ),
        )
        val errors = SemanticValidator(detailWith(outer)).validate()
        assertTrue(errors.isNotEmpty(), "\${result.id} belongs to alarms, not to the inner tts call")
    }

    @Test
    fun `every catalog action has a derived contract and no contract is orphaned`() {
        val gaps = PluginContracts.covers(PluginCatalog.entries)
        assertTrue(gaps.isEmpty(), "actions without a contract (silent params possible): $gaps")
        val orphans = PluginContracts.orphans(PluginCatalog.entries)
        assertTrue(orphans.isEmpty(), "contracts for plugins that no longer exist: $orphans")
    }

    @Test
    fun `a contract lists the keys a known integration is queried with`() {
        // Spot checks on the vocabulary that agents got wrong in the trials.
        val schedule = PluginContracts.of("alarms", "schedule")
        assertTrue(schedule != null && schedule.params.contains("title"), "alarms.schedule must know 'title'")
        assertTrue(schedule!!.params.contains("inMinutes") || schedule.params.contains("atEpochMs"),
            "alarms.schedule must know its trigger parameters")
        val converse = PluginContracts.of("openai", "converse")
        assertTrue(converse != null && converse.results.contains("reply"), "openai.converse must return 'reply'")
        val text = PluginContracts.of("text", "replace")
        assertTrue(text != null && text.params.containsAll(listOf("text", "search", "replacement")),
            "text.replace must know its three parameters, got ${text?.params}")
    }
}
