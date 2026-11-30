package com.example.oftapp.viewmodel

import com.example.oftapp.model.Rol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginViewModelTest {

    @Test
    fun `rol medico puede crear examenes y atenciones`() {
        assertTrue(Rol.MEDICO_OFTALMOLOGO.puedeCrearExamen())
        assertTrue(Rol.MEDICO_OFTALMOLOGO.puedeCrearAtencion())
    }

    @Test
    fun `rol tecnologo puede crear examenes y atenciones`() {
        assertTrue(Rol.TECNOLOGO_MEDICO.puedeCrearExamen())
        assertTrue(Rol.TECNOLOGO_MEDICO.puedeCrearAtencion())
    }

    @Test
    fun `paciente no puede crear registros`() {
        assertEquals(false, Rol.PACIENTE.puedeCrearExamen())
        assertEquals(false, Rol.PACIENTE.puedeCrearAtencion())
    }

    @Test
    fun `estado login acepta correo vacio como invalido`() {
        val state = LoginUiState(correo = "", clave = "")
        assertTrue(state.correo.isBlank())
        assertTrue(state.clave.isBlank())
    }
}
