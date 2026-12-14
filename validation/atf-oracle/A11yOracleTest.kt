package com.magec.a11yoracle

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.AndroidJUnitRunner
import androidx.test.uiautomator.UiDevice
import com.google.android.apps.common.testing.accessibility.framework.checks.DuplicateSpeakableTextCheck
import com.google.android.apps.common.testing.accessibility.framework.checks.EditableContentDescCheck
import com.google.android.apps.common.testing.accessibility.framework.checks.RedundantDescriptionCheck
import com.google.android.apps.common.testing.accessibility.framework.checks.SpeakableTextPresentCheck
import com.google.android.apps.common.testing.accessibility.framework.checks.TouchTargetSizeCheck
import com.google.android.apps.common.testing.accessibility.framework.uielement.AccessibilityHierarchyAndroid
import org.junit.Rule
import org.junit.Test
import org.json.JSONArray
import org.json.JSONObject

/**
 * Third-party runtime oracle: Google's Accessibility Test Framework (ATF) run over
 * the ACCESSIBILITY NODE tree of the app under test, i.e. the semantics a screen
 * reader receives. It consults neither the generator templates nor any checker in
 * this repository.
 *
 * Why the node tree and not the view hierarchy: Compose renders into a single
 * AndroidComposeView whose view children do not exist, so a view-hierarchy walk
 * reports the container and nothing inside (verified: it yielded a single
 * SpeakableTextPresent finding on the container for every screen). Building from
 * AccessibilityNodeInfo is what lets the oracle see generated screens at all.
 *
 * The runner (validation/atf-oracle/run-atf.sh) copies this file into a scratch
 * project, replaces the package name and the activity placeholder
 * (MAINACTION_ACTIVITY) with the app's generated MainActivity, adds the androidTest
 * dependencies, and passes the walk as an instrumentation argument.
 *
 * Walk language, steps separated by ';' (so an argument may contain a comma):
 *   s:<name>   scan the current state and label it <name>
 *   t:<text>   click the node whose text contains <text>
 *   c:<desc>   click the node whose content-description contains <desc>
 *   b          press back (closes the keyboard when it is open)
 *
 * Checks: SpeakableTextPresent, TouchTargetSize, DuplicateSpeakableText,
 * RedundantDescription, EditableContentDesc. Contrast is excluded: ATF's contrast
 * checks need a screenshot source this entry point does not provide, and contrast is
 * covered by the palette checker and by rendered-pixel sampling.
 */
class A11yOracleTest {

    @get:Rule
    val compose = createAndroidComposeRule<MAINACTION_ACTIVITY>()

    private fun targetPackage(): String =
        InstrumentationRegistry.getInstrumentation().targetContext.packageName

    private fun rootNode(): android.view.accessibility.AccessibilityNodeInfo {
        val instr = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(instr)
        // UiDevice.getWindowRoots() is public in the bytecode but @RestrictTo, which
        // Kotlin rejects; reflection keeps the same public API.
        @Suppress("UNCHECKED_CAST")
        val roots = try {
            device.javaClass.getMethod("getWindowRoots").invoke(device)
                as? Array<android.view.accessibility.AccessibilityNodeInfo> ?: emptyArray()
        } catch (e: Exception) {
            emptyArray()
        }
        var found = roots.firstOrNull { it.packageName?.toString() == targetPackage() }
            ?: instr.uiAutomation.rootInActiveWindow
        if (found == null) {
            // The accessibility window of a freshly launched activity is not always
            // registered by the time the first compose idle callback returns.
            repeat(12) {
                Thread.sleep(500)
                @Suppress("UNCHECKED_CAST")
                val again = try {
                    device.javaClass.getMethod("getWindowRoots").invoke(device)
                        as? Array<android.view.accessibility.AccessibilityNodeInfo> ?: emptyArray()
                } catch (e: Exception) {
                    emptyArray()
                }
                found = again.firstOrNull { it.packageName?.toString() == targetPackage() }
                    ?: instr.uiAutomation.rootInActiveWindow
                if (found != null) return found
            }
        }
        return found ?: throw IllegalStateException("no accessibility root for " + targetPackage())
    }

    @Test
    fun walkAndCheck() {
        val walk = androidx.test.InstrumentationRegistry.getArguments().getString("walk") ?: "s:start"
        val log = JSONArray()
        val errors = mutableListOf<String>()
        val scanned = mutableListOf<String>()
        val nodeCounts = mutableMapOf<String, Int>()

        fun scan(label: String) {
            compose.waitForIdle()
            val hierarchy = AccessibilityHierarchyAndroid
                .newBuilder(rootNode(), InstrumentationRegistry.getInstrumentation().targetContext)
                .setObtainCharacterLocations(false)
                .build()
            val checks = listOf(
                "SpeakableTextPresentCheck" to SpeakableTextPresentCheck(),
                "TouchTargetSizeCheck" to TouchTargetSizeCheck(),
                "DuplicateSpeakableTextCheck" to DuplicateSpeakableTextCheck(),
                "RedundantDescriptionCheck" to RedundantDescriptionCheck(),
                "EditableContentDescCheck" to EditableContentDescCheck(),
            )
            // An empty hierarchy is indistinguishable from a clean pass, which is
            // exactly how a silent oracle lies. Record the node count and refuse to
            // certify a screen that was not actually readable.
            val nodes = hierarchy.activeWindow?.allViews?.size ?: 0
            nodeCounts[label] = nodes
            if (nodes < 8) {
                errors.add("$label: the hierarchy had only $nodes nodes, so a zero " +
                    "from ATF here would be meaningless")
            }
            for ((name, check) in checks) {
                val results = runCatching { check.runCheckOnHierarchy(hierarchy) }.getOrDefault(emptyList())
                for (r in results) {
                    if (r.type.name == "NOT_RUN") continue
                    val o = JSONObject()
                    o.put("screen", label)
                    o.put("check", name)
                    o.put("type", r.type.name)
                    o.put("message", r.getMessage(java.util.Locale.ENGLISH).toString())
                    log.put(o)
                    if (r.type.name == "ERROR") errors.add("$label/$name: ${o.getString("message")}")
                }
            }
            scanned.add(label)
            android.util.Log.i("ATF-ORACLE", "SUMMARY $label nodes=$nodes errors=" + errors.size)
        }

        for (step in walk.split(';').map { it.trim() }.filter { it.isNotEmpty() }) {
            val kind = step.substringBefore(':')
            val arg = step.substringAfter(':', "")
            when (kind) {
                "s" -> scan(arg)
                "t" -> { compose.onNode(hasText(arg)).performClick(); compose.waitForIdle() }
                "c" -> { compose.onNode(hasContentDescription(arg)).performClick(); compose.waitForIdle() }
                "b" -> {
                    UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack()
                    compose.waitForIdle()
                }
                else -> throw IllegalArgumentException("unknown walk step: $step")
            }
        }

        val report = JSONObject()
        report.put("package", targetPackage())
        report.put("walk", walk)
        report.put("screens", JSONArray(scanned))
        report.put("node_counts", JSONObject(nodeCounts as Map<String, Any>))
        report.put("results", log)
        report.put("errors", JSONArray(errors))
        android.util.Log.i("ATF-ORACLE", "REPORT ${report}")
        if (errors.isNotEmpty()) {
            throw AssertionError("ATF found ${errors.size} error(s): " + errors.take(8).joinToString(" || "))
        }
    }
}
