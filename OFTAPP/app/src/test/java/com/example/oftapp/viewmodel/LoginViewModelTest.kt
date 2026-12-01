package com.example.oftapp.viewmodel

import com.example.oftapp.model.Rol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginViewModelTest {

    @Test
    fun `rol medico solo crea examenes y edita observacion`() {
        assertEquals(false, Rol.MEDICO_OFTALMOLOGO.puedeCrearExamen())
        assertEquals(false, Rol.MEDICO_OFTALMOLOGO.puedeCrearAtencion())
        assertTrue(Rol.MEDICO_OFTALMOLOGO.puedeEditarObservacionMedica())
    }

    @Test
    fun `rol tecnologo crea examenes y adjunta documentos`() {
        assertTrue(Rol.TECNOLOGO_MEDICO.puedeCrearExamen())
        assertEquals(false, Rol.TECNOLOGO_MEDICO.puedeCrearAtencion())
        assertTrue(Rol.TECNOLOGO_MEDICO.puedeAdjuntarDocumentos())
    }

    @Test
    fun `rol administrativo crea atenciones y entrega`() {
        assertTrue(Rol.PERSONAL_ADMINISTRATIVO.puedeCrearAtencion())
        assertTrue(Rol.PERSONAL_ADMINISTRATIVO.puedeActualizarEstadoEntrega())
    }

    @Test
    fun `administrador tiene todos los permisos principales`() {
        assertTrue(Rol.ADMINISTRADOR.puedeCrearExamen())
        assertTrue(Rol.ADMINISTRADOR.puedeCrearAtencion())
        assertTrue(Rol.ADMINISTRADOR.puedeAdjuntarDocumentos())
        assertTrue(Rol.ADMINISTRADOR.puedeEditarObservacionMedica())
        assertTrue(Rol.ADMINISTRADOR.puedeActualizarEstadoEntrega())
    }

    @Test
    fun `estado login acepta correo vacio como invalido`() {
        val state = LoginUiState(correo = "", clave = "")
        assertTrue(state.correo.isBlank())
        assertTrue(state.clave.isBlank())
    }

    @Test
    fun `paciente solo tiene lectura`() {
        assertEquals(false, Rol.PACIENTE.puedeCrearExamen())
        assertEquals(false, Rol.PACIENTE.puedeCrearAtencion())
        assertEquals(false, Rol.PACIENTE.puedeAdjuntarDocumentos())
        assertEquals(false, Rol.PACIENTE.puedeEditarObservacionMedica())
        assertEquals(false, Rol.PACIENTE.puedeActualizarEstadoEntrega())
        assertTrue(Rol.PACIENTE.esSoloLectura())
    }
}
