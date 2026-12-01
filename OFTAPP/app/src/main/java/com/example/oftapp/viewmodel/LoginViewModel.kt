package com.example.oftapp.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.oftapp.data.local.AppDatabase
import com.example.oftapp.data.local.entity.PacienteEntity
import com.example.oftapp.data.local.entity.UsuarioEntity
import com.example.oftapp.data.repository.AppRepository
import com.example.oftapp.model.Rol
import com.example.oftapp.model.Usuario
import com.example.oftapp.util.FechaNacimientoUtils
import com.example.oftapp.util.RutFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val correo: String = "",
    val clave: String = "",
    val error: String? = null
)

data class RegistroState(
    val rut: String = "",
    val nombre: String = "",
    val apellidos: String = "",
    val fechaNacimiento: String = "",
    val correo: String = "",
    val clave: String = "",
    val rol: String = "PACIENTE",
    val sucursal: String = "Sucursal Providencia",
    val error: String? = null,
    val exitoMensaje: String? = null
)

private fun nombreVisible(correo: String, nombre: String, apellidos: String): String {
    val completo = "$nombre $apellidos".trim()
    return if (
        correo.equals("medico@oftapp.demo", ignoreCase = true) &&
        completo.contains('\uFFFD')
    ) {
        "Dr. Médico Oftalmólogo"
    } else {
        completo.replace("M\uFFFDdico", "Médico")
            .replace("Oftalm\uFFFDlogo", "Oftalmólogo")
    }
}

class LoginViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val repository = AppRepository(
        db.pacienteDao(), db.usuarioDao(), db.examenDao(), db.documentoDao(), db.atencionDao()
    )

    private val _listaUsuarios = MutableStateFlow<List<Usuario>>(emptyList())
    val listaUsuarios: StateFlow<List<Usuario>> = _listaUsuarios.asStateFlow()

    private val _usuarioLogueado = MutableStateFlow(
        Usuario(
            id = 0,
            nombre = "Usuario no autenticado",
            correo = "",
            clave = "",
            rol = Rol.PACIENTE,
            sucursalDefault = ""
        )
    )
    val usuarioLogueado: StateFlow<Usuario> = _usuarioLogueado.asStateFlow()

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _registroState = MutableStateFlow(RegistroState())
    val registroState: StateFlow<RegistroState> = _registroState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.obtenerUsuarios().collect { entities ->
                val usuarios = entities.map { entity ->
                    Usuario(
                        id = entity.id.toInt(),
                        nombre = nombreVisible(entity.correo, entity.nombre, entity.apellidos),
                        correo = entity.correo,
                        clave = "",
                        rol = parseRol(entity.rol),
                        sucursalDefault = entity.sucursal,
                        fotoPerfilUri = entity.fotoPerfilUri,
                        rut = entity.rut,
                        fechaNacimiento = entity.fechaNacimiento,
                        edad = FechaNacimientoUtils.edadEnAnios(entity.fechaNacimiento) ?: entity.edad
                    )
                }
                _listaUsuarios.value = usuarios
            }
        }
    }

    private fun parseRol(rolStr: String): Rol {
        return try {
            Rol.valueOf(rolStr)
        } catch (e: Exception) {
            Rol.PACIENTE
        }
    }

    fun onCorreoChange(valor: String) = _uiState.update { it.copy(correo = valor, error = null) }
    fun onClaveChange(valor: String) = _uiState.update { it.copy(clave = valor, error = null) }

    fun seleccionarUsuarioAuto(u: Usuario) {
        _uiState.update { it.copy(correo = u.correo, clave = u.clave, error = null) }
    }

    fun onRegRutChange(v: String) = _registroState.update {
        it.copy(rut = RutFormatter.formatear(v), error = null)
    }
    fun onRegNombreChange(v: String) = _registroState.update { it.copy(nombre = v, error = null) }
    fun onRegApellidosChange(v: String) = _registroState.update { it.copy(apellidos = v, error = null) }
    fun onRegFechaNacimientoChange(v: String) =
        _registroState.update { it.copy(fechaNacimiento = v, error = null) }
    fun onRegCorreoChange(v: String) = _registroState.update { it.copy(correo = v, error = null) }
    fun onRegClaveChange(v: String) = _registroState.update { it.copy(clave = v, error = null) }
    fun onRegRolChange(v: String) = _registroState.update { it.copy(rol = v, error = null) }
    fun onRegSucursalChange(v: String) = _registroState.update { it.copy(sucursal = v, error = null) }

    fun registrarUsuario(): Boolean {
        val r = _registroState.value
        if (!RutFormatter.esValidoSintacticamente(r.rut)) {
            _registroState.update { it.copy(error = "Ingrese un RUT válido, por ejemplo 1.111.111-0") }
            return false
        }
        if (r.nombre.isBlank() || r.apellidos.isBlank()) {
            _registroState.update { it.copy(error = "El nombre y apellidos son obligatorios") }
            return false
        }
        if (!FechaNacimientoUtils.esFechaValida(r.fechaNacimiento)) {
            _registroState.update {
                it.copy(error = "La fecha de nacimiento es obligatoria y no puede ser futura")
            }
            return false
        }
        if (r.correo.isBlank() || !r.correo.contains("@")) {
            _registroState.update { it.copy(error = "Ingrese un correo electrónico válido") }
            return false
        }
        if (r.clave.length < 4) {
            _registroState.update { it.copy(error = "La contraseña debe tener al menos 4 caracteres") }
            return false
        }

        val edad = FechaNacimientoUtils.edadEnAnios(r.fechaNacimiento) ?: return false
        viewModelScope.launch {
            val nuevaEntidadUsuario = UsuarioEntity(
                rut = r.rut.trim(),
                nombre = r.nombre.trim(),
                apellidos = r.apellidos.trim(),
                edad = edad,
                telefono = "+56 9 1234 5678",
                correo = r.correo.trim().lowercase(),
                clave = r.clave.trim(),
                rol = r.rol,
                sucursal = r.sucursal,
                fechaNacimiento = r.fechaNacimiento
            )

            val cuentaInsforge = repository.signUp(
                r.correo.trim().lowercase(),
                r.clave.trim(),
                "${r.nombre.trim()} ${r.apellidos.trim()}".trim()
            )

            val usuarioInsertado = repository.insertarUsuario(nuevaEntidadUsuario)

            var pacienteInsertadoEnServidor = true
            var errorPaciente: String? = null
            if (r.rol == "PACIENTE") {
                val nuevaEntidadPaciente = PacienteEntity(
                    rut = r.rut.trim(),
                    nombre = r.nombre.trim(),
                    apellidos = r.apellidos.trim(),
                    edad = edad,
                    prevision = "Fonasa",
                    telefono = "+56 9 1234 5678",
                    correo = r.correo.trim().lowercase(),
                    clave = r.clave.trim(),
                    fechaNacimiento = r.fechaNacimiento
                )
                val pacienteInsertado = repository.insertarPaciente(nuevaEntidadPaciente)
                pacienteInsertadoEnServidor = pacienteInsertado.remoteSaved
                errorPaciente = pacienteInsertado.error
            }

            val nuevoUsuario = Usuario(
                id = (System.currentTimeMillis() % 100000).toInt(),
                nombre = "${r.nombre.trim()} ${r.apellidos.trim()}",
                correo = r.correo.trim().lowercase(),
                clave = r.clave.trim(),
                rol = parseRol(r.rol),
                sucursalDefault = r.sucursal,
                rut = r.rut.trim(),
                fechaNacimiento = r.fechaNacimiento,
                edad = edad
            )

            _listaUsuarios.update { it + nuevoUsuario }
            val datosPerfilGuardados = usuarioInsertado.remoteSaved && pacienteInsertadoEnServidor
            val registroCompleto = cuentaInsforge != null && datosPerfilGuardados
            val errorPerfil = usuarioInsertado.error ?: errorPaciente
            _registroState.update {
                it.copy(
                    error = when {
                        cuentaInsforge == null -> "La cuenta local fue creada, pero InsForge rechazó el registro. Verifica correo y contraseña."
                        !datosPerfilGuardados -> "La cuenta de autenticación se creó, pero no se sincronizaron los datos del perfil. Verifica que InsForge tenga la columna fecha_nacimiento (HTTP o error: ${errorPerfil ?: "sin detalle"})."
                        else -> null
                    },
                    exitoMensaje = if (registroCompleto) {
                        "¡Cuenta creada y conectada a InsForge! Revisa tu correo si se requiere verificación."
                    } else null
                )
            }
            _uiState.update { it.copy(correo = r.correo.trim().lowercase(), clave = r.clave.trim()) }
        }
        return true
    }

    fun iniciarSesion(onExito: () -> Unit) {
        val s = _uiState.value
        val correoClean = s.correo.trim().lowercase()
        val claveClean = s.clave.trim()

        if (correoClean.isBlank() || claveClean.isBlank()) {
            _uiState.update { it.copy(error = "Debe ingresar correo y contraseña.") }
            return
        }

        viewModelScope.launch {
            val sesionInsforge = repository.signIn(correoClean, claveClean)
            if (sesionInsforge != null) {
                val usuarioDb = repository.loginUsuario(correoClean, claveClean)
                    ?: repository.obtenerUsuarioPorCorreoRemoto(correoClean)
                val usuarioRemoto = usuarioDb?.let {
                    Usuario(
                        id = it.id.toInt(),
                        nombre = nombreVisible(it.correo, it.nombre, it.apellidos),
                        correo = it.correo,
                        clave = it.clave,
                        rol = parseRol(it.rol),
                        sucursalDefault = it.sucursal,
                        fotoPerfilUri = it.fotoPerfilUri,
                        rut = it.rut,
                        fechaNacimiento = it.fechaNacimiento,
                        edad = FechaNacimientoUtils.edadEnAnios(it.fechaNacimiento) ?: it.edad
                    )
                } ?: Usuario(
                    id = 0,
                    nombre = sesionInsforge.user.email,
                    correo = sesionInsforge.user.email,
                    clave = "",
                    rol = when (correoClean) {
                        "medico@oftapp.demo" -> Rol.MEDICO_OFTALMOLOGO
                        "tecnologo@oftapp.demo" -> Rol.TECNOLOGO_MEDICO
                        "administrativo@oftapp.demo" -> Rol.PERSONAL_ADMINISTRATIVO
                        "admin@oftapp.demo" -> Rol.ADMINISTRADOR
                        else -> Rol.PACIENTE
                    },
                    sucursalDefault = "Sucursal asignada"
                )

                _usuarioLogueado.value = usuarioRemoto
                _uiState.update { it.copy(error = null) }
                repository.sincronizarConInsforge()
                onExito()
                return@launch
            }

            val usuarioLocal = repository.loginUsuario(correoClean, claveClean)
            if (usuarioLocal != null) {
                _usuarioLogueado.value = Usuario(
                    id = usuarioLocal.id.toInt(),
                    nombre = nombreVisible(usuarioLocal.correo, usuarioLocal.nombre, usuarioLocal.apellidos),
                    correo = usuarioLocal.correo,
                    clave = usuarioLocal.clave,
                    rol = parseRol(usuarioLocal.rol),
                    sucursalDefault = usuarioLocal.sucursal,
                    fotoPerfilUri = usuarioLocal.fotoPerfilUri,
                    rut = usuarioLocal.rut,
                    fechaNacimiento = usuarioLocal.fechaNacimiento,
                    edad = FechaNacimientoUtils.edadEnAnios(usuarioLocal.fechaNacimiento) ?: usuarioLocal.edad
                )
                _uiState.update { it.copy(error = null) }
                onExito()
                return@launch
            }

            _usuarioLogueado.value = Usuario(
                id = 0,
                nombre = "Usuario no autenticado",
                correo = "",
                clave = "",
                rol = Rol.PACIENTE,
                sucursalDefault = ""
            )
            _uiState.update { it.copy(error = "No se pudo iniciar sesión en InsForge. Verifica el correo y la contraseña.") }
        }
    }

    fun cerrarSesion() {
        val actual = _usuarioLogueado.value
        _uiState.value = LoginUiState(correo = actual.correo, clave = actual.clave)
    }

    fun actualizarNombre(nuevoNombre: String) {
        val nombreLimpio = nuevoNombre.trim()
        if (nombreLimpio.isBlank()) return

        val usuarioActual = _usuarioLogueado.value
        _usuarioLogueado.update { it.copy(nombre = nombreLimpio) }

        viewModelScope.launch {
            val userEntity = if (usuarioActual.id > 0) {
                repository.obtenerUsuarioPorId(usuarioActual.id.toLong())
                    ?: repository.obtenerUsuarioPorCorreo(usuarioActual.correo)
            } else repository.obtenerUsuarioPorCorreo(usuarioActual.correo)
            if (userEntity != null) {
                val partes = nombreLimpio.split(" ", limit = 2)
                val pNombre = partes.getOrElse(0) { nombreLimpio }
                val pApellido = partes.getOrElse(1) { "" }
                repository.actualizarUsuario(userEntity.copy(nombre = pNombre, apellidos = pApellido))
            }
        }
    }

    fun actualizarFotoPerfil(fotoUri: String?, onResult: (Boolean) -> Unit = {}) {
        val usuarioActual = _usuarioLogueado.value
        _usuarioLogueado.update { it.copy(fotoPerfilUri = fotoUri) }

        viewModelScope.launch {
            onResult(repository.actualizarFotoPerfil(usuarioActual.correo, fotoUri))
        }
    }

    fun actualizarRut(nuevoRut: String, onResult: (Boolean) -> Unit) {
        val rutFormateado = RutFormatter.formatear(nuevoRut)
        if (!RutFormatter.esValidoSintacticamente(rutFormateado)) {
            onResult(false)
            return
        }

        val usuarioActual = _usuarioLogueado.value
        viewModelScope.launch {
            val remotoActualizado = repository.actualizarRutCuenta(
                correo = usuarioActual.correo,
                rut = rutFormateado,
                actualizarPaciente = usuarioActual.rol == Rol.PACIENTE
            )
            _usuarioLogueado.update { it.copy(rut = rutFormateado) }
            onResult(remotoActualizado)
        }
    }

    fun actualizarFechaNacimiento(fechaNacimiento: String, onResult: (Boolean) -> Unit) {
        if (!FechaNacimientoUtils.esFechaValida(fechaNacimiento)) {
            onResult(false)
            return
        }
        val actual = _usuarioLogueado.value
        val edad = FechaNacimientoUtils.edadEnAnios(fechaNacimiento) ?: run {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val remotoActualizado = repository.actualizarFechaNacimientoCuenta(
                correo = actual.correo,
                fechaNacimiento = fechaNacimiento,
                actualizarPaciente = actual.rol == Rol.PACIENTE
            )
            _usuarioLogueado.update { it.copy(fechaNacimiento = fechaNacimiento, edad = edad) }
            onResult(remotoActualizado)
        }
    }

    fun cambiarClave(claveActual: String, nuevaClave: String): String? {
        val usuarioActual = _usuarioLogueado.value

        if (claveActual != usuarioActual.clave) {
            return "La contraseña actual no coincide con la sesión local."
        }
        if (nuevaClave.trim().length < 4) {
            return "La nueva contraseña debe tener al menos 4 caracteres."
        }
        if (nuevaClave == claveActual) {
            return "La nueva contraseña debe ser diferente a la contraseña actual."
        }

        viewModelScope.launch {
            val enviado = repository.solicitarRestablecimientoCorreo(usuarioActual.correo)
            if (!enviado) {
                _uiState.update { it.copy(error = "No se pudo enviar el restablecimiento de contraseña.") }
            }
        }

        return null
    }
}
