@file:OptIn(ExperimentalMaterial3Api::class)

package com.nihaht.lockapp.ui.habits

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nihaht.lockapp.data.AppSettings
import com.nihaht.lockapp.service.HabitGate
import kotlinx.coroutines.delay

@Composable
fun FocusScreen(
    settings: AppSettings,
    onStart: () -> Unit,
    onRequestEnd: () -> Unit,
    onDurationChange: (Int) -> Unit,
    onOpenApps: () -> Unit,
    onBack: () -> Unit,
) {
    // Reloj que avanza cada segundo mientras el foco está activo.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val active = HabitGate.focusActive(settings.focusEndAt, now)
    LaunchedEffect(settings.focusEndAt) {
        while (true) {
            now = System.currentTimeMillis()
            if (settings.focusEndAt <= now) break
            delay(1_000)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Modo foco") },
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
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (active) {
                val remaining = HabitGate.focusRemainingMin(settings.focusEndAt, now)
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Foco activo", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text("$remaining min", style = MaterialTheme.typography.displaySmall)
                        Text("restantes", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = onRequestEnd, modifier = Modifier.fillMaxWidth()) {
                    Text("Terminar antes (espera 10 min)")
                }
                Text(
                    "Para desactivarlo antes hay que esperar 10 minutos: es parte de sostener el foco.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp),
                )
            } else {
                Text(
                    "Inicia un bloque de concentración. Durante ese tiempo, las apps de ocio que " +
                        "elijas quedan bloqueadas.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                Text("Duración: ${settings.focusDurationMin} min", style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = settings.focusDurationMin.toFloat(),
                    onValueChange = { onDurationChange(it.toInt()) },
                    valueRange = 5f..180f,
                    steps = (180 - 5) / 5 - 1,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onStart, modifier = Modifier.fillMaxWidth()) {
                    Text("Iniciar foco (${settings.focusDurationMin} min)")
                }
            }

            Spacer(Modifier.height(24.dp))
            ListItem(
                headlineContent = { Text("Apps de ocio") },
                supportingContent = {
                    Text(
                        if (settings.focusApps.isEmpty()) "Ninguna elegida todavía"
                        else "${settings.focusApps.size} apps",
                    )
                },
                leadingContent = { Icon(Icons.Filled.Apps, contentDescription = null) },
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenApps),
            )
        }
    }
}
