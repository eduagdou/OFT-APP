package com.example.oftapp.data.repository

import com.example.oftapp.data.local.dao.AtencionDao
import com.example.oftapp.data.local.dao.DocumentoDao
import com.example.oftapp.data.local.dao.ExamenDao
import com.example.oftapp.data.local.dao.PacienteDao
import com.example.oftapp.data.local.dao.UsuarioDao
import com.example.oftapp.data.local.entity.AtencionEntity
import com.example.oftapp.data.local.entity.DocumentoEntity
import com.example.oftapp.data.local.entity.ExamenEntity
import com.example.oftapp.data.local.entity.PacienteEntity
import com.example.oftapp.data.local.entity.UsuarioEntity
import com.example.oftapp.data.remote.InsforgeApiService
import com.example.oftapp.data.remote.InsforgeSignInRequest
import com.example.oftapp.data.remote.InsforgeSignUpRequest
import com.example.oftapp.data.remote.InsforgeSession
import com.example.oftapp.data.remote.InsforgeSessionResponse
import com.example.oftapp.data.remote.InsforgeStorageClient
import com.example.oftapp.data.remote.StoredObject
import com.example.oftapp.util.FechaNacimientoUtils
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DocumentoInsertResult(
    val localId: Long?,
    val remoteSaved: Boolean,
    val error: String? = null
)

data class DocumentoDeleteResult(
    val localDeleted: Boolean,
    val remoteDeleted: Boolean,
    val error: String? = null
)

data class AccountWriteResult(
    val localId: Long,
    val remoteSaved: Boolean,
    val error: String? = null
)

class AppRepository(
    private val pacienteDao: PacienteDao,
    private val usuarioDao: UsuarioDao,
    private val examenDao: ExamenDao,
    private val documentoDao: DocumentoDao? = null,
    private val atencionDao: AtencionDao? = null,
    private val insforgeApi: InsforgeApiService = InsforgeApiService.create()
) {
    private fun longValue(row: JsonObject, key: String, default: Long = 0): Long =
        row.get(key)?.takeUnless { it.isJsonNull }?.asLong ?: default

    private fun intValue(row: JsonObject, key: String, default: Int = 0): Int =
        row.get(key)?.takeUnless { it.isJsonNull }?.asInt ?: default

    private fun stringValue(row: JsonObject, key: String, default: String = ""): String =
        row.get(key)?.takeUnless { it.isJsonNull }?.asString ?: default

    private fun nullableString(row: JsonObject, key: String): String? =
        row.get(key)?.takeUnless { it.isJsonNull }?.asString

    private fun pacienteFromRow(row: JsonObject) = PacienteEntity(
        id = longValue(row, "id"),
        rut = stringValue(row, "rut"),
        nombre = stringValue(row, "nombre"),
        apellidos = stringValue(row, "apellidos"),
        edad = nullableString(row, "fecha_nacimiento")
            ?.let(FechaNacimientoUtils::edadEnAnios) ?: intValue(row, "edad"),
        prevision = stringValue(row, "prevision"),
        telefono = nullableString(row, "telefono") ?: "",
        correo = stringValue(row, "correo"),
        clave = "",
        fechaNacimiento = nullableString(row, "fecha_nacimiento")
    )

    private fun usuarioFromRow(row: JsonObject): UsuarioEntity {
        val correo = stringValue(row, "correo")
        val nombreRaw = stringValue(row, "nombre")
        val apellidosRaw = stringValue(row, "apellidos")
        val nombre = if (
            correo.equals("medico@oftapp.demo", ignoreCase = true) &&
            (nombreRaw + apellidosRaw).contains('\uFFFD')
        ) {
            "Dr. Médico Oftalmólogo"
        } else {
            nombreRaw.replace("M\uFFFDdico", "Médico")
                .replace("Oftalm\uFFFDlogo", "Oftalmólogo")
        }
        return UsuarioEntity(
        id = longValue(row, "id"),
        rut = stringValue(row, "rut"),
        nombre = nombre,
        apellidos = apellidosRaw,
        edad = nullableString(row, "fecha_nacimiento")
            ?.let(FechaNacimientoUtils::edadEnAnios)
            ?: row.get("edad")?.takeUnless { it.isJsonNull }?.asInt,
        telefono = nullableString(row, "telefono") ?: "",
        correo = stringValue(row, "correo"),
        clave = "",
        rol = when (intValue(row, "rol_id", -1)) {
            1 -> "PACIENTE"
            2 -> "MEDICO_OFTALMOLOGO"
            3 -> "TECNOLOGO_MEDICO"
            4 -> "PERSONAL_ADMINISTRATIVO"
            5 -> "ADMINISTRADOR"
            else -> "PACIENTE"
        },
        sucursal = when (intValue(row, "sucursal_id", -1)) {
            1 -> "Sucursal Providencia"
            2 -> "Sucursal Central"
            3 -> "Sucursal Las Condes"
            else -> ""
        },
        fotoPerfilUri = nullableString(row, "foto_perfil_uri"),
        fechaNacimiento = nullableString(row, "fecha_nacimiento")
    )
    }

    private fun atencionFromRow(row: JsonObject) = AtencionEntity(
        id = longValue(row, "id"),
        pacienteId = longValue(row, "paciente_id", 1),
        pacienteNombre = "Paciente ${longValue(row, "paciente_id", 1)}",
        pacienteCorreo = nullableString(row, "paciente_correo"),
        medicoId = row.get("medico_id")?.takeUnless { it.isJsonNull }?.asLong,
        medicoNombre = null,
        sucursalId = row.get("sucursal_id")?.takeUnless { it.isJsonNull }?.asLong,
        sucursal = when (row.get("sucursal_id")?.takeUnless { it.isJsonNull }?.asInt) {
            1 -> "Sucursal Providencia"
            2 -> "Sucursal Central"
            3 -> "Sucursal Las Condes"
            else -> ""
        },
        fecha = stringValue(row, "fecha"),
        motivo = stringValue(row, "motivo"),
        estado = stringValue(row, "estado", "Programada")
    )

    private fun examenFromRow(row: JsonObject) = ExamenEntity(
        id = longValue(row, "id"),
        pacienteId = longValue(row, "paciente_id"),
        pacienteNombre = "Paciente ${longValue(row, "paciente_id")}",
        medicoId = row.get("medico_id")?.takeUnless { it.isJsonNull }?.asLong,
        medicoNombre = null,
        tipoExamen = stringValue(row, "tipo_examen"),
        ojoEvaluado = stringValue(row, "ojo_evaluado"),
        fechaExamen = stringValue(row, "fecha_examen"),
        fechaResolucion = nullableString(row, "fecha_resolucion"),
        estado = stringValue(row, "estado", "Pendiente"),
        comentarios = nullableString(row, "descripcion"),
        sucursal = stringValue(row, "sucursal"),
        archivosAdjuntos = null,
        sincronizado = true
    )

    private fun documentoFromRow(row: JsonObject): DocumentoEntity {
        val contenido = nullableString(row, "contenido_simulado")
        return DocumentoEntity(
            id = longValue(row, "id"),
            examenId = longValue(row, "examen_id"),
            pacienteId = longValue(row, "paciente_id"),
            nombreArchivo = stringValue(row, "nombre_archivo"),
            tipoArchivo = stringValue(row, "tipo_archivo"),
            tamanio = stringValue(row, "tamanio"),
            fechaCarga = stringValue(row, "fecha_carga"),
            contenidoSimulado = contenido,
            uriPath = nullableString(row, "uri_path")
                ?: contenido?.takeIf { InsforgeStorageClient.storedObject(it) != null }
        )
    }

    suspend fun signIn(email: String, password: String): InsforgeSessionResponse? =
        try {
            val response = insforgeApi.signInDirect(
                "https://fcnwbx67.us-east.insforge.app/api/auth/sessions?client_type=mobile",
                InsforgeSignInRequest(email = email, password = password)
            )
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                InsforgeSession.accessToken = body.accessToken
                InsforgeSession.refreshToken = body.refreshToken
                body
            } else null
        } catch (_: Exception) { null }

    suspend fun signUp(email: String, password: String, name: String): InsforgeSessionResponse? =
        try {
            val response = insforgeApi.signUpDirect(
                "https://fcnwbx67.us-east.insforge.app/api/auth/users?client_type=mobile",
                InsforgeSignUpRequest(email, password, name)
            )
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                InsforgeSession.accessToken = body.accessToken
                InsforgeSession.refreshToken = body.refreshToken
                body
            } else null
        } catch (_: Exception) { null }

    suspend fun cerrarSesionInsforge() {
        try {
            insforgeApi.logoutDirect("https://fcnwbx67.us-east.insforge.app/api/auth/logout")
        } catch (_: Exception) {}
        InsforgeSession.accessToken = null
        InsforgeSession.refreshToken = null
    }

    suspend fun sincronizarConInsforge(): Boolean {
        val exito = try {
            val pacientes = insforgeApi.getPacientes()
            if (pacientes.isSuccessful) pacientes.body()?.let { rows -> pacienteDao.insertarTodos(rows.map(::pacienteFromRow)) }

            val usuarios = insforgeApi.getUsuarios()
            if (usuarios.isSuccessful) usuarios.body()?.let { rows -> usuarioDao.insertarTodos(rows.map(::usuarioFromRow)) }

            val examenes = insforgeApi.getExamenes()
            if (examenes.isSuccessful) examenes.body()?.let { rows -> examenDao.insertarTodos(rows.map(::examenFromRow)) }

            val atenciones = insforgeApi.getAtenciones()
            if (atenciones.isSuccessful) atenciones.body()?.let { rows -> atencionDao?.insertarTodos(rows.map(::atencionFromRow)) }

            val documentos = insforgeApi.getDocumentos()
            if (documentos.isSuccessful) documentos.body()?.let { rows -> documentoDao?.insertarTodos(rows.map(::documentoFromRow)) }

            pacientes.isSuccessful && usuarios.isSuccessful && examenes.isSuccessful &&
                atenciones.isSuccessful && documentos.isSuccessful
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }

        val registro = JsonObject().apply {
            addProperty("tabla_afectada", "sincronizacion")
            addProperty("registro_id", 0)
            addProperty("operacion", if (exito) "SYNC_EXITOSO" else "SYNC_ERROR")
            addProperty("timestamp", System.currentTimeMillis())
            addProperty("sincronizado", if (exito) 1 else 0)
        }

        try {
            insforgeApi.crearSyncLog(registro)
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return exito
    }

    // Pacientes
    fun obtenerPacientes(): Flow<List<PacienteEntity>> = pacienteDao.obtenerTodos()
    suspend fun obtenerPacientePorId(id: Long): PacienteEntity? = pacienteDao.obtenerPorId(id)
    suspend fun loginPaciente(correo: String, clave: String): PacienteEntity? = pacienteDao.login(correo, clave)

    suspend fun insertarPaciente(paciente: PacienteEntity): AccountWriteResult {
        val id = pacienteDao.insertar(paciente)
        val remote = JsonObject().apply {
            addProperty("rut", paciente.rut)
            addProperty("nombre", paciente.nombre)
            addProperty("apellidos", paciente.apellidos)
            addProperty("edad", FechaNacimientoUtils.edadEnAnios(paciente.fechaNacimiento) ?: paciente.edad)
            addProperty("prevision", paciente.prevision)
            addProperty("telefono", paciente.telefono)
            addProperty("correo", paciente.correo)
            paciente.fechaNacimiento?.let { addProperty("fecha_nacimiento", it) }
        }
        return try {
            val response = insforgeApi.crearPaciente(remote)
            if (response.isSuccessful) AccountWriteResult(id, true)
            else AccountWriteResult(id, false, "HTTP ${response.code()}")
        } catch (e: Exception) {
            AccountWriteResult(id, false, e.localizedMessage)
        }
    }

    suspend fun actualizarPaciente(paciente: PacienteEntity) = pacienteDao.actualizar(paciente)
    suspend fun obtenerPacientePorCorreo(correo: String): PacienteEntity? = pacienteDao.obtenerPorCorreo(correo)

    // Usuarios (Médicos, Personal, Admin)
    fun obtenerUsuarios(): Flow<List<UsuarioEntity>> = usuarioDao.obtenerTodos()
    fun obtenerMedicos(): Flow<List<UsuarioEntity>> = usuarioDao.obtenerMedicos()
    suspend fun obtenerUsuarioPorId(id: Long): UsuarioEntity? = usuarioDao.obtenerPorId(id)
    suspend fun obtenerUsuarioPorCorreo(correo: String): UsuarioEntity? = usuarioDao.obtenerPorCorreo(correo)
    suspend fun loginUsuario(correo: String, clave: String): UsuarioEntity? = usuarioDao.login(correo, clave)

    suspend fun obtenerUsuarioPorCorreoRemoto(correo: String): UsuarioEntity? {
        usuarioDao.obtenerPorCorreo(correo)?.let { return it }
        val response = insforgeApi.getUsuarios(limit = 1000)
        if (!response.isSuccessful) return null
        val row = response.body()?.firstOrNull {
            stringValue(it, "correo").equals(correo, ignoreCase = true)
        } ?: return null
        return usuarioFromRow(row)
    }

    suspend fun actualizarRutCuenta(correo: String, rut: String, actualizarPaciente: Boolean): Boolean {
        val usuario = usuarioDao.obtenerPorCorreo(correo) ?: obtenerUsuarioPorCorreoRemoto(correo)
        if (usuario != null) {
            val usuarioActualizado = usuario.copy(rut = rut)
            if (usuarioDao.obtenerPorCorreo(correo) == null) {
                usuarioDao.insertar(usuarioActualizado.copy(id = 0))
            } else {
                usuarioDao.actualizar(usuarioActualizado)
            }
        }
        if (actualizarPaciente) {
            pacienteDao.obtenerPorCorreo(correo)?.let { pacienteDao.actualizar(it.copy(rut = rut)) }
        }

        val body = JsonObject().apply { addProperty("rut", rut) }
        val usuarioActualizado = try {
            insforgeApi.actualizarUsuario("eq.$correo", body).isSuccessful
        } catch (_: Exception) {
            false
        }
        if (!actualizarPaciente) return usuarioActualizado

        val pacienteActualizado = try {
            insforgeApi.actualizarPaciente("eq.$correo", body).isSuccessful
        } catch (_: Exception) {
            false
        }
        return usuarioActualizado && pacienteActualizado
    }

    suspend fun actualizarFechaNacimientoCuenta(
        correo: String,
        fechaNacimiento: String,
        actualizarPaciente: Boolean
    ): Boolean {
        val edad = FechaNacimientoUtils.edadEnAnios(fechaNacimiento)
            ?: return false
        val usuario = usuarioDao.obtenerPorCorreo(correo) ?: obtenerUsuarioPorCorreoRemoto(correo)
        if (usuario != null) {
            val actualizado = usuario.copy(fechaNacimiento = fechaNacimiento, edad = edad)
            if (usuarioDao.obtenerPorCorreo(correo) == null) {
                usuarioDao.insertar(actualizado.copy(id = 0))
            } else {
                usuarioDao.actualizar(actualizado)
            }
        }
        if (actualizarPaciente) {
            pacienteDao.obtenerPorCorreo(correo)?.let {
                pacienteDao.actualizar(it.copy(fechaNacimiento = fechaNacimiento, edad = edad))
            }
        }

        val body = JsonObject().apply {
            addProperty("fecha_nacimiento", fechaNacimiento)
            addProperty("edad", edad)
        }
        val usuarioActualizado = try {
            insforgeApi.actualizarUsuario("eq.$correo", body).isSuccessful
        } catch (_: Exception) {
            false
        }
        if (!actualizarPaciente) return usuarioActualizado
        val pacienteActualizado = try {
            insforgeApi.actualizarPaciente("eq.$correo", body).isSuccessful
        } catch (_: Exception) {
            false
        }
        return usuarioActualizado && pacienteActualizado
    }

    suspend fun insertarUsuario(usuario: UsuarioEntity): AccountWriteResult {
        val id = usuarioDao.insertar(usuario)
        val remote = JsonObject()
        remote.addProperty("rut", usuario.rut)
        remote.addProperty("nombre", usuario.nombre)
        remote.addProperty("apellidos", usuario.apellidos)
        remote.addProperty("telefono", usuario.telefono)
        remote.addProperty("correo", usuario.correo)
        remote.addProperty("clave", usuario.clave)
        remote.addProperty("rol_id", when (usuario.rol) { "PACIENTE" -> 1; "MEDICO_OFTALMOLOGO" -> 2; "TECNOLOGO_MEDICO" -> 3; "PERSONAL_ADMINISTRATIVO" -> 4; "ADMINISTRADOR" -> 5; else -> 1 })
        remote.addProperty("sucursal_id", when (usuario.sucursal) { "Sucursal Providencia" -> 1; "Sucursal Central" -> 2; "Sucursal Las Condes" -> 3; else -> 1 })
        remote.addProperty(
            "edad",
            FechaNacimientoUtils.edadEnAnios(usuario.fechaNacimiento) ?: usuario.edad ?: 0
        )
        usuario.fechaNacimiento?.let { remote.addProperty("fecha_nacimiento", it) }
        return try {
            val response = insforgeApi.crearUsuario(remote)
            if (response.isSuccessful) AccountWriteResult(id, true)
            else AccountWriteResult(id, false, "HTTP ${response.code()}")
        } catch (e: Exception) {
            AccountWriteResult(id, false, e.localizedMessage)
        }
    }

    suspend fun actualizarUsuario(usuario: UsuarioEntity) = usuarioDao.actualizar(usuario)

    suspend fun actualizarFotoPerfil(correo: String, fotoUri: String?): Boolean {
        val local = usuarioDao.obtenerPorCorreo(correo)
        if (local != null) {
            usuarioDao.actualizar(local.copy(fotoPerfilUri = fotoUri))
        } else {
            val remoteUser = try {
                insforgeApi.getUsuarios().body()
                    ?.firstOrNull { stringValue(it, "correo").equals(correo, ignoreCase = true) }
                    ?.let(::usuarioFromRow)
            } catch (_: Exception) {
                null
            }
            remoteUser?.copy(id = 0, fotoPerfilUri = fotoUri)?.let { usuarioDao.insertar(it) }
        }

        val remote = JsonObject().apply {
            if (fotoUri == null) add("foto_perfil_uri", JsonNull.INSTANCE)
            else addProperty("foto_perfil_uri", fotoUri)
        }
        val remoteSaved = try {
            insforgeApi.actualizarUsuario("eq.$correo", remote).isSuccessful
        } catch (_: Exception) {
            false
        }
        return remoteSaved
    }

    // Atenciones
    fun obtenerAtenciones(): Flow<List<AtencionEntity>>? = atencionDao?.obtenerTodos()

    suspend fun insertarAtencion(atencion: AtencionEntity): Long? {
        val id = atencionDao?.insertar(atencion)
        val remote = JsonObject()
        remote.addProperty("paciente_id", atencion.pacienteId)
        atencion.pacienteCorreo?.let { remote.addProperty("paciente_correo", it) }
        atencion.medicoId?.let { remote.addProperty("medico_id", it) }
        atencion.sucursalId?.let { remote.addProperty("sucursal_id", it) }
        remote.addProperty("fecha", atencion.fecha)
        remote.addProperty("motivo", atencion.motivo)
        remote.addProperty("estado", atencion.estado)
        try { insforgeApi.crearAtencion(remote) } catch (_: Exception) {}
        return id
    }

    suspend fun actualizarAtencion(atencion: AtencionEntity): Boolean {
        atencionDao?.insertar(atencion)
        val remote = JsonObject().apply { addProperty("estado", atencion.estado) }
        return try {
            insforgeApi.actualizarAtencion("eq.${atencion.id}", remote).isSuccessful
        } catch (_: Exception) {
            false
        }
    }

    // Exámenes
    fun obtenerExamenes(): Flow<List<ExamenEntity>> = examenDao.obtenerTodos()
    fun obtenerExamenesPendientes(): Flow<List<ExamenEntity>> = examenDao.obtenerPendientes()
    fun obtenerExamenesPorPacienteId(pacienteId: Long): Flow<List<ExamenEntity>> = examenDao.obtenerPorPacienteId(pacienteId)
    fun obtenerExamenesPorPacienteNombre(nombre: String): Flow<List<ExamenEntity>> = examenDao.obtenerPorPacienteNombre(nombre)
    suspend fun obtenerExamenPorId(id: Long): ExamenEntity? = examenDao.obtenerPorId(id)

    suspend fun insertarExamen(examen: ExamenEntity): Long {
        val remote = JsonObject()
        remote.addProperty("paciente_id", examen.pacienteId)
        examen.medicoId?.let { remote.addProperty("medico_id", it) }
        remote.addProperty("tipo_examen", examen.tipoExamen)
        remote.addProperty("ojo_evaluado", examen.ojoEvaluado)
        remote.addProperty("fecha_examen", examen.fechaExamen)
        examen.fechaResolucion?.let { remote.addProperty("fecha_resolucion", it) }
        remote.addProperty("estado", examen.estado)
        remote.addProperty("descripcion", examen.comentarios ?: "")
        remote.addProperty("sucursal", examen.sucursal)
        val remoteId = try {
            val response = insforgeApi.crearExamen(remote)
            if (response.isSuccessful) {
                response.body()?.firstOrNull()
                    ?.get("id")?.takeUnless { it.isJsonNull }?.asLong
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
        return examenDao.insertar(
            if (remoteId != null) examen.copy(id = remoteId, sincronizado = true)
            else examen.copy(sincronizado = false)
        )
    }

    suspend fun actualizarExamen(examen: ExamenEntity): Boolean {
        examenDao.actualizar(examen)
        val remote = JsonObject()
        remote.addProperty("estado", examen.estado)
        examen.fechaResolucion?.let { remote.addProperty("fecha_resolucion", it) }
        examen.comentarios?.let { remote.addProperty("descripcion", it) }
        return try {
            insforgeApi.actualizarExamen("eq.${examen.id}", remote).isSuccessful
        } catch (_: Exception) {
            false
        }
    }

    // Documentos Examen y Paciente
    fun obtenerDocumentosPorExamenId(examenId: Long): Flow<List<DocumentoEntity>>? = documentoDao?.obtenerPorExamenId(examenId)
    fun obtenerDocumentosPorPacienteId(pacienteId: Long): Flow<List<DocumentoEntity>>? = documentoDao?.obtenerPorPacienteId(pacienteId)
    suspend fun obtenerDocumento(documentoId: Long): DocumentoEntity? = documentoDao?.obtenerPorId(documentoId)

    suspend fun insertarDocumento(documento: DocumentoEntity): DocumentoInsertResult {
        val id = documentoDao?.insertar(documento)
        val remote = JsonObject()
        remote.addProperty("examen_id", documento.examenId)
        remote.addProperty("nombre_archivo", documento.nombreArchivo)
        remote.addProperty("tipo_archivo", documento.tipoArchivo)
        remote.addProperty("tamanio", documento.tamanio)
        remote.addProperty("fecha_carga", documento.fechaCarga)
        documento.contenidoSimulado?.let { remote.addProperty("contenido_simulado", it) }
        val remoteSaved = try {
            insforgeApi.crearDocumento(remote).isSuccessful
        } catch (_: Exception) {
            false
        }
        return DocumentoInsertResult(id, remoteSaved)
    }

    suspend fun subirPdfExamen(documento: DocumentoEntity, sourceFile: java.io.File): DocumentoInsertResult {
        var storedObject: StoredObject? = null
        try {
            storedObject = withContext(Dispatchers.IO) {
                InsforgeStorageClient.uploadPdf(sourceFile, documento.examenId)
            }
            val remote = JsonObject().apply {
                addProperty("examen_id", documento.examenId)
                addProperty("nombre_archivo", documento.nombreArchivo)
                addProperty("tipo_archivo", documento.tipoArchivo)
                addProperty("tamanio", documento.tamanio)
                addProperty("fecha_carga", documento.fechaCarga)
                addProperty("contenido_simulado", storedObject.uri)
            }
            val response = insforgeApi.crearDocumento(remote)
            if (!response.isSuccessful) {
                error("No se pudo registrar el adjunto en documentos_examen (HTTP ${response.code()}).")
            }
            val remoteId = response.body()?.firstOrNull()
                ?.get("id")?.takeUnless { it.isJsonNull }?.asLong ?: 0L
            val localId = documentoDao?.insertar(
                documento.copy(
                    id = remoteId,
                    uriPath = storedObject.uri,
                    contenidoSimulado = storedObject.uri
                )
            )
            return DocumentoInsertResult(localId, true)
        } catch (e: Exception) {
            storedObject?.let {
                runCatching { withContext(Dispatchers.IO) { InsforgeStorageClient.delete(it) } }
            }
            val localId = documentoDao?.insertar(
                documento.copy(uriPath = sourceFile.toURI().toString())
            )
            return DocumentoInsertResult(localId, false, e.localizedMessage)
        }
    }

    suspend fun eliminarDocumento(documento: DocumentoEntity): DocumentoDeleteResult {
        val storedObject = InsforgeStorageClient.storedObject(documento.uriPath)
        var remoteRowDeleted = storedObject == null
        if (storedObject != null) {
            val response = try {
                insforgeApi.eliminarDocumento("eq.${documento.id}")
            } catch (e: Exception) {
                return DocumentoDeleteResult(false, false, e.localizedMessage)
            }
            if (!response.isSuccessful) {
                return DocumentoDeleteResult(
                    false,
                    false,
                    "No se pudo eliminar el registro remoto (HTTP ${response.code()})."
                )
            }
            remoteRowDeleted = true
            try {
                withContext(Dispatchers.IO) { InsforgeStorageClient.delete(storedObject) }
            } catch (e: Exception) {
                return DocumentoDeleteResult(
                    false,
                    false,
                    "El registro se eliminó, pero el archivo remoto no: ${e.localizedMessage}"
                )
            }
        }
        val deleted = documentoDao?.eliminarPorId(documento.id) == 1
        return DocumentoDeleteResult(deleted, remoteRowDeleted)
    }

    suspend fun obtenerPacientePorRut(rut: String): PacienteEntity? {
        val rutNormalizado = rut.trim().replace(".", "").replace("-", "").uppercase()
        val response = insforgeApi.getPacientes(limit = 1000)
        if (!response.isSuccessful) return null
        return response.body()?.map(::pacienteFromRow)?.firstOrNull { remoto ->
            val remotoNormalizado = remoto.rut.replace(".", "").replace("-", "").uppercase()
            remotoNormalizado == rutNormalizado
        }
    }

    suspend fun solicitarRestablecimientoCorreo(email: String): Boolean = try {
        val body = JsonObject().apply { addProperty("email", email) }
        insforgeApi.enviarResetPassword(body).isSuccessful
    } catch (_: Exception) { false }
}
