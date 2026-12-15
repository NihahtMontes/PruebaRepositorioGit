package com.nihaht.lockapp.lock

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nihaht.lockapp.security.CredentialKind
import com.nihaht.lockapp.service.HabitBlock
import com.nihaht.lockapp.ui.components.CredentialEntry
import com.nihaht.lockapp.ui.components.LockBackgroundBox
import com.nihaht.lockapp.ui.components.PinEntryController
import com.nihaht.lockapp.ui.components.PinEntryState

@Composable
fun LockScreen(
    state: LockUiState,
    entry: PinEntryState,
    controller: PinEntryController,
    onBiometric: () -> Unit,
    onPauseContinue: () -> Unit,
    onGoHome: () -> Unit,
) {
    LockBackgroundBox(
        background = state.background,
        image = state.backgroundImage,
        modifier = Modifier.fillMaxSize(),
    ) {
        val block = state.block
        if (block != null) {
            BlockStep(state = state, block = block, onGoHome = onGoHome)
        } else if (state.pauseEnabled && !state.pausePassed) {
            PauseStep(
                phrase = state.pausePhrase,
                remaining = state.pauseRemaining,
                appLabel = state.appLabel,
                onContinue = onPauseContinue,
                onGoHome = onGoHome,
            )
        } else {
            CredentialEntry(
                kind = state.kind,
                title = state.appLabel.ifEmpty { " " },
                subtitle = if (state.kind == CredentialKind.PATTERN) "Dibuja el patrón de esta app"
                else "Introduce el PIN de esta app",
                entry = entry,
                controller = controller,
                haptics = state.haptics,
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                header = {
                    val icon = state.appIcon
                    if (icon != null) {
                        Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(72.dp))
                    } else {
                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(72.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                },
                footer = {
                    Spacer(Modifier.height(16.dp))
                    if (state.biometricAvailable) {
                        TextButton(onClick = onBiometric) {
                            Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = LocalContentColor.current)
                            Spacer(Modifier.width(8.dp))
                            Text("Usar huella", color = LocalContentColor.current)
                        }
                    } else {
                        Spacer(Modifier.height(48.dp))
                    }
                },
            )
        }
    }
}

/** Modo foco u horario nocturno: la app no se abre con PIN; solo se puede volver al inicio. */
@Composable
private fun BlockStep(state: LockUiState, block: HabitBlock, onGoHome: () -> Unit) {
    val focus = block == HabitBlock.FOCUS
    val app = state.appLabel.ifEmpty { "Esta app" }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = if (focus) Icons.Filled.CenterFocusStrong else Icons.Filled.Bedtime,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = LocalContentColor.current,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = if (focus) "Modo foco" else "Horario nocturno",
            style = MaterialTheme.typography.headlineMedium,
            color = LocalContentColor.current,
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = when {
                focus && state.blockRemainingMin > 0 ->
                    "$app está bloqueada durante el foco. Quedan ${state.blockRemainingMin} min."
                focus -> "El foco terminó. Ya puedes volver a abrir $app."
                else -> "$app descansa hasta las ${state.blockEndText}."
            },
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = LocalContentColor.current,
        )
        if (state.pausePhrase.isNotBlank()) {
            Spacer(Modifier.height(28.dp))
            Text(
                text = "“${state.pausePhrase}”",
                style = MaterialTheme.typography.titleMedium,
                fontStyle = FontStyle.Italic,
                textAlign = TextAlign.Center,
                color = LocalContentColor.current,
            )
        }
        Spacer(Modifier.height(32.dp))
        Button(onClick = onGoHome) { Text("Volver al inicio") }
        Spacer(Modifier.height(20.dp))
        Text(
            text = if (focus) "Para terminarlo antes: LockApp › Modo foco (con 10 minutos de espera)."
            else "Puedes cambiar el horario en LockApp › Ajustes › Hábitos.",
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            color = LocalContentColor.current.copy(alpha = 0.8f),
        )
    }
}

/** Pantalla de intención: la frase del usuario y una espera antes de poder decidir. */
@Composable
private fun PauseStep(
    phrase: String,
    remaining: Int,
    appLabel: String,
    onContinue: () -> Unit,
    onGoHome: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = phrase.ifBlank { "Tómate un momento." },
            style = androidx.compose.material3.MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            color = LocalContentColor.current,
        )
        Spacer(Modifier.height(32.dp))
        if (remaining > 0) {
            Text(
                text = "$remaining",
                style = androidx.compose.material3.MaterialTheme.typography.displayMedium,
                color = LocalContentColor.current,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Espera antes de decidir si abres ${appLabel.ifEmpty { "esta app" }}",
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = LocalContentColor.current,
            )
        } else {
            Button(onClick = onContinue) { Text("Continuar de todas formas") }
        }
        Spacer(Modifier.height(24.dp))
        TextButton(onClick = onGoHome) {
            Text("Mejor no, volver al inicio", color = LocalContentColor.current)
        }
    }
}
