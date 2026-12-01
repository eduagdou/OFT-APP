package com.example.oftapp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.oftapp.model.Paciente
import com.example.oftapp.model.Atencion
import com.example.oftapp.model.Rol
import com.example.oftapp.model.Usuario
import com.example.oftapp.viewmodel.ExamenesViewModel

@Composable
fun HistorialPacienteScreen(
    viewModel: ExamenesViewModel,
    usuarioActual: Usuario,
    atenciones: List<Atencion>,
    onExamenClick: (Int) -> Unit
) {
    val esPaciente = usuarioActual.rol == Rol.PACIENTE
    val esMedico = usuarioActual.rol == Rol.MEDICO_OFTALMOLOGO
    val todosPacientes by viewModel.listaPacientesState.collectAsState()
    val todosExamenes by viewModel.examenes.collectAsState()

    // Paciente fallback con el usuario actual si no está registrado previamente
    val pacienteActualObj = Paciente(
        id = usuarioActual.id,
        nombre = usuarioActual.nombre,
        rutFicticio = usuarioActual.rut,
        edad = 0,
        telefonoFicticio = "",
        antecedentes = "Ficha clínica de ${usuarioActual.nombre}",
        correo = usuarioActual.correo,
        fechaNacimiento = usuarioActual.fechaNacimiento
    )

    val examenesDelMedico = todosExamenes.filter {
        (usuarioActual.id > 0 && it.medicoId == usuarioActual.id) ||
            (it.medicoId == null && it.profesional.equals(usuarioActual.nombre, ignoreCase = true))
    }
    val atencionesDelMedico = atenciones.filter {
        (usuarioActual.id > 0 && it.medicoId == usuarioActual.id) ||
            (it.medicoId == null && it.profesional.equals(usuarioActual.nombre, ignoreCase = true))
    }

    val pacientesDisponibles = if (esPaciente) {
        val enc = todosPacientes.firstOrNull {
            it.correo.equals(usuarioActual.correo, ignoreCase = true) ||
                it.nombre.equals(usuarioActual.nombre, ignoreCase = true)
        }
        listOf(enc ?: pacienteActualObj)
    } else if (esMedico) {
        val idsAsignados = examenesDelMedico.map { it.pacienteId }.toSet() +
            atencionesDelMedico.map { it.pacienteId }
        val correosAsignados = atencionesDelMedico.mapNotNull { it.pacienteCorreo?.lowercase() }.toSet()
        val nombresAsignados = examenesDelMedico.map { it.pacienteNombre.lowercase() }.toSet() +
            atencionesDelMedico.map { it.pacienteNombre.lowercase() }
        val pacientesDeRegistros = todosPacientes.filter { paciente ->
            paciente.id in idsAsignados ||
                paciente.correo?.lowercase()?.let(correosAsignados::contains) == true ||
                paciente.nombre.lowercase() in nombresAsignados
        }
        val pacientesDeCitas = atencionesDelMedico.mapNotNull { atencion ->
            val encontrado = pacientesDeRegistros.firstOrNull {
                (atencion.pacienteCorreo != null &&
                    it.correo.equals(atencion.pacienteCorreo, ignoreCase = true)) ||
                    it.id == atencion.pacienteId
            }
            if (encontrado != null) null else Paciente(
                id = atencion.pacienteId,
                nombre = atencion.pacienteNombre,
                rutFicticio = atencion.pacienteRut.orEmpty(),
                edad = 0,
                telefonoFicticio = "",
                antecedentes = "Paciente asociado a una atención médica",
                correo = atencion.pacienteCorreo
            )
        }
        val pacientesDeExamenes = examenesDelMedico.mapNotNull { examen ->
            if (pacientesDeRegistros.any { it.id == examen.pacienteId }) null else Paciente(
                id = examen.pacienteId,
                nombre = examen.pacienteNombre,
                rutFicticio = "",
                edad = 0,
                telefonoFicticio = "",
                antecedentes = "Paciente asociado a un examen médico"
            )
        }
        (pacientesDeRegistros + pacientesDeCitas + pacientesDeExamenes)
            .distinctBy { it.correo?.takeIf(String::isNotBlank)?.lowercase() ?: "id:${it.id}" }
    } else {
        if (todosPacientes.isNotEmpty()) todosPacientes else listOf(pacienteActualObj)
    }

    var pacienteSeleccionado by remember(usuarioActual.id, pacientesDisponibles) {
        mutableStateOf(pacientesDisponibles.firstOrNull() ?: Paciente(-1, "", "", 0, "", ""))
    }

    val hayPacienteSeleccionado = pacienteSeleccionado.id != -1
    val historialExamenes = if (hayPacienteSeleccionado) {
        viewModel.obtenerHistorialPaciente(pacienteSeleccionado.nombre, pacienteSeleccionado.id)
    } else emptyList()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, shape = CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = if (esPaciente) "Mi Historial Médico Personal" else "Historial por Paciente",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = when {
                            esPaciente -> "Revisa el registro histórico de tus exámenes oftalmológicos."
                            esMedico -> "Consulta los antecedentes y exámenes de los pacientes asociados a tus atenciones."
                            else -> "Seleccione un paciente para revisar su historial clínico completo."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Selector de Pacientes (solo para roles clínicos o administrativos)
            if (!esPaciente && pacientesDisponibles.size > 1) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(pacientesDisponibles) { pac ->
                        val esSelec = pac.id == pacienteSeleccionado.id
                        FilterChip(
                            selected = esSelec,
                            onClick = { pacienteSeleccionado = pac },
                            label = {
                                Text(
                                    text = pac.nombre,
                                    fontWeight = if (esSelec) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = {
                                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
            }

            // Tarjeta de Antecedentes del Paciente Seleccionado
            if (hayPacienteSeleccionado) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics {
                            contentDescription =
                                "Ficha clínica del paciente ${pacienteSeleccionado.nombre}, RUT ${pacienteSeleccionado.rutFicticio}"
                        },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = pacienteSeleccionado.nombre,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.semantics { heading() }
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = "RUT: ${pacienteSeleccionado.rutFicticio.ifBlank { "Sin registrar" }}",
                                    color = MaterialTheme.colorScheme.primary,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))

                        Text(
                            text = "Edad: ${pacienteSeleccionado.fechaNacimiento?.let(com.example.oftapp.util.FechaNacimientoUtils::edadEnAnios)?.let { "$it años" } ?: "sin calcular"} · Tel: ${pacienteSeleccionado.telefonoFicticio}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        pacienteSeleccionado.correo?.let {
                            Text(
                                text = "Correo: $it",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Antecedentes: ${pacienteSeleccionado.antecedentes.ifBlank { "Sin antecedentes registrados." }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "Aún no tienes pacientes asociados a tus atenciones o exámenes.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = if (esPaciente) "Mis Exámenes Previos (${historialExamenes.size})" else "Exámenes Registrados del Paciente (${historialExamenes.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )

            Spacer(Modifier.height(10.dp))

            if (historialExamenes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (esPaciente) "Aún no tienes exámenes clínicos registrados a tu nombre." else "No hay registros de exámenes previos para este paciente.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(historialExamenes, key = { it.id }) { examen ->
                        val esRealizado = examen.estado == "Realizado"
                        val colorEstado = if (esRealizado) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                        val fondoEstado = if (esRealizado) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onExamenClick(examen.id) }
                                .semantics { contentDescription = "Registro histórico del examen ${examen.tipoExamen} con fecha ${examen.fecha}" },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(fondoEstado, shape = CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Visibility,
                                        contentDescription = null,
                                        tint = colorEstado,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Spacer(Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = examen.tipoExamen,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            color = fondoEstado,
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = examen.estado,
                                                color = colorEstado,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(2.dp))

                                    Text(
                                        text = "Ojo: ${examen.ojoEvaluado} · Fecha: ${examen.fecha}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    if (examen.resultado != null) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Resultado: ${examen.resultado.resumen}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                Spacer(Modifier.width(8.dp))

                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
