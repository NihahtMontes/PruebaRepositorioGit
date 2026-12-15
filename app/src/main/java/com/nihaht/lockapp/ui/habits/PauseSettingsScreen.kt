@file:OptIn(ExperimentalMaterial3Api::class)

package com.nihaht.lockapp.ui.habits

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
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nihaht.lockapp.data.AppSettings

@Composable
fun PauseSettingsScreen(
    settings: AppSettings,
    onEnabledChange: (Boolean) -> Unit,
    onPhraseChange: (String) -> Unit,
    onSecondsChange: (Int) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pantalla de pausa") },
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
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                "Antes de abrir una app bloqueada, LockApp muestra tu frase y te hace esperar unos " +
                    "segundos antes de dejarte decidir.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
            )
            ListItem(
                headlineContent = { Text("Activar pantalla de pausa") },
                leadingContent = { Icon(Icons.Filled.SelfImprovement, contentDescription = null) },
                trailingContent = { Switch(checked = settings.pauseEnabled, onCheckedChange = onEnabledChange) },
            )
            HorizontalDivider()
            Column(Modifier.padding(16.dp)) {
                OutlinedTextField(
                    value = settings.pausePhrase,
                    onValueChange = onPhraseChange,
                    label = { Text("Tu frase / visión") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(24.dp))
                Text("Espera: ${settings.pauseSeconds} segundos", style = MaterialTheme.typography.titleMedium)
                Slider(
                    value = settings.pauseSeconds.toFloat(),
                    onValueChange = { onSecondsChange(it.toInt()) },
                    valueRange = 0f..120f,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
