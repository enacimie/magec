package com.magec.runtime.plugins.social_auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen

/**
 * Plugin de fábrica: Login social.
 *
 * Aporta:
 * - Botones de login social (Google, Facebook, Apple)
 * - Integración con OAuth
 *
 * Configuración en app.yaml:
 * ```yaml
 * plugins:
 *   - id: "social-auth"
 *     version: "1.0.0"
 *     source: local
 *     config:
 *       providers: "google,apple"
 * ```
 */
class SocialAuthPlugin : MagecPlugin {
    override val id = "social-auth"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: SocialAuthConfig? = null

    override fun register(registry: PluginRegistry) {
        registry.registerAction("socialAuth.login") { input ->
            val provider = input.params["provider"] as? String
            com.magec.runtime.plugin.ActionResult.Success(mapOf("provider" to provider))
        }

        registry.registerAction("socialAuth.logout") { input ->
            com.magec.runtime.plugin.ActionResult.Success(mapOf("loggedOut" to true))
        }
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "social-auth/login",
            label = "Social Login"
        ) { navController ->
            SocialLoginScreen(navController)
        }
    )

    override fun config(): PluginConfig? {
        return config?.let { PluginConfigImpl(it.values) }
    }

    override fun configure(config: Map<String, String>) {
        this.config = SocialAuthConfig(
            providers = config["providers"]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: listOf("google", "apple"),
        )
    }
}

data class SocialAuthConfig(
    val providers: List<String> = listOf("google", "apple"),
    val values: Map<String, String> = mapOf(
        "providers" to providers.joinToString(",")
    )
)

@Composable
fun SocialLoginScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { contentDescription = "Social login screen" },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Sign In",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        Button(
            onClick = { /* Google login */ },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text("Continue with Google")
        }

        OutlinedButton(
            onClick = { /* Apple login */ },
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text("Continue with Apple")
        }
    }
}
