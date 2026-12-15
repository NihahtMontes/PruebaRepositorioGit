@file:OptIn(ExperimentalMaterial3Api::class)

package com.nihaht.lockapp.ui.habits

import android.app.TimePickerDialog
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nihaht.lockapp.data.AppSettings

/** "HH:mm" a partir de minutos desde medianoche. */
fun minutesToHhMm(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

@Composable
fun NightScheduleScreen(
    settings: AppSettings,
    onEnabledChange: (Boolean) -> Unit,
    onWindowChange: (Int, Int) -> Unit,
    onOpenApps: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current

    fun pickTime(current: Int, onPicked: (Int) -> Unit) {
        TimePickerDialog(
            context,
            { _, h, m -> onPicked(h * 60 + m) },
            current / 60,
            current % 60,
            true,
        ).show()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Horario nocturno") },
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
                "Bloquea las apps que elijas durante una franja de la noche. Si la abres en ese " +
                    "horario, te pedirá el acceso maestro.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
            )
            ListItem(
                headlineContent = { Text("Activar horario nocturno") },
                leadingContent = { Icon(Icons.Filled.Bedtime, contentDescription = null) },
                trailingContent = { Switch(checked = settings.nightEnabled, onCheckedChange = onEnabledChange) },
            )
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("Desde") },
                supportingContent = { Text(minutesToHhMm(settings.nightStartMin)) },
                leadingContent = { Icon(Icons.Filled.Schedule, contentDescription = null) },
                modifier = Modifier.clickable {
                    pickTime(settings.nightStartMin) { onWindowChange(it, settings.nightEndMin) }
                },
            )
            ListItem(
                headlineContent = { Text("Hasta") },
                supportingContent = { Text(minutesToHhMm(settings.nightEndMin)) },
                leadingContent = { Icon(Icons.Filled.Schedule, contentDescription = null) },
                modifier = Modifier.clickable {
                    pickTime(settings.nightEndMin) { onWindowChange(settings.nightStartMin, it) }
                },
            )
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("Apps bloqueadas de noche") },
                supportingContent = {
                    Text(
                        if (settings.nightApps.isEmpty()) "Ninguna elegida todavía"
                        else "${settings.nightApps.size} apps",
                    )
                },
                leadingContent = { Icon(Icons.Filled.Apps, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenApps),
            )
        }
    }
}
