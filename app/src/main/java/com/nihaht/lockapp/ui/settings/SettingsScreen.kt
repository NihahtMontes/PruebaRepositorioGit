@file:OptIn(ExperimentalMaterial3Api::class)

package com.nihaht.lockapp.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PauseCircleFilled
import androidx.compose.material.icons.filled.NoEncryptionGmailerrorred
import androidx.compose.material.icons.filled.ScreenLockPortrait
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nihaht.lockapp.data.AppSettings
import com.nihaht.lockapp.data.DetectionMode
import com.nihaht.lockapp.appContainer
import com.nihaht.lockapp.data.GracePeriod
import com.nihaht.lockapp.permissions.PermissionChecker
import androidx.lifecycle.compose.LifecycleResumeEffect

@Composable
fun SettingsScreen(
    settings: AppSettings,
    biometricHardware: Boolean,
    onBack: () -> Unit,
    onChangeMaster: () -> Unit,
    onBiometricChange: (Boolean) -> Unit,
    onPausedChange: (Boolean) -> Unit,
    onGraceChange: (GracePeriod) -> Unit,
    onRelockChange: (Boolean) -> Unit,
    onDetectionModeChange: (DetectionMode) -> Unit,
    onPatternHapticsChange: (Boolean) -> Unit,
    onLockSystemSettingsChange: (Boolean) -> Unit,
    onAllowSettingsTemporarily: () -> Unit,
    onDeactivateAdmin: () -> Unit,
    onProtectRecentsChange: (Boolean) -> Unit,
    onOpenBackground: () -> Unit,
    onOpenIcon: () -> Unit,
    onOpenNight: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenPause: () -> Unit,
    onOpenContentFilter: () -> Unit,
    onOpenStreak: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onLockNow: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ajustes") },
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
            SectionTitle("Seguridad")
            ListItem(
                headlineContent = { Text("Cambiar PIN maestro") },
                supportingContent = { Text("El que protege la entrada a LockApp") },
                leadingContent = { Icon(Icons.Filled.VpnKey, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onChangeMaster),
            )
            ListItem(
                headlineContent = { Text("Usar huella") },
                supportingContent = {
                    Text(
                        if (biometricHardware) "Permite la huella en LockApp y en las apps que la tengan activada"
                        else "No hay huella registrada en este teléfono",
                    )
                },
                leadingContent = { Icon(Icons.Filled.Fingerprint, contentDescription = null) },
                trailingContent = {
                    Switch(
                        checked = settings.biometricEnabled && biometricHardware,
                        onCheckedChange = onBiometricChange,
                        enabled = biometricHardware,
                    )
                },
            )
            ListItem(
                headlineContent = { Text("Proteger Recientes") },
                supportingContent = {
                    Text(
                        if (settings.detectionMode == DetectionMode.ACCESSIBILITY)
                            "Pide el PIN maestro al abrir Recientes para que nadie vea el contenido de tus apps"
                        else "Pide el PIN al abrir Recientes. Solo funciona con el método \"Accesibilidad\".",
                    )
                },
                leadingContent = { Icon(Icons.Filled.VisibilityOff, contentDescription = null) },
                trailingContent = {
                    Switch(
                        checked = settings.protectRecents && settings.detectionMode == DetectionMode.ACCESSIBILITY,
                        onCheckedChange = onProtectRecentsChange,
                        enabled = settings.detectionMode == DetectionMode.ACCESSIBILITY,
                    )
                },
            )
            ListItem(
                headlineContent = { Text("Vibración del patrón") },
                supportingContent = { Text("Una vibración corta al tocar cada punto, para guiarte sin que se vea el trazo") },
                leadingContent = { Icon(Icons.Filled.Vibration, contentDescription = null) },
                trailingContent = { Switch(checked = settings.patternHaptics, onCheckedChange = onPatternHapticsChange) },
            )
            ListItem(
                headlineContent = { Text("Pausar todos los bloqueos") },
                supportingContent = { Text("Ninguna app pedirá PIN hasta que lo reactives") },
                leadingContent = { Icon(Icons.Filled.PauseCircleFilled, contentDescription = null) },
                trailingContent = { Switch(checked = settings.paused, onCheckedChange = onPausedChange) },
            )

            HorizontalDivider()
            SectionTitle("Método de detección")
            DetectionRow(
                title = "Acceso al uso (recomendado)",
                subtitle = "Compatible con apps de banca. Puede haber un parpadeo mínimo al abrir una app bloqueada.",
                selected = settings.detectionMode == DetectionMode.USAGE_ACCESS,
                onSelect = { onDetectionModeChange(DetectionMode.USAGE_ACCESS) },
            )
            DetectionRow(
                title = "Accesibilidad",
                subtitle = "Instantáneo y protege Recientes, pero algunas apps de banca no funcionan si está activo.",
                selected = settings.detectionMode == DetectionMode.ACCESSIBILITY,
                onSelect = { onDetectionModeChange(DetectionMode.ACCESSIBILITY) },
            )

            HorizontalDivider()
            SectionTitle("Periodo de gracia")
            ListItem(
                headlineContent = { Text("Tras desbloquear una app") },
                supportingContent = { Text("Tiempo durante el que puedes volver a ella sin escribir el PIN otra vez") },
                leadingContent = { Icon(Icons.Filled.Timer, contentDescription = null) },
            )
            GracePeriod.entries.forEach { option ->
                ListItem(
                    headlineContent = { Text(option.label) },
                    leadingContent = {
                        RadioButton(selected = settings.gracePeriod == option, onClick = null)
                    },
                    modifier = Modifier.selectable(
                        selected = settings.gracePeriod == option,
                        role = Role.RadioButton,
                        onClick = { onGraceChange(option) },
                    ),
                )
            }
            ListItem(
                headlineContent = { Text("Bloquear al apagar la pantalla") },
                supportingContent = { Text("Olvida los desbloqueos cuando se apaga la pantalla") },
                leadingContent = { Icon(Icons.Filled.ScreenLockPortrait, contentDescription = null) },
                trailingContent = { Switch(checked = settings.relockOnScreenOff, onCheckedChange = onRelockChange) },
            )

            HorizontalDivider()
            SectionTitle("Hábitos")
            ListItem(
                headlineContent = { Text("Horario nocturno") },
                supportingContent = { Text("Bloquea apps en una franja de la noche") },
                leadingContent = { Icon(Icons.Filled.Bedtime, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenNight),
            )
            ListItem(
                headlineContent = { Text("Modo foco") },
                supportingContent = { Text("Bloques de concentración con cancelación lenta") },
                leadingContent = { Icon(Icons.Filled.CenterFocusStrong, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenFocus),
            )
            ListItem(
                headlineContent = { Text("Pantalla de pausa") },
                supportingContent = { Text("Tu frase y una espera antes de abrir una app") },
                leadingContent = { Icon(Icons.Filled.SelfImprovement, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenPause),
            )
            ListItem(
                headlineContent = { Text("Filtro de contenido") },
                supportingContent = { Text("Bloquea sitios para adultos con DNS familiar") },
                leadingContent = { Icon(Icons.Filled.Shield, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenContentFilter),
            )
            ListItem(
                headlineContent = { Text("Mi racha") },
                supportingContent = { Text("Días seguidos de tu reto personal") },
                leadingContent = { Icon(Icons.Filled.LocalFireDepartment, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenStreak),
            )

            HorizontalDivider()
            SectionTitle("Apariencia")
            ListItem(
                headlineContent = { Text("Fondo de la pantalla de bloqueo") },
                supportingContent = { Text("Color, degradado o imagen de tu galería") },
                leadingContent = { Icon(Icons.Filled.Palette, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenBackground),
            )
            ListItem(
                headlineContent = { Text("Icono y nombre") },
                supportingContent = { Text("Disfraza LockApp como otra app en el cajón de aplicaciones") },
                leadingContent = { Icon(Icons.Filled.Apps, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenIcon),
            )

            HorizontalDivider()
            SectionTitle("Antidesinstalación")
            val context = LocalContext.current
            var adminActive by remember { mutableStateOf(PermissionChecker.isAdminActive(context)) }
            LifecycleResumeEffect(Unit) {
                adminActive = PermissionChecker.isAdminActive(context)
                onPauseOrDispose { }
            }
            ListItem(
                headlineContent = { Text("Impedir desinstalación") },
                supportingContent = {
                    Text(
                        if (adminActive) "Activo: Android no deja desinstalar LockApp sin desactivar antes esto."
                        else "Activa el administrador de dispositivos para que no se pueda desinstalar de un toque.",
                    )
                },
                leadingContent = { Icon(Icons.Filled.NoEncryptionGmailerrorred, contentDescription = null) },
                trailingContent = {
                    Switch(
                        checked = adminActive,
                        onCheckedChange = { on ->
                            if (on) {
                                onAllowSettingsTemporarily()
                                try {
                                    context.startActivity(PermissionChecker.addAdminIntent(context))
                                } catch (e: Exception) {
                                    context.appContainer.errors.report("No se pudo abrir el administrador de dispositivos", e)
                                }
                            } else {
                                onDeactivateAdmin()
                                adminActive = false
                            }
                        },
                    )
                },
            )
            ListItem(
                headlineContent = { Text("Proteger Ajustes del sistema con PIN") },
                supportingContent = {
                    Text("Pide el acceso maestro al abrir los Ajustes de Android. Impide llegar a la desinstalación, pero también te lo pedirá para cualquier otro ajuste.")
                },
                leadingContent = { Icon(Icons.Filled.Security, contentDescription = null) },
                trailingContent = { Switch(checked = settings.lockSystemSettings, onCheckedChange = onLockSystemSettingsChange) },
            )
            Text(
                "Se puede saltar arrancando el teléfono en Modo seguro o restableciéndolo de fábrica: ninguna app puede impedirlo del todo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )

            HorizontalDivider()
            SectionTitle("Sistema")
            ListItem(
                headlineContent = { Text("Diagnóstico") },
                supportingContent = { Text("Comprueba que todo funciona y reinicia la protección") },
                leadingContent = { Icon(Icons.Filled.HealthAndSafety, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenDiagnostics),
            )
            ListItem(
                headlineContent = { Text("Permisos y batería") },
                supportingContent = { Text("Comprueba que LockApp puede funcionar siempre") },
                leadingContent = { Icon(Icons.Filled.Security, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onOpenPermissions),
            )
            ListItem(
                headlineContent = { Text("Cerrar LockApp ahora") },
                supportingContent = { Text("Vuelve a pedir el PIN maestro") },
                leadingContent = { Icon(Icons.Filled.Lock, contentDescription = null) },
                modifier = Modifier.clickable(onClick = onLockNow),
            )
            Text(
                "LockApp 1.0 · Sin internet, sin anuncios y sin telemetría.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(16.dp),
            )
        }
    }
}

@Composable
private fun DetectionRow(title: String, subtitle: String, selected: Boolean, onSelect: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { RadioButton(selected = selected, onClick = null) },
        modifier = Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}
