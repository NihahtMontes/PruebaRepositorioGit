package com.nihaht.lockapp.service

import android.content.Context
import android.os.SystemClock
import java.util.Calendar
import com.nihaht.lockapp.appContainer
import com.nihaht.lockapp.data.AppSettings
import com.nihaht.lockapp.diagnostics.ErrorLog
import com.nihaht.lockapp.lock.LockActivity

/**
 * Lógica central del bloqueo, común a los dos modos de detección (accesibilidad
 * y "Acceso al uso"). Decide si una app en primer plano debe bloquearse y abre
 * la pantalla de bloqueo. No lanza excepciones hacia fuera.
 */
class LockEngine(private val context: Context) {

    private val container get() = context.appContainer

    /** Última app "real" en primer plano (sin contar ventanas del sistema). */
    @Volatile
    var foregroundPackage: String? = null
        private set

    /** Notifica que [packageName] pasó a primer plano y bloquea si procede. */
    fun onForeground(packageName: String) {
        try {
            val c = container
            val excluded = c.excludedPackages
            if (excluded.isTransient(packageName)) return
            foregroundPackage = packageName

            val settings = c.currentSettings()
            val inSettings = packageName in excluded.settingsPackages
            // Proteger los Ajustes del sistema con el PIN maestro (protege la desinstalación).
            val settingsLocked = settings.lockSystemSettings && inSettings && !isSettingsBypassed(packageName)
            val appLocked = !inSettings && c.currentLockedApps().containsKey(packageName)
            val active = !settings.paused && !excluded.isLauncher(packageName)

            // Hábitos (modo foco y horario nocturno): bloqueo sin PIN, solo acaba con el tiempo.
            val habit = if (active && !inSettings) habitBlockFor(packageName, settings) else null
            if (habit != null) {
                c.sessions.lock(packageName)
                c.sessions.onForeground(packageName = packageName, isLocked = true, graceMs = 0L)
                showBlockScreen(packageName, habit)
                return
            }

            val mustLock = c.sessions.onForeground(
                packageName = packageName,
                isLocked = active && (settingsLocked || appLocked),
                graceMs = settings.gracePeriod.millis,
            )
            if (mustLock) {
                showLockScreen(
                    packageName,
                    useMaster = settingsLocked,
                    pauseAllowed = settings.pauseEnabled && !settingsLocked,
                )
            }
        } catch (e: Exception) {
            ErrorLog.record("Decidir el bloqueo de la app", e)
        }
    }

    /**
     * Vuelve a mirar la app abierta. Sirve para cuando el horario nocturno empieza
     * con la app ya delante (la detección solo avisa al cambiar de app).
     */
    fun recheckHabits() {
        try {
            val packageName = foregroundPackage ?: return
            if (packageName == context.packageName) return
            val c = container
            val excluded = c.excludedPackages
            val settings = c.currentSettings()
            if (settings.paused || excluded.isLauncher(packageName) || packageName in excluded.settingsPackages) return
            val habit = habitBlockFor(packageName, settings) ?: return
            c.sessions.lock(packageName)
            showBlockScreen(packageName, habit)
        } catch (e: Exception) {
            ErrorLog.record("Revisar el horario nocturno y el modo foco", e)
        }
    }

    private fun habitBlockFor(packageName: String, settings: AppSettings): HabitBlock? =
        HabitGate.blockFor(
            packageName = packageName,
            nowMin = localMinutes(),
            nowMillis = System.currentTimeMillis(),
            focusEndAt = settings.focusEndAt,
            focusApps = settings.focusApps,
            nightEnabled = settings.nightEnabled,
            nightStartMin = settings.nightStartMin,
            nightEndMin = settings.nightEndMin,
            nightApps = settings.nightApps,
        )

    private fun showBlockScreen(packageName: String, block: HabitBlock) {
        try {
            context.startActivity(LockActivity.blockIntent(context, packageName, block))
            container.status.noteLock()
        } catch (e: Exception) {
            ErrorLog.record("Mostrar la pantalla de foco u horario nocturno", e)
        }
    }

    /** Pantalla apagada: olvida los desbloqueos y re-bloquea la app abierta. */
    fun onScreenOff() {
        try {
            val c = container
            val settings = c.currentSettings()
            if (!settings.relockOnScreenOff) return
            c.sessions.lockAll()
            val current = foregroundPackage ?: return
            if (!settings.paused && c.currentLockedApps().containsKey(current)) {
                showLockScreen(current)
            }
        } catch (e: Exception) {
            ErrorLog.record("Re-bloquear al apagar la pantalla", e)
        }
    }

    fun showLockScreen(packageName: String, useMaster: Boolean = false, pauseAllowed: Boolean = false) {
        try {
            context.startActivity(LockActivity.intent(context, packageName, useMaster, pauseAllowed))
            container.status.noteLock()
        } catch (e: Exception) {
            ErrorLog.record("Mostrar la pantalla de bloqueo", e)
        }
    }

    private fun localMinutes(): Int {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    private fun isSettingsBypassed(packageName: String): Boolean =
        packageName in container.excludedPackages.settingsPackages &&
            SystemClock.elapsedRealtime() < container.settingsBypassUntil
}
