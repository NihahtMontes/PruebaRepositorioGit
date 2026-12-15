package com.nihaht.lockapp.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.nihaht.lockapp.launcher.AppIconOption
import com.nihaht.lockapp.security.PinCredential
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Tiempo durante el que no se vuelve a pedir el PIN tras salir de una app desbloqueada. */
enum class GracePeriod(val millis: Long, val label: String) {
    NONE(0L, "Pedir siempre"),
    SECONDS_30(30_000L, "30 segundos"),
    MINUTE_1(60_000L, "1 minuto"),
    MINUTES_5(300_000L, "5 minutos"),
}

/** Cómo detecta LockApp la app que pasa a primer plano. */
enum class DetectionMode {
    /** Permiso "Acceso al uso" + "Mostrar sobre otras apps". No usa accesibilidad,
     *  así que las apps de banca no se bloquean. Puede haber un parpadeo mínimo. */
    USAGE_ACCESS,

    /** Servicio de accesibilidad: instantáneo y protege Recientes, pero algunas
     *  apps de banca se niegan a funcionar si está activo. */
    ACCESSIBILITY,
}

/** Fondo de la pantalla de bloqueo. */
sealed interface LockBackground {
    data class Solid(val argb: Int) : LockBackground
    data class Gradient(val preset: Int) : LockBackground

    /** Imagen guardada en el almacenamiento interno; [version] cambia con cada imagen nueva. */
    data class Image(val version: Long) : LockBackground
}

data class AppSettings(
    /** PIN maestro: protege la propia LockApp (lista de apps y ajustes). */
    val masterCredential: PinCredential? = null,
    val biometricEnabled: Boolean = true,
    val gracePeriod: GracePeriod = GracePeriod.NONE,
    val relockOnScreenOff: Boolean = true,
    val paused: Boolean = false,
    val detectionMode: DetectionMode = DetectionMode.USAGE_ACCESS,
    /** Pide el PIN maestro al abrir Recientes para que no se vean las miniaturas. */
    val protectRecents: Boolean = true,
    val patternHaptics: Boolean = true,
    /** Pide el PIN maestro al abrir los Ajustes del sistema (protege la desinstalación). */
    val lockSystemSettings: Boolean = false,
    val iconOption: AppIconOption = AppIconOption.DEFAULT,
    // --- Horario nocturno ---
    val nightEnabled: Boolean = false,
    /** Minutos desde medianoche (23:00 = 1380). La ventana puede cruzar la medianoche. */
    val nightStartMin: Int = 23 * 60,
    val nightEndMin: Int = 7 * 60,
    val nightApps: Set<String> = emptySet(),
    // --- Modo foco ---
    val focusApps: Set<String> = emptySet(),
    val focusDurationMin: Int = 60,
    /** Fin del foco en hora del reloj (millis). 0 = foco inactivo. */
    val focusEndAt: Long = 0L,
    // --- Pantalla de pausa ---
    val pauseEnabled: Boolean = false,
    val pausePhrase: String = "Respira. ¿De verdad necesitas esto ahora?",
    val pauseSeconds: Int = 30,
    // --- Contador de racha ---
    val challengeName: String = "Mi reto",
    val streakCount: Int = 0,
    val streakBest: Int = 0,
    /** Último día marcado como cumplido (yyyy-MM-dd). */
    val streakLastDate: String = "",
    val background: LockBackground = LockBackground.Gradient(0),
) {
    val hasMasterPin: Boolean get() = masterCredential != null
}

class SettingsRepository(context: Context) {

    private val store = context.applicationContext.settingsDataStore

    val settings: Flow<AppSettings> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            AppSettings(
                masterCredential = PinCredential.decode(p[MASTER_PIN]),
                biometricEnabled = p[BIOMETRIC] ?: true,
                gracePeriod = GracePeriod.entries.firstOrNull { it.name == p[GRACE] } ?: GracePeriod.NONE,
                relockOnScreenOff = p[RELOCK_SCREEN_OFF] ?: true,
                paused = p[PAUSED] ?: false,
                detectionMode = DetectionMode.entries.firstOrNull { it.name == p[DETECTION_MODE] }
                    ?: DetectionMode.USAGE_ACCESS,
                protectRecents = p[PROTECT_RECENTS] ?: true,
                patternHaptics = p[PATTERN_HAPTICS] ?: true,
                lockSystemSettings = p[LOCK_SYSTEM_SETTINGS] ?: false,
                iconOption = AppIconOption.entries.firstOrNull { it.name == p[ICON_OPTION] } ?: AppIconOption.DEFAULT,
                nightEnabled = p[NIGHT_ENABLED] ?: false,
                nightStartMin = p[NIGHT_START] ?: (23 * 60),
                nightEndMin = p[NIGHT_END] ?: (7 * 60),
                nightApps = p[NIGHT_APPS] ?: emptySet(),
                focusApps = p[FOCUS_APPS] ?: emptySet(),
                focusDurationMin = p[FOCUS_DURATION] ?: 60,
                focusEndAt = p[FOCUS_END_AT] ?: 0L,
                pauseEnabled = p[PAUSE_ENABLED] ?: false,
                pausePhrase = p[PAUSE_PHRASE] ?: "Respira. ¿De verdad necesitas esto ahora?",
                pauseSeconds = p[PAUSE_SECONDS] ?: 30,
                challengeName = p[CHALLENGE_NAME] ?: "Mi reto",
                streakCount = p[STREAK_COUNT] ?: 0,
                streakBest = p[STREAK_BEST] ?: 0,
                streakLastDate = p[STREAK_LAST_DATE] ?: "",
                background = when (p[BG_TYPE]) {
                    BG_SOLID -> LockBackground.Solid(p[BG_VALUE] ?: DEFAULT_SOLID)
                    BG_IMAGE -> LockBackground.Image(p[BG_VERSION] ?: 0L)
                    else -> LockBackground.Gradient(p[BG_VALUE] ?: 0)
                },
            )
        }

    suspend fun setMasterCredential(credential: PinCredential) {
        store.edit { it[MASTER_PIN] = credential.encode() }
    }

    suspend fun setBiometricEnabled(enabled: Boolean) {
        store.edit { it[BIOMETRIC] = enabled }
    }

    suspend fun setGracePeriod(period: GracePeriod) {
        store.edit { it[GRACE] = period.name }
    }

    suspend fun setRelockOnScreenOff(enabled: Boolean) {
        store.edit { it[RELOCK_SCREEN_OFF] = enabled }
    }

    suspend fun setPaused(paused: Boolean) {
        store.edit { it[PAUSED] = paused }
    }

    suspend fun setDetectionMode(mode: DetectionMode) {
        store.edit { it[DETECTION_MODE] = mode.name }
    }

    suspend fun setProtectRecents(enabled: Boolean) {
        store.edit { it[PROTECT_RECENTS] = enabled }
    }

    suspend fun setPatternHaptics(enabled: Boolean) {
        store.edit { it[PATTERN_HAPTICS] = enabled }
    }

    suspend fun setLockSystemSettings(enabled: Boolean) {
        store.edit { it[LOCK_SYSTEM_SETTINGS] = enabled }
    }

    suspend fun setIconOption(option: AppIconOption) {
        store.edit { it[ICON_OPTION] = option.name }
    }

    suspend fun setNightEnabled(enabled: Boolean) { store.edit { it[NIGHT_ENABLED] = enabled } }
    suspend fun setNightWindow(startMin: Int, endMin: Int) {
        store.edit { it[NIGHT_START] = startMin; it[NIGHT_END] = endMin }
    }
    suspend fun setNightApps(apps: Set<String>) { store.edit { it[NIGHT_APPS] = apps } }

    suspend fun setFocusApps(apps: Set<String>) { store.edit { it[FOCUS_APPS] = apps } }
    suspend fun setFocusDuration(minutes: Int) { store.edit { it[FOCUS_DURATION] = minutes } }
    suspend fun setFocusEndAt(endAt: Long) { store.edit { it[FOCUS_END_AT] = endAt } }

    suspend fun setPauseEnabled(enabled: Boolean) { store.edit { it[PAUSE_ENABLED] = enabled } }
    suspend fun setPausePhrase(text: String) { store.edit { it[PAUSE_PHRASE] = text } }
    suspend fun setPauseSeconds(seconds: Int) { store.edit { it[PAUSE_SECONDS] = seconds } }

    suspend fun setChallengeName(name: String) { store.edit { it[CHALLENGE_NAME] = name } }
    suspend fun setStreak(count: Int, best: Int, lastDate: String) {
        store.edit { it[STREAK_COUNT] = count; it[STREAK_BEST] = best; it[STREAK_LAST_DATE] = lastDate }
    }

    suspend fun setBackground(background: LockBackground) {
        store.edit { p ->
            when (background) {
                is LockBackground.Solid -> {
                    p[BG_TYPE] = BG_SOLID
                    p[BG_VALUE] = background.argb
                }
                is LockBackground.Gradient -> {
                    p[BG_TYPE] = BG_GRADIENT
                    p[BG_VALUE] = background.preset
                }
                is LockBackground.Image -> {
                    p[BG_TYPE] = BG_IMAGE
                    p[BG_VERSION] = background.version
                }
            }
        }
    }

    private companion object {
        val MASTER_PIN = stringPreferencesKey("master_pin")
        val BIOMETRIC = booleanPreferencesKey("biometric_enabled")
        val GRACE = stringPreferencesKey("grace_period")
        val RELOCK_SCREEN_OFF = booleanPreferencesKey("relock_screen_off")
        val PAUSED = booleanPreferencesKey("paused")
        val PROTECT_RECENTS = booleanPreferencesKey("protect_recents")
        val PATTERN_HAPTICS = booleanPreferencesKey("pattern_haptics")
        val LOCK_SYSTEM_SETTINGS = booleanPreferencesKey("lock_system_settings")
        val ICON_OPTION = stringPreferencesKey("icon_option")
        val NIGHT_ENABLED = booleanPreferencesKey("night_enabled")
        val NIGHT_START = intPreferencesKey("night_start")
        val NIGHT_END = intPreferencesKey("night_end")
        val NIGHT_APPS = stringSetPreferencesKey("night_apps")
        val FOCUS_APPS = stringSetPreferencesKey("focus_apps")
        val FOCUS_DURATION = intPreferencesKey("focus_duration")
        val FOCUS_END_AT = longPreferencesKey("focus_end_at")
        val PAUSE_ENABLED = booleanPreferencesKey("pause_enabled")
        val PAUSE_PHRASE = stringPreferencesKey("pause_phrase")
        val PAUSE_SECONDS = intPreferencesKey("pause_seconds")
        val CHALLENGE_NAME = stringPreferencesKey("challenge_name")
        val STREAK_COUNT = intPreferencesKey("streak_count")
        val STREAK_BEST = intPreferencesKey("streak_best")
        val STREAK_LAST_DATE = stringPreferencesKey("streak_last_date")
        val DETECTION_MODE = stringPreferencesKey("detection_mode")
        val BG_TYPE = stringPreferencesKey("bg_type")
        val BG_VALUE = intPreferencesKey("bg_value")
        val BG_VERSION = longPreferencesKey("bg_version")

        const val BG_SOLID = "solid"
        const val BG_GRADIENT = "gradient"
        const val BG_IMAGE = "image"
        const val DEFAULT_SOLID = 0xFF101418.toInt()
    }
}
