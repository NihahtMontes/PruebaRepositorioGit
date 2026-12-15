package com.nihaht.lockapp.service

/**
 * Lógica pura (sin Android) de los bloqueos por tiempo: horario nocturno y modo
 * foco. Se separa aquí para poder probarla con tests unitarios.
 */
object HabitGate {

    /**
     * ¿[nowMin] (minutos desde medianoche, 0..1439) está dentro de la ventana
     * [startMin]..[endMin]? La ventana puede cruzar la medianoche (p. ej. 23:00 a 7:00).
     */
    fun withinWindow(nowMin: Int, startMin: Int, endMin: Int): Boolean {
        if (startMin == endMin) return false
        return if (startMin < endMin) {
            nowMin in startMin until endMin
        } else {
            // Cruza medianoche: [start..24h) ∪ [0..end)
            nowMin >= startMin || nowMin < endMin
        }
    }

    /** El foco está activo mientras no se alcance [focusEndAt] (hora del reloj, millis). */
    fun focusActive(focusEndAt: Long, nowMillis: Long): Boolean = focusEndAt > nowMillis

    /** Minutos que quedan de foco (0 si no está activo). */
    fun focusRemainingMin(focusEndAt: Long, nowMillis: Long): Int =
        if (focusEndAt > nowMillis) (((focusEndAt - nowMillis) + 59_999) / 60_000).toInt() else 0

    /**
     * ¿Qué bloqueo de hábitos afecta ahora a [packageName]? El foco manda sobre el
     * horario nocturno. Estos bloqueos no se abren con PIN: solo terminan con el tiempo.
     */
    fun blockFor(
        packageName: String,
        nowMin: Int,
        nowMillis: Long,
        focusEndAt: Long,
        focusApps: Set<String>,
        nightEnabled: Boolean,
        nightStartMin: Int,
        nightEndMin: Int,
        nightApps: Set<String>,
    ): HabitBlock? = when {
        focusActive(focusEndAt, nowMillis) && packageName in focusApps -> HabitBlock.FOCUS
        nightEnabled && packageName in nightApps && withinWindow(nowMin, nightStartMin, nightEndMin) -> HabitBlock.NIGHT
        else -> null
    }
}

/** Bloqueos de hábitos: no se pueden abrir con el PIN mientras duran. */
enum class HabitBlock { FOCUS, NIGHT }
