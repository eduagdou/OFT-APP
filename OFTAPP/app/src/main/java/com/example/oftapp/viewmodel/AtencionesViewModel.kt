package com.example.oftapp.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.oftapp.data.local.AppDatabase
import com.example.oftapp.data.local.entity.AtencionEntity
import com.example.oftapp.data.repository.AppRepository
import com.example.oftapp.model.Atencion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FormAtencionState(
    val pacienteNombre: String = "",
    val pacienteRut: String = "",
    val pacienteCorreo: String = "",
    val estadoCorreoMsg: String? = null,
    val correoExisteCuenta: Boolean? = null,
    val fecha: String = "",
    val sucursal: String = "Sucursal Providencia",
    val profesional: String = "",
    val motivo: String = "",
    val error: String? = null
)

class AtencionesViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = AppRepository(db.pacienteDao(), db.usuarioDao(), db.examenDao(), db.documentoDao(), db.atencionDao())

    private val _atenciones = MutableStateFlow<List<Atencion>>(emptyList())
    val atenciones: StateFlow<List<Atencion>> = _atenciones.asStateFlow()

    private val _formState = MutableStateFlow(FormAtencionState())
    val formState: StateFlow<FormAtencionState> = _formState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.obtenerAtenciones()?.collect { entities ->
                if (entities.isNotEmpty()) {
                    _atenciones.value = entities.map { e ->
                        Atencion(
                            id = e.id.toInt(),
                            pacienteId = e.pacienteId.toInt(),
                            pacienteNombre = e.pacienteNombre,
                            pacienteCorreo = e.pacienteCorreo,
                            fecha = e.fecha,
                            sucursal = e.sucursal,
                            profesional = e.medicoNombre ?: "Especialista a cargo",
                            motivo = e.motivo,
                            estado = e.estado
                        )
                    }
                }
            }
        }
    }

    fun onPacienteNombreChange(valStr: String) = _formState.update { it.copy(pacienteNombre = valStr, error = null) }
    fun onPacienteRutChange(valStr: String) = _formState.update { it.copy(pacienteRut = valStr, error = null) }
    fun onFechaChange(valStr: String) = _formState.update { it.copy(fecha = valStr, error = null) }
    fun onSucursalChange(valStr: String) = _formState.update { it.copy(sucursal = valStr, error = null) }
    fun onProfesionalChange(valStr: String) = _formState.update { it.copy(profesional = valStr, error = null) }
    fun onMotivoChange(valStr: String) = _formState.update { it.copy(motivo = valStr, error = null) }

    fun onPacienteCorreoChange(valStr: String) {
        val correoClean = valStr.trim().lowercase()
        _formState.update { it.copy(pacienteCorreo = valStr, error = null) }

        if (correoClean.length < 5 || !correoClean.contains("@")) {
            _formState.update { it.copy(estadoCorreoMsg = null, correoExisteCuenta = null) }
            return
        }

        viewModelScope.launch {
            val paciente = repository.obtenerPacientePorCorreo(correoClean)
            val usuario = repository.obtenerUsuarioPorCorreo(correoClean)

            if (paciente != null || usuario != null) {
                val nombre = paciente?.let { "${it.nombre} ${it.apellidos}".trim() }
                    ?: usuario?.let { "${it.nombre} ${it.apellidos}".trim() }
                    ?: "Paciente Registrado"
                val rut = paciente?.rut ?: usuario?.rut ?: "18.432.109-K"

                _formState.update {
                    it.copy(
                        estadoCorreoMsg = "✓ Cuenta de paciente registrada encontrada: $nombre",
                        correoExisteCuenta = true,
                        pacienteNombre = if (it.pacienteNombre.isBlank()) nombre else it.pacienteNombre,
                        pacienteRut = if (it.pacienteRut.isBlank()) rut else it.pacienteRut
                    )
                }
            } else {
                _formState.update {
                    it.copy(
                        estadoCorreoMsg = "⚠️ El correo aún no está registrado como cuenta. La cita médica quedará vinculada a este email y estará disponible automáticamente cuando el paciente cree su cuenta.",
                        correoExisteCuenta = false
                    )
                }
            }
        }
    }

    fun resetForm() {
        _formState.value = FormAtencionState()
    }

    fun registrarAtencion(): Boolean {
        val s = _formState.value
        if (s.pacienteCorreo.isBlank() || !s.pacienteCorreo.contains("@")) {
            _formState.update { it.copy(error = "Debe ingresar un correo electrónico de paciente válido") }
            return false
        }
        if (s.pacienteNombre.isBlank()) {
            _formState.update { it.copy(error = "El nombre del paciente es obligatorio") }
            return false
        }
        if (s.fecha.isBlank()) {
            _formState.update { it.copy(error = "La fecha de la atención es obligatoria") }
            return false
        }
        if (s.sucursal.isBlank()) {
            _formState.update { it.copy(error = "Debe indicar la sucursal de atención") }
            return false
        }
        if (s.profesional.isBlank()) {
            _formState.update { it.copy(error = "El profesional a cargo es obligatorio") }
            return false
        }
        if (s.motivo.isBlank()) {
            _formState.update { it.copy(error = "El motivo de la atención es obligatorio") }
            return false
        }

        val correoClean = s.pacienteCorreo.trim().lowercase()

        viewModelScope.launch {
            val paciente = repository.obtenerPacientePorCorreo(correoClean)
                ?: repository.obtenerPacientePorRut(s.pacienteRut.trim())

            val pId = paciente?.id?.toInt() ?: (System.currentTimeMillis() % 100000).toInt()
            val rutFinal = s.pacienteRut.ifBlank { paciente?.rut ?: "18.432.109-K" }

            val nuevaAtencion = Atencion(
                id = (_atenciones.value.maxOfOrNull { it.id } ?: 0) + 1,
                pacienteId = pId,
                pacienteNombre = s.pacienteNombre.trim(),
                pacienteCorreo = correoClean,
                fecha = s.fecha.trim(),
                sucursal = s.sucursal.trim(),
                profesional = s.profesional.trim(),
                motivo = s.motivo.trim(),
                estado = "Programada"
            )

            repository.insertarAtencion(AtencionEntity(
                id = nuevaAtencion.id.toLong(),
                pacienteId = nuevaAtencion.pacienteId.toLong(),
                pacienteNombre = nuevaAtencion.pacienteNombre,
                pacienteCorreo = correoClean,
                medicoNombre = nuevaAtencion.profesional,
                sucursal = nuevaAtencion.sucursal,
                fecha = nuevaAtencion.fecha,
                motivo = nuevaAtencion.motivo,
                estado = nuevaAtencion.estado
            ))

            _atenciones.update { listOf(nuevaAtencion) + it }
            resetForm()
        }

        return true
    }
}
