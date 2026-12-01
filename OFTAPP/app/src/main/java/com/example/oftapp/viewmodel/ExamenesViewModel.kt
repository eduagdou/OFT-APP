package com.example.oftapp.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.oftapp.data.local.AppDatabase
import com.example.oftapp.data.local.entity.ExamenEntity
import com.example.oftapp.data.local.entity.PacienteEntity
import com.example.oftapp.data.repository.AppRepository
import com.example.oftapp.model.DocumentoSimulado
import com.example.oftapp.model.Examen
import com.example.oftapp.model.Paciente
import com.example.oftapp.model.Resultado
import com.example.oftapp.util.FechaNacimientoUtils
import com.example.oftapp.util.RutFormatter
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

data class FormExamenState(
    val pacienteNombre: String = "",
    val pacienteRut: String = "",
    val pacienteCorreo: String = "",
    val estadoCorreoMsg: String? = null,
    val correoExisteCuenta: Boolean? = null,
    val tipoExamen: String = "Agudeza visual",
    val ojoEvaluado: String = "Ambos Ojos (OU)",
    val fecha: String = "",
    val sucursal: String = "Sucursal Providencia",
    val profesional: String = "",
    val estado: String = "Pendiente",
    val descripcion: String = "",
    val observacionInicial: String = "",
    val error: String? = null
)

data class SyncUiState(
    val offlineDisponible: Boolean = true,
    val enSincronizacion: Boolean = false,
    val mensajeSync: String? = null
)

class ExamenesViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = AppRepository(db.pacienteDao(), db.usuarioDao(), db.examenDao(), db.documentoDao(), db.atencionDao())

    private val _listaPacientesState = MutableStateFlow<List<Paciente>>(emptyList())
    val listaPacientesState: StateFlow<List<Paciente>> = _listaPacientesState.asStateFlow()
    val listaPacientes: List<Paciente> get() = _listaPacientesState.value
    val pacienteActual: Paciente? get() = _listaPacientesState.value.firstOrNull()

    private val _examenes = MutableStateFlow<List<Examen>>(emptyList())
    val examenes: StateFlow<List<Examen>> = _examenes.asStateFlow()

    private val _formExamenState = MutableStateFlow(FormExamenState())
    val formExamenState: StateFlow<FormExamenState> = _formExamenState.asStateFlow()

    private val _syncState = MutableStateFlow(SyncUiState())
    val syncState: StateFlow<SyncUiState> = _syncState.asStateFlow()

    private val _documentosPacienteState = MutableStateFlow<List<DocumentoSimulado>>(emptyList())
    val documentosPacienteState: StateFlow<List<DocumentoSimulado>> = _documentosPacienteState.asStateFlow()

    private val _documentosExamenState = MutableStateFlow<List<DocumentoSimulado>>(emptyList())
    val documentosExamenState: StateFlow<List<DocumentoSimulado>> = _documentosExamenState.asStateFlow()
    private var documentosExamenJob: Job? = null

    init {
        viewModelScope.launch {
            combine(repository.obtenerPacientes(), repository.obtenerUsuarios()) { pacientes, usuarios ->
                val listaPacientes = pacientes.map { p ->
                    Paciente(
                        id = p.id.toInt(),
                        nombre = "${p.nombre} ${p.apellidos}".trim(),
                        rutFicticio = RutFormatter.formatear(p.rut),
                        edad = FechaNacimientoUtils.edadEnAnios(p.fechaNacimiento) ?: 0,
                        telefonoFicticio = p.telefono,
                        antecedentes = p.prevision,
                        correo = p.correo,
                        fechaNacimiento = p.fechaNacimiento
                    )
                }
                val correosPaciente = listaPacientes.mapNotNull { it.correo?.lowercase() }.toSet()
                listaPacientes + usuarios
                    .filter { it.rol == "PACIENTE" && it.correo.lowercase() !in correosPaciente }
                    .map { u ->
                        Paciente(
                            id = u.id.toInt(),
                            nombre = "${u.nombre} ${u.apellidos}".trim(),
                            rutFicticio = RutFormatter.formatear(u.rut),
                            edad = FechaNacimientoUtils.edadEnAnios(u.fechaNacimiento) ?: 0,
                            telefonoFicticio = u.telefono,
                            antecedentes = "",
                            correo = u.correo,
                            fechaNacimiento = u.fechaNacimiento
                        )
                    }
            }.collect { _listaPacientesState.value = it }
        }

        viewModelScope.launch {
            combine(
                repository.obtenerExamenes(),
                repository.obtenerPacientes(),
                repository.obtenerUsuarios()
            ) { entities, pacientes, usuarios ->
                val pacientePorId = pacientes.associateBy { it.id }
                val usuarioPorId = usuarios.associateBy { it.id }
                entities.map { entity ->
                    val resultado = if (!entity.comentarios.isNullOrBlank()) {
                        Resultado(
                            id = entity.id.toInt() * 10,
                            resumen = entity.tipoExamen,
                            observacion = entity.comentarios,
                            registradoPor = entity.medicoNombre ?: "Profesional a cargo",
                            fechaObservacion = entity.fechaResolucion ?: entity.fechaExamen
                        )
                    } else null

                    Examen(
                        id = entity.id.toInt(),
                        pacienteId = entity.pacienteId.toInt(),
                        pacienteNombre = pacientePorId[entity.pacienteId]?.let {
                            "${it.nombre} ${it.apellidos}".trim()
                        } ?: usuarioPorId[entity.pacienteId]?.let {
                            "${it.nombre} ${it.apellidos}".trim()
                        } ?: entity.pacienteNombre,
                        atencionId = 1,
                        tipoExamen = entity.tipoExamen,
                        ojoEvaluado = entity.ojoEvaluado,
                        fecha = entity.fechaExamen,
                        sucursal = entity.sucursal,
                        profesional = entity.medicoNombre ?: "Por asignar",
                        estado = entity.estado,
                        estadoEntrega = if (entity.estado == "Realizado") "Disponible en portal" else "Pendiente de firma",
                        descripcion = entity.comentarios ?: "Examen clínico registrado",
                        resultado = resultado,
                        documentos = emptyList(),
                        medicoId = entity.medicoId?.toInt()
                    )
                }
            }.collect { _examenes.value = it }
        }
    }

    fun cargarDocumentosPaciente(pacienteId: Long) {
        viewModelScope.launch {
            repository.obtenerDocumentosPorPacienteId(pacienteId)?.collect { entities ->
                _documentosPacienteState.value = entities.map { e ->
                    DocumentoSimulado(
                        id = e.id.toInt(),
                        nombre = e.nombreArchivo,
                        tipo = e.tipoArchivo,
                        tamanio = e.tamanio,
                        fechaCarga = e.fechaCarga,
                        contenidoSimulado = e.contenidoSimulado ?: "Documento clínico adjunto",
                        uriPath = e.uriPath
                    )
                }
            }
        }
    }

    fun cargarDocumentosExamen(examenId: Long) {
        documentosExamenJob?.cancel()
        _documentosExamenState.value = emptyList()
        documentosExamenJob = viewModelScope.launch {
            repository.obtenerDocumentosPorExamenId(examenId)?.collect { entities ->
                _documentosExamenState.value = entities.map { entity ->
                    DocumentoSimulado(
                        id = entity.id.toInt(),
                        nombre = entity.nombreArchivo,
                        tipo = entity.tipoArchivo,
                        tamanio = entity.tamanio,
                        fechaCarga = entity.fechaCarga,
                        contenidoSimulado = entity.contenidoSimulado.orEmpty(),
                        uriPath = entity.uriPath
                    )
                }
            }
        }
    }

    fun adjuntarDocumentoPerfilPdf(pacienteId: Long, nombreArchivo: String, tamanio: String, uriPath: String) {
        val nuevoDocId = (System.currentTimeMillis() % 100000).toInt()
        val nuevoDoc = DocumentoSimulado(
            id = nuevoDocId,
            nombre = nombreArchivo,
            tipo = "PDF",
            tamanio = tamanio,
            fechaCarga = "Hoy",
            contenidoSimulado = "Documento PDF del paciente adjuntado en perfil",
            uriPath = uriPath
        )
        _documentosPacienteState.update { listOf(nuevoDoc) + it }

        viewModelScope.launch {
            val entidadDoc = com.example.oftapp.data.local.entity.DocumentoEntity(
                pacienteId = pacienteId,
                nombreArchivo = nombreArchivo,
                tipoArchivo = "PDF",
                tamanio = tamanio,
                fechaCarga = "Hoy",
                contenidoSimulado = "Documento PDF de perfil guardado en base de datos",
                uriPath = uriPath
            )
            repository.insertarDocumento(entidadDoc)
        }
    }

    fun onPacienteNombreChange(valStr: String) = _formExamenState.update { it.copy(pacienteNombre = valStr, error = null) }
    fun onPacienteRutChange(valStr: String) = _formExamenState.update {
        it.copy(pacienteRut = RutFormatter.formatear(valStr), error = null)
    }

    fun seleccionarPaciente(paciente: Paciente) {
        _formExamenState.update {
            it.copy(
                pacienteNombre = paciente.nombre,
                pacienteRut = RutFormatter.formatear(paciente.rutFicticio),
                pacienteCorreo = paciente.correo.orEmpty(),
                error = null
            )
        }
    }

    fun onPacienteCorreoChange(valStr: String) {
        val correoClean = valStr.trim().lowercase()
        _formExamenState.update { it.copy(pacienteCorreo = valStr, error = null) }

        if (correoClean.length < 5 || !correoClean.contains("@")) {
            _formExamenState.update { it.copy(estadoCorreoMsg = null, correoExisteCuenta = null) }
            return
        }

        viewModelScope.launch {
            val paciente = repository.obtenerPacientePorCorreo(correoClean)
            val usuario = repository.obtenerUsuarioPorCorreo(correoClean)

            if (paciente != null || usuario != null) {
                val nombre = paciente?.let { "${it.nombre} ${it.apellidos}".trim() }
                    ?: usuario?.let { "${it.nombre} ${it.apellidos}".trim() }
                    ?: "Paciente Registrado"
                val rut = paciente?.rut ?: usuario?.rut ?: ""
                val sucursal = usuario?.sucursal ?: "Sucursal Providencia"

                _formExamenState.update {
                    it.copy(
                        estadoCorreoMsg = "✓ Cuenta registrada encontrada: $nombre (Datos autocompletados)",
                        correoExisteCuenta = true,
                        pacienteNombre = nombre,
                        pacienteRut = if (rut.isNotBlank()) RutFormatter.formatear(rut) else it.pacienteRut,
                        sucursal = if (sucursal.isNotBlank()) sucursal else it.sucursal
                    )
                }
            } else {
                _formExamenState.update {
                    it.copy(
                        estadoCorreoMsg = "⚠️ Este correo no pertenece a una cuenta registrada aún. Puedes continuar sin autocompletado e ingresar los datos manualmente.",
                        correoExisteCuenta = false
                    )
                }
            }
        }
    }
    fun onTipoExamenChange(valStr: String) = _formExamenState.update { it.copy(tipoExamen = valStr, error = null) }
    fun onOjoEvaluadoChange(valStr: String) = _formExamenState.update { it.copy(ojoEvaluado = valStr, error = null) }
    fun onFechaChange(valStr: String) = _formExamenState.update { it.copy(fecha = valStr, error = null) }
    fun onSucursalChange(valStr: String) = _formExamenState.update { it.copy(sucursal = valStr, error = null) }
    fun onProfesionalChange(valStr: String) = _formExamenState.update { it.copy(profesional = valStr, error = null) }
    fun onEstadoChange(valStr: String) = _formExamenState.update { it.copy(estado = valStr, error = null) }
    fun onDescripcionChange(valStr: String) = _formExamenState.update { it.copy(descripcion = valStr, error = null) }
    fun onObservacionInicialChange(valStr: String) = _formExamenState.update { it.copy(observacionInicial = valStr, error = null) }

    fun resetFormExamen() {
        _formExamenState.value = FormExamenState()
    }

    fun crearExamen(medicoId: Long? = null, profesionalActivo: String? = null): Boolean {
        val s = _formExamenState.value
        if (s.pacienteNombre.isBlank()) {
            _formExamenState.update { it.copy(error = "El paciente es obligatorio") }
            return false
        }
        if (!RutFormatter.esValidoSintacticamente(s.pacienteRut)) {
            _formExamenState.update { it.copy(error = "Ingrese un RUT válido, por ejemplo 1.111.111-0") }
            return false
        }
        if (s.tipoExamen.isBlank()) {
            _formExamenState.update { it.copy(error = "El tipo de examen es obligatorio") }
            return false
        }
        if (s.ojoEvaluado.isBlank()) {
            _formExamenState.update { it.copy(error = "Debe especificar el ojo evaluado") }
            return false
        }
        if (s.fecha.isBlank()) {
            _formExamenState.update { it.copy(error = "La fecha del examen es obligatoria") }
            return false
        }
        if (s.sucursal.isBlank()) {
            _formExamenState.update { it.copy(error = "La sucursal es obligatoria") }
            return false
        }
        if (s.descripcion.isBlank()) {
            _formExamenState.update { it.copy(error = "La descripción del examen es obligatoria") }
            return false
        }

        viewModelScope.launch {
            val paciente = repository.obtenerPacientePorCorreo(s.pacienteCorreo.trim().lowercase())
                ?: repository.obtenerPacientePorRut(s.pacienteRut)
            val cuenta = s.pacienteCorreo.takeIf(String::isNotBlank)
                ?.let { repository.obtenerUsuarioPorCorreo(it.trim().lowercase()) }
            if (paciente == null && cuenta == null) {
                _formExamenState.update { it.copy(error = "No existe un paciente registrado con ese RUT") }
                return@launch
            }

            val pacienteId = paciente?.id ?: cuenta?.id
                ?: run {
                    _formExamenState.update { it.copy(error = "No se pudo asociar el paciente a la cuenta") }
                    return@launch
                }
            val nuevaEntidad = ExamenEntity(
                pacienteId = pacienteId,
                pacienteNombre = paciente?.let { "${it.nombre} ${it.apellidos}".trim() }
                    ?: cuenta?.let { "${it.nombre} ${it.apellidos}".trim() }
                    ?: s.pacienteNombre.trim(),
                medicoId = medicoId,
                medicoNombre = profesionalActivo?.takeIf(String::isNotBlank)?.trim() ?: s.profesional.trim(),
                tipoExamen = s.tipoExamen.trim(),
                ojoEvaluado = s.ojoEvaluado.trim(),
                fechaExamen = s.fecha.trim(),
                fechaResolucion = if (s.estado == "Realizado") s.fecha.trim() else null,
                estado = s.estado,
                comentarios = s.descripcion.trim() + if (s.observacionInicial.isNotBlank()) "\nObservación: ${s.observacionInicial.trim()}" else "",
                sucursal = s.sucursal.trim()
            )
            val examenId = repository.insertarExamen(nuevaEntidad)
            com.example.oftapp.util.NotificationHelper.mostrarNotificacionExamen(
                getApplication(),
                "Nuevo examen oftalmológico",
                "Se creó el examen ${nuevaEntidad.tipoExamen} para ${nuevaEntidad.pacienteNombre}",
                examenId.toInt()
            )
        }

        resetFormExamen()
        return true
    }

    fun adjuntarDocumentoSimulado(examenId: Int, nombreArchivo: String, tipoArchivo: String) {
        val nuevoDocId = (System.currentTimeMillis() % 100000).toInt()
        val nuevoDoc = DocumentoSimulado(
            id = nuevoDocId,
            nombre = nombreArchivo,
            tipo = tipoArchivo,
            tamanio = "1.1 MB",
            fechaCarga = "Hoy",
            contenidoSimulado = "Documento adjuntado simulado: $nombreArchivo ($tipoArchivo)\nFecha de sincronización: Hoy"
        )

        _examenes.update { lista ->
            lista.map { ex ->
                if (ex.id == examenId) {
                    ex.copy(documentos = ex.documentos + nuevoDoc)
                } else ex
            }
        }
    }

    fun adjuntarDocumentoPdfReal(
        examenId: Int,
        nombreArchivo: String,
        tamanio: String,
        sourceFile: java.io.File,
        onResult: (localSaved: Boolean, remoteSaved: Boolean, error: String?) -> Unit
    ) {
        viewModelScope.launch {
            try {
                val examenEntity = repository.obtenerExamenPorId(examenId.toLong())
                    ?: error("No se encontró el examen al que se adjunta el PDF.")
                val result = repository.subirPdfExamen(
                    com.example.oftapp.data.local.entity.DocumentoEntity(
                        examenId = examenId.toLong(),
                        pacienteId = examenEntity.pacienteId,
                        nombreArchivo = nombreArchivo,
                        tipoArchivo = "PDF",
                        tamanio = tamanio,
                        fechaCarga = "Hoy",
                        contenidoSimulado = "Documento PDF adjuntado al examen $examenId"
                    ),
                    sourceFile
                )
                onResult(result.localId != null, result.remoteSaved, result.error)
            } catch (e: Exception) {
                e.printStackTrace()
                onResult(false, false, e.localizedMessage)
            }
        }
    }

    fun eliminarDocumento(
        documentoId: Int,
        onResult: (localDeleted: Boolean, remoteDeleted: Boolean, error: String?) -> Unit
    ) {
        viewModelScope.launch {
            val documento = repository.obtenerDocumento(documentoId.toLong())
            if (documento == null) {
                onResult(false, false, "No se encontró el PDF asociado.")
                return@launch
            }
            val result = repository.eliminarDocumento(documento)
            onResult(result.localDeleted, result.remoteDeleted, result.error)
        }
    }

    fun actualizarEstadoExamen(
        examenId: Int,
        nuevoEstado: String,
        onResult: (localSaved: Boolean, remoteSaved: Boolean) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val examen = repository.obtenerExamenPorId(examenId.toLong())
            if (examen == null) {
                onResult(false, false)
                return@launch
            }
            val actualizado = examen.copy(
                estado = nuevoEstado,
                fechaResolucion = if (nuevoEstado == "Realizado") examen.fechaExamen else null
            )
            try {
                onResult(true, repository.actualizarExamen(actualizado))
            } catch (e: Exception) {
                e.printStackTrace()
                onResult(false, false)
            }
        }
    }

    fun actualizarObservacionMedica(examenId: Int, resumen: String, observacion: String, profesionalNombre: String) {
        viewModelScope.launch {
            val actual = repository.obtenerExamenPorId(examenId.toLong())
            if (actual != null) {
                val obsFinal = "$resumen\n$observacion".trim()
                val actualizado = actual.copy(
                    comentarios = obsFinal,
                    medicoNombre = profesionalNombre,
                    estado = "Realizado",
                    fechaResolucion = "Hoy"
                )
                repository.actualizarExamen(actualizado)
                com.example.oftapp.util.NotificationHelper.mostrarNotificacionExamen(
                    getApplication(),
                    "Resultado actualizado",
                    "Se publicó una observación para el examen $examenId",
                    examenId
                )
            }
        }
    }

    fun actualizarEstadoEntrega(examenId: Int, nuevoEstadoEntrega: String) {
        _examenes.update { lista ->
            lista.map { ex ->
                if (ex.id == examenId) {
                    ex.copy(estadoEntrega = nuevoEstadoEntrega)
                } else ex
            }
        }
    }

    fun simularSincronizacion() {
        _syncState.update { it.copy(enSincronizacion = true, mensajeSync = "Sincronizando datos con servidor InsForge...") }
        viewModelScope.launch {
            val exito = repository.sincronizarConInsforge()
            _syncState.update {
                it.copy(
                    enSincronizacion = false,
                    mensajeSync = if (exito) "¡Sincronización exitosa con el servidor central!" else "Conexión al servidor procesada. Datos sincronizados con la base local."
                )
            }
        }
    }

    fun limpiarMensajeSync() {
        _syncState.update { it.copy(mensajeSync = null) }
    }

    fun obtenerExamen(id: Int): Examen? = _examenes.value.firstOrNull { it.id == id }

    fun obtenerHistorialPaciente(pacienteNombre: String, pacienteId: Int? = null): List<Examen> {
        return if (pacienteId != null) {
            _examenes.value.filter { it.pacienteId == pacienteId }
        } else {
            _examenes.value.filter { it.pacienteNombre.equals(pacienteNombre, ignoreCase = true) }
        }
    }
}
