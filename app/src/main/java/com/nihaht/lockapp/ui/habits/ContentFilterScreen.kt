@file:OptIn(ExperimentalMaterial3Api::class)

package com.nihaht.lockapp.ui.habits

import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.nihaht.lockapp.appContainer
import com.nihaht.lockapp.permissions.PermissionChecker

@Composable
fun ContentFilterScreen(
    onBeforeSystemScreen: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var active by remember { mutableStateOf(PermissionChecker.hasFamilyDns(context)) }
    var currentHost by remember { mutableStateOf(PermissionChecker.privateDnsHostname(context)) }
    LifecycleResumeEffect(Unit) {
        active = PermissionChecker.hasFamilyDns(context)
        currentHost = PermissionChecker.privateDnsHostname(context)
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Filtro de contenido") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Atrás")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (active) MaterialTheme.colorScheme.tertiaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (active) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (active) "Filtro familiar activo (DNS: $currentHost)"
                        else "Filtro familiar desactivado",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "LockApp usa el DNS privado de Android con un filtro familiar. Bloquea sitios para " +
                    "adultos en todos los navegadores, también en modo incógnito, porque filtra al " +
                    "nivel del DNS. LockApp no envía tu navegación a ningún sitio.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(16.dp))
            Text("Cómo activarlo", style = MaterialTheme.typography.titleSmall)
            Text(
                "1. Toca «Abrir DNS privado».\n2. Elige «Nombre de host del proveedor privado de DNS».\n" +
                    "3. Pega uno de estos servidores y guarda:",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            PermissionChecker.familyDnsOptions.forEach { (name, host) ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Row(
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.bodyMedium)
                            Text(host, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(host))
                            context.appContainer.errors.info("Copiado: $host")
                        }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copiar")
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    onBeforeSystemScreen()
                    try {
                        context.startActivity(
                            PermissionChecker.privateDnsSettingsIntent().addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    } catch (e: Exception) {
                        try {
                            context.startActivity(
                                Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        } catch (e2: Exception) {
                            context.appContainer.errors.report("No se pudo abrir el DNS privado", e2)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Abrir DNS privado") }
            Spacer(Modifier.height(16.dp))
            Text(
                "Nota: el modo incógnito del navegador no se puede desactivar desde fuera, pero con este " +
                    "filtro los sitios para adultos quedan bloqueados también ahí. Para un bloqueo total " +
                    "de una web concreta, bloquea el navegador entero en la lista de apps.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
