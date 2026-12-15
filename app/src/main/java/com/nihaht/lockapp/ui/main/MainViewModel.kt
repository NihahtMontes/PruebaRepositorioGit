package com.nihaht.lockapp.ui.main

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nihaht.lockapp.appContainer
import com.nihaht.lockapp.data.AppSettings
import com.nihaht.lockapp.data.GracePeriod
import com.nihaht.lockapp.data.LockBackground
import com.nihaht.lockapp.diagnostics.launchSafe
import com.nihaht.lockapp.security.Authenticator
import com.nihaht.lockapp.security.CredentialKind
import com.nihaht.lockapp.security.PinCredential
import com.nihaht.lockapp.ui.components.ChosenCredential
import com.nihaht.lockapp.ui.components.BiometricHelper
import com.nihaht.lockapp.ui.components.PinEntryController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import java.io.IOException

/** Estado de la puerta de entrada a LockApp (protegida por el PIN maestro). */
enum class Gate { LOADING, SETUP, LOCKED, UNLOCKED }

enum class ChangeMasterStep { VERIFY, NEW_PIN, DONE }

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = application.appContainer

    val settings: StateFlow<AppSettings?> = container.settingsState

    private val unlocked = MutableStateFlow(false)

    val gate: StateFlow<Gate> = combine(settings, unlocked) { s, isUnlocked ->
        when {
            s == null -> Gate.LOADING
            !s.hasMasterPin -> Gate.SETUP
            isUnlocked -> Gate.UNLOCKED
            else -> Gate.LOCKED
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Gate.LOADING)

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    /** Teclado de la pantalla de entrada. */
    val masterEntry = PinEntryController(
        scope = viewModelScope,
        verify = { container.authenticator.verifyMaster(it) },
        onSuccess = { unlocked.value = true },
        secretLabel = { if (masterKind() == CredentialKind.PATTERN) "Patrón" else "PIN" },
    )

    /** Teclado para confirmar el PIN maestro actual antes de cambiarlo. */
    val changeMasterEntry = PinEntryController(
        scope = viewModelScope,
        verify = { container.authenticator.verifyMaster(it) },
        onSuccess = { _changeMasterStep.value = ChangeMasterStep.NEW_PIN },
        secretLabel = { if (masterKind() == CredentialKind.PATTERN) "Patrón" else "PIN" },
    )

    private val _changeMasterStep = MutableStateFlow(ChangeMasterStep.VERIFY)
    val changeMasterStep: StateFlow<ChangeMasterStep> = _changeMasterStep.asStateFlow()

    private var backgroundedAt = 0L

    private val _openDiagnostics = MutableStateFlow(false)
    val openDiagnostics: StateFlow<Boolean> = _openDiagnostics.asStateFlow()

    /** Se pidió abrir el diagnóstico (p. ej. desde un aviso de la protección). */
    fun requestDiagnostics() {
        _openDiagnostics.value = true
    }

    fun consumeOpenDiagnostics() {
        _openDiagnostics.value = false
    }

    /** Tipo de la credencial maestra actual (PIN por defecto). */
    fun masterKind(): CredentialKind = settings.value?.masterCredential?.kind ?: CredentialKind.PIN

    fun patternHaptics(): Boolean = settings.value?.patternHaptics ?: true

    private suspend fun buildCredential(chosen: ChosenCredential): PinCredential = when (chosen) {
        is ChosenCredential.Pin -> container.authenticator.createCredential(chosen.pin)
        is ChosenCredential.Pattern -> container.authenticator.createPatternCredential(chosen.nodes)
    }

    fun canUseBiometricForMaster(): Boolean =
        settings.value?.biometricEnabled == true && BiometricHelper.isAvailable(getApplication())

    fun isBiometricHardwareAvailable(): Boolean = BiometricHelper.isAvailable(getApplication())

    fun createMasterCredential(chosen: ChosenCredential) {
        if (_busy.value) return
        launchSafe(container.errors, "No se pudo crear la credencial maestra") {
            _busy.value = true
            try {
                val credential = buildCredential(chosen)
                // Se marca como abierta antes de guardar para no mostrar un instante
                // la pantalla de entrada (ni lanzar la huella).
                unlocked.value = true
                container.settingsRepository.setMasterCredential(credential)
                container.authenticator.resetAttempts(Authenticator.MASTER_ID)
            } catch (e: IOException) {
                unlocked.value = false
                _message.value = "No se pudo guardar. Inténtalo de nuevo"
            } finally {
                _busy.value = false
            }
        }
    }

    fun onMasterBiometricSuccess() {
        launchSafe(container.errors, "No se pudo completar el desbloqueo con huella") { container.authenticator.resetAttempts(Authenticator.MASTER_ID) }
        masterEntry.reset()
        unlocked.value = true
    }

    /** Si LockApp estuvo más de un minuto en segundo plano se vuelve a pedir el PIN maestro. */
    fun onAppForeground() {
        val away = SystemClock.elapsedRealtime() - backgroundedAt
        if (backgroundedAt > 0 && away > RELOCK_AFTER_MS) lockNow()
        backgroundedAt = 0L
        launchSafe(container.errors, "No se pudo comprobar el estado del PIN maestro") {
            masterEntry.startLockout(container.authenticator.remainingLockout(Authenticator.MASTER_ID))
        }
    }

    fun onAppBackground() {
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    fun lockNow() {
        unlocked.value = false
        masterEntry.reset()
    }

    // --- Cambio del PIN maestro ---

    fun startChangeMaster() {
        changeMasterEntry.reset()
        _changeMasterStep.value = ChangeMasterStep.VERIFY
    }

    fun saveNewMasterCredential(chosen: ChosenCredential) {
        if (_busy.value) return
        launchSafe(container.errors, "No se pudo cambiar la credencial maestra") {
            _busy.value = true
            try {
                val credential = buildCredential(chosen)
                container.settingsRepository.setMasterCredential(credential)
                container.authenticator.resetAttempts(Authenticator.MASTER_ID)
                _changeMasterStep.value = ChangeMasterStep.DONE
            } catch (e: IOException) {
                _message.value = "No se pudo guardar. Inténtalo de nuevo"
            } finally {
                _busy.value = false
            }
        }
    }

    fun setPatternHaptics(enabled: Boolean) = update { container.settingsRepository.setPatternHaptics(enabled) }

    // --- Ajustes ---

    fun setBiometricEnabled(enabled: Boolean) = update { container.settingsRepository.setBiometricEnabled(enabled) }

    fun setDetectionMode(mode: com.nihaht.lockapp.data.DetectionMode) = update {
        container.settingsRepository.setDetectionMode(mode)
        container.sessions.lockAll()
        // Reinicia el servicio para que arranque (o pare) la detección por uso.
        com.nihaht.lockapp.service.KeepAliveService.restart(getApplication())
    }

    fun setGracePeriod(period: GracePeriod) = update {
        container.settingsRepository.setGracePeriod(period)
        container.sessions.lockAll()
    }

    fun setRelockOnScreenOff(enabled: Boolean) = update { container.settingsRepository.setRelockOnScreenOff(enabled) }

    fun setPaused(paused: Boolean) = update {
        container.settingsRepository.setPaused(paused)
        if (!paused) container.sessions.lockAll()
    }

    fun setProtectRecents(enabled: Boolean) = update { container.settingsRepository.setProtectRecents(enabled) }

    fun setBackground(background: LockBackground) = update { container.settingsRepository.setBackground(background) }

    fun setIconOption(option: com.nihaht.lockapp.launcher.AppIconOption) = update {
        container.settingsRepository.setIconOption(option)
        com.nihaht.lockapp.launcher.IconManager.apply(getApplication(), option)
    }

    // --- Horario nocturno ---
    fun setNightEnabled(enabled: Boolean) = update { container.settingsRepository.setNightEnabled(enabled) }
    fun setNightWindow(startMin: Int, endMin: Int) = update { container.settingsRepository.setNightWindow(startMin, endMin) }
    fun setNightApps(apps: Set<String>) = update { container.settingsRepository.setNightApps(apps) }

    // --- Modo foco ---
    fun setFocusApps(apps: Set<String>) = update { container.settingsRepository.setFocusApps(apps) }
    fun setFocusDuration(minutes: Int) = update { container.settingsRepository.setFocusDuration(minutes.coerceIn(5, 480)) }

    fun startFocus() = update {
        val s = container.settingsRepository.settings.first()
        val end = System.currentTimeMillis() + s.focusDurationMin.coerceIn(5, 480) * 60_000L
        container.settingsRepository.setFocusEndAt(end)
        container.sessions.lockAll()
    }

    /** Terminar el foco antes exige esperar 10 minutos: se recorta el fin a now+10min. */
    fun requestEndFocus() = update {
        val s = container.settingsRepository.settings.first()
        val now = System.currentTimeMillis()
        if (s.focusEndAt > now) {
            val tenMin = now + 10 * 60_000L
            if (s.focusEndAt > tenMin) container.settingsRepository.setFocusEndAt(tenMin)
        }
    }

    // --- Pantalla de pausa ---
    fun setPauseEnabled(enabled: Boolean) = update { container.settingsRepository.setPauseEnabled(enabled) }
    fun setPausePhrase(text: String) = update { container.settingsRepository.setPausePhrase(text) }
    fun setPauseSeconds(seconds: Int) = update { container.settingsRepository.setPauseSeconds(seconds.coerceIn(0, 300)) }

    // --- Racha ---
    fun setChallengeName(name: String) = update { container.settingsRepository.setChallengeName(name.take(60).ifBlank { "Mi reto" }) }

    fun markTodayDone() = update {
        val s = container.settingsRepository.settings.first()
        val today = java.time.LocalDate.now()
        val todayStr = today.toString()
        if (s.streakLastDate == todayStr) return@update
        val yesterday = today.minusDays(1).toString()
        val newCount = if (s.streakLastDate == yesterday) s.streakCount + 1 else 1
        val newBest = maxOf(s.streakBest, newCount)
        container.settingsRepository.setStreak(newCount, newBest, todayStr)
    }

    /** true si la racha de hoy ya está marcada como cumplida. */
    fun isTodayDone(settings: AppSettings): Boolean =
        settings.streakLastDate == java.time.LocalDate.now().toString()

    fun setImageBackground(uri: Uri) {
        launchSafe(container.errors, "No se pudo cargar la imagen de fondo") {
            _busy.value = true
            try {
                if (container.backgroundStore.saveFromUri(uri)) {
                    container.settingsRepository.setBackground(LockBackground.Image(System.currentTimeMillis()))
                } else {
                    _message.value = "No se pudo cargar la imagen. Prueba con otra foto"
                }
            } finally {
                _busy.value = false
            }
        }
    }

    fun consumeMessage() {
        _message.value = null
    }

    /** Se llama al abrir Ajustes del sistema desde el asistente de permisos. */
    fun allowSystemSettingsTemporarily() = container.allowSettingsTemporarily()

    fun setLockSystemSettings(enabled: Boolean) = update {
        container.settingsRepository.setLockSystemSettings(enabled)
        container.sessions.lockAll()
    }

    /** Desactiva el administrador de dispositivos (se podrá volver a desinstalar). */
    fun deactivateDeviceAdmin() {
        com.nihaht.lockapp.permissions.PermissionChecker.removeAdmin(getApplication())
    }

    private fun update(block: suspend () -> Unit) {
        launchSafe(container.errors, "No se pudo guardar el ajuste") {
            try {
                block()
            } catch (e: IOException) {
                _message.value = "No se pudo guardar el ajuste"
            }
        }
    }

    private companion object {
        const val RELOCK_AFTER_MS = 60_000L
    }
}
