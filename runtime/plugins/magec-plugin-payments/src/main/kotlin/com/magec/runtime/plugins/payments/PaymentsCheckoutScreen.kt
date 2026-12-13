@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.magec.runtime.plugins.payments

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.launch

/**
 * Payments plugin screen: opens the configured external gateway. It does not
 * process cards nor confirm the charge (that lives in the provider).
 */
@Composable
fun PaymentsCheckoutScreen(navController: NavController, plugin: PaymentsPlugin) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pago") },
                navigationIcon = {
                    IconButton(
                        onClick = { navController.popBackStack() },
                        modifier = Modifier.semantics { contentDescription = "Volver" },
                    ) {
                        Icon(Icons.Default.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text("Pasarela configurada", style = MaterialTheme.typography.titleSmall)
                    Text(plugin.checkoutHost, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Moneda: ${plugin.currency}. El cobro y la confirmación los gestiona " +
                            "el proveedor de pago; esta app solo abre la pasarela.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            var amount by remember { mutableStateOf("") }
            var description by remember { mutableStateOf("") }
            com.magec.runtime.ui.MagecOutlinedTextField(
                value = amount,
                onValueChange = { amount = it },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Importe" },
                label = { Text("Importe") },
                singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                    keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal,
                ),
            )
            com.magec.runtime.ui.MagecOutlinedTextField(
                value = description,
                onValueChange = { description = it },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Concepto" },
                label = { Text("Concepto") },
                singleLine = true,
            )

            Button(
                onClick = {
                    plugin.checkout(
                        amount = amount.takeIf { it.isNotBlank() },
                        description = description.takeIf { it.isNotBlank() },
                    ).fold(
                        onSuccess = { url ->
                            scope.launch { snackbarHostState.showSnackbar("Abriendo $url") }
                        },
                        onFailure = { error ->
                            scope.launch {
                                snackbarHostState.showSnackbar(error.message ?: "No se pudo abrir el pago")
                            }
                        },
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Abrir pasarela de pago" },
            ) { Text("Pagar") }
        }
    }
}
