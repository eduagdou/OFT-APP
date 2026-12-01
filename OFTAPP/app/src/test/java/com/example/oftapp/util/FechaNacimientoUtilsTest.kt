package com.example.oftapp.util

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FechaNacimientoUtilsTest {

    @Test
    fun `calcula edad antes y despues del aniversario`() {
        val antesDelCumpleanos = fecha(2026, Calendar.JUNE, 14)
        val despuesDelCumpleanos = fecha(2026, Calendar.JUNE, 15)

        assertEquals(23, FechaNacimientoUtils.edadEnAnios("2002-06-15", antesDelCumpleanos))
        assertEquals(24, FechaNacimientoUtils.edadEnAnios("2002-06-15", despuesDelCumpleanos))
    }

    @Test
    fun `rechaza fechas inexistentes y futuras`() {
        assertFalse(FechaNacimientoUtils.esFechaValida("2020-02-30", fecha(2026, Calendar.JUNE, 15)))
        assertFalse(FechaNacimientoUtils.esFechaValida("2026-06-16", fecha(2026, Calendar.JUNE, 15)))
        assertNull(FechaNacimientoUtils.edadEnAnios("2026-06-16", fecha(2026, Calendar.JUNE, 15)))
    }

    @Test
    fun `formatea la fecha seleccionada para mostrarla`() {
        assertEquals("15/06/2002", FechaNacimientoUtils.aFormatoVisible("2002-06-15"))
        assertTrue(FechaNacimientoUtils.esFechaValida("2002-06-15", fecha(2026, Calendar.JUNE, 15)))
    }

    private fun fecha(year: Int, month: Int, day: Int): Calendar =
        Calendar.getInstance().apply {
            set(year, month, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
}
