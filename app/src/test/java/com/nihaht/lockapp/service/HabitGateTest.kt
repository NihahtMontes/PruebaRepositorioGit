package com.nihaht.lockapp.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitGateTest {

    @Test
    fun `ventana que no cruza medianoche`() {
        // 9:00 a 17:00
        assertTrue(HabitGate.withinWindow(10 * 60, 9 * 60, 17 * 60))
        assertFalse(HabitGate.withinWindow(8 * 60, 9 * 60, 17 * 60))
        assertFalse(HabitGate.withinWindow(17 * 60, 9 * 60, 17 * 60)) // fin exclusivo
    }

    @Test
    fun `ventana que cruza medianoche (23 a 7)`() {
        val start = 23 * 60
        val end = 7 * 60
        assertTrue(HabitGate.withinWindow(23 * 60, start, end))      // justo al empezar
        assertTrue(HabitGate.withinWindow(2 * 60, start, end))       // madrugada
        assertTrue(HabitGate.withinWindow(6 * 60 + 59, start, end))  // casi al final
        assertFalse(HabitGate.withinWindow(7 * 60, start, end))      // fin exclusivo
        assertFalse(HabitGate.withinWindow(12 * 60, start, end))     // mediodía
        assertFalse(HabitGate.withinWindow(22 * 60, start, end))     // antes
    }

    @Test
    fun `ventana vacia si inicio igual a fin`() {
        assertFalse(HabitGate.withinWindow(5 * 60, 7 * 60, 7 * 60))
    }

    @Test
    fun `foco activo y restante`() {
        val now = 1_000_000L
        assertTrue(HabitGate.focusActive(now + 60_000, now))
        assertFalse(HabitGate.focusActive(now, now))
        assertFalse(HabitGate.focusActive(now - 1, now))
        assertEquals(0, HabitGate.focusRemainingMin(now, now))
        assertEquals(1, HabitGate.focusRemainingMin(now + 1, now))      // redondea hacia arriba
        assertEquals(10, HabitGate.focusRemainingMin(now + 10 * 60_000, now))
    }

    private fun block(pkg: String, nowMin: Int, focusEndAt: Long, nightEnabled: Boolean = true) =
        HabitGate.blockFor(
            packageName = pkg,
            nowMin = nowMin,
            nowMillis = 1_000_000L,
            focusEndAt = focusEndAt,
            focusApps = setOf("yt", "ig"),
            nightEnabled = nightEnabled,
            nightStartMin = 23 * 60,
            nightEndMin = 7 * 60,
            nightApps = setOf("yt", "chrome"),
        )

    @Test
    fun `bloqueo de habitos - foco manda sobre la noche`() {
        val focusOn = 1_000_000L + 30 * 60_000
        val focusOff = 0L
        assertEquals(HabitBlock.FOCUS, block("yt", 23 * 60 + 30, focusOn))     // en ambas listas: foco
        assertEquals(HabitBlock.NIGHT, block("chrome", 23 * 60 + 30, focusOn)) // solo noche
        assertEquals(HabitBlock.FOCUS, block("ig", 12 * 60, focusOn))          // foco de día
        assertEquals(null, block("ig", 12 * 60, focusOff))                     // sin foco
        assertEquals(HabitBlock.NIGHT, block("yt", 3 * 60, focusOff))          // madrugada
        assertEquals(null, block("yt", 3 * 60, focusOff, nightEnabled = false))
        assertEquals(null, block("whatsapp", 3 * 60, focusOn))                 // no está en ninguna lista
    }
}
