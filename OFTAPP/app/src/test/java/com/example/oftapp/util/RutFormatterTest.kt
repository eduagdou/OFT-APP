package com.example.oftapp.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RutFormatterTest {

    @Test
    fun `formatea rut sin separadores y permite K`() {
        assertEquals("1.111.111-0", RutFormatter.formatear("11111110"))
        assertEquals("11.111.111-K", RutFormatter.formatear("11111111k"))
    }

    @Test
    fun `valida formato con grupos y maximo de ocho digitos`() {
        assertTrue(RutFormatter.esValidoSintacticamente("1.111.111-0"))
        assertTrue(RutFormatter.esValidoSintacticamente("11.111.111-K"))
        assertFalse(RutFormatter.esValidoSintacticamente("11111110"))
        assertFalse(RutFormatter.esValidoSintacticamente("1234.567-8"))
        assertFalse(RutFormatter.esValidoSintacticamente("123.456.789-0"))
    }
}
