package com.example.oftapp.ui.screens

import android.content.Intent
import android.net.Uri
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.Color
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.oftapp.data.local.AccessibilityPreferencesRepository
import com.example.oftapp.data.local.AccessibilitySettings
import com.example.oftapp.model.Examen
import com.example.oftapp.model.DocumentoSimulado
import com.example.oftapp.model.Rol
import com.example.oftapp.model.Usuario
import com.example.oftapp.ui.components.PdfViewerDialog
import com.example.oftapp.ui.components.ZoomableImageDialog
import com.example.oftapp.ui.theme.VerdeSecundario
import com.example.oftapp.util.TextToSpeechHelper
import com.example.oftapp.viewmodel.ExamenesViewModel
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DetalleExamenScreen(
    examen: Examen?,
    usuarioActual: Usuario,
    viewModel: ExamenesViewModel,
    onVolver: () -> Unit,
    onIrPerfil: () -> Unit
) {
    val context = LocalContext.current

    val accessibilityRepo = remember { AccessibilityPreferencesRepository(context) }
    val accessibilitySettings by accessibilityRepo.accessibilitySettingsFlow.collectAsState(initial = AccessibilitySettings())

    var textoResumenMedico by remember { mutableStateOf(examen?.resultado?.resumen ?: "") }
    var textoObservacionMedica by remember { mutableStateOf(examen?.resultado?.observacion ?: "") }

    var mostrarPdfViewer by remember { mutableStateOf(false) }
    var pdfUriParaVer by remember { mutableStateOf<String?>(null) }
    var tituloPdfParaVer by remember { mutableStateOf("Informe Oftalmológico") }
    var mostrarDialogoEstadoExamen by remember(examen?.id) { mutableStateOf(false) }
    var documentoParaEliminar by remember { mutableStateOf<DocumentoSimulado?>(null) }
    val documentosExamen by viewModel.documentosExamenState.collectAsState()
    val scope = rememberCoroutineScope()
    var generandoReporte by remember { mutableStateOf(false) }
    var reportePdfTemporal by remember { mutableStateOf<File?>(null) }

    androidx.compose.runtime.LaunchedEffect(examen?.id) {
        examen?.id?.let { viewModel.cargarDocumentosExamen(it.toLong()) }
    }

    var mostrarImageViewer by remember { mutableStateOf(false) }
    var tituloImagenViewer by remember { mutableStateOf("Topografía Corneal / Retina") }
    var urlImagenViewer by remember { mutableStateOf("https://picsum.photos/800/800") }

    val ttsHelper = remember { TextToSpeechHelper(context) }
    androidx.compose.runtime.LaunchedEffect(accessibilitySettings.lecturaVozAutomatica) {
        ttsHelper.ttsHabilitado = accessibilitySettings.lecturaVozAutomatica
    }

    val launcherGuardarReporte = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { destino ->
        val source = reportePdfTemporal
        if (destino != null && source != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(destino, "w")?.use { output ->
                            source.inputStream().use { input -> input.copyTo(output) }
                        } ?: error("No se pudo crear el PDF de destino.")
                    }
                    Toast.makeText(context, "Informe PDF guardado.", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(
                        context,
                        "No se pudo guardar el informe: ${e.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
                } finally {
                    source.delete()
                    reportePdfTemporal = null
                }
            }
        } else {
            source?.delete()
            reportePdfTemporal = null
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            ttsHelper.shutdown()
        }
    }

    // Picker para subir PDF real desde el dispositivo y guardarlo en BD
    val launcherPdf = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { pdfUri ->
            try {
                val mimeType = context.contentResolver.getType(pdfUri)
                require(mimeType == null || mimeType.equals("application/pdf", ignoreCase = true)) {
                    "Selecciona un archivo PDF."
                }
                var fileName = "Documento_Examen.pdf"
                var fileSize = "1.0 MB"

                context.contentResolver.query(pdfUri, null, null, null, null)?.use { cursor ->
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIndex != -1) fileName = cursor.getString(nameIndex)
                        if (sizeIndex != -1) {
                            val bytes = cursor.getLong(sizeIndex)
                            fileSize = String.format(java.util.Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
                        }
                    }
                }

                val safeFileName = fileName.replace(Regex("[\\\\/:*?\"<>|]"), "_")
                val file = File(context.filesDir, "pdf_${System.currentTimeMillis()}_$safeFileName")
                val inputStream = context.contentResolver.openInputStream(pdfUri)
                    ?: error("No se pudo leer el PDF seleccionado.")
                inputStream.use { input ->
                    FileOutputStream(file).use { output ->
                        input.copyTo(output)
                    }
                }
                require(file.length() > 0) { "El PDF seleccionado está vacío." }

                if (examen != null) {
                    viewModel.adjuntarDocumentoPdfReal(
                        examenId = examen.id,
                        nombreArchivo = fileName,
                        tamanio = fileSize,
                        sourceFile = file
                    ) { localSaved, remoteSaved, error ->
                        val message = when {
                            !localSaved -> "No se pudo guardar el PDF en este dispositivo."
                            remoteSaved -> "PDF guardado en el almacenamiento remoto y asociado al examen."
                            else -> "PDF guardado solo en este dispositivo. No se pudo subirlo al servidor: ${error ?: "revisa el bucket y sus permisos"}"
                        }
                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(context, "Error al guardar el archivo PDF: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }

    val esPaciente = usuarioActual.rol == Rol.PACIENTE
    val esSuPropioExamen = examen != null && (
        examen.pacienteNombre.contains(usuarioActual.nombre, ignoreCase = true) ||
        usuarioActual.nombre.contains(examen.pacienteNombre, ignoreCase = true) ||
        examen.pacienteId == usuarioActual.id ||
        !esPaciente
    )

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            if (examen == null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "Tarjeta de mensaje: Examen no encontrado" },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Ícono de advertencia",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Examen No Encontrado",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() }
                        )
                    }
                }
            } else if (esPaciente && !esSuPropioExamen) {
                // Restricción de Privacidad para Rol Paciente
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "Tarjeta de aviso de privacidad: Acceso restringido a exámenes de terceros" },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Ícono de aviso de privacidad",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Acceso Restringido",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.semantics { heading() }
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Por razones de privacidad y seguridad médica, solo tienes acceso autorizado a tus propios registros de examen.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val esRealizado = examen.estado == "Realizado"
                val colorEstado = if (esRealizado) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                val fondoEstado = if (esRealizado) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer

                // Tarjeta 1: Información General del Examen
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val txt = "Detalle del examen ${examen.tipoExamen}. Paciente: ${examen.pacienteNombre}. Ojo evaluado: ${examen.ojoEvaluado}. Fecha: ${examen.fecha}. Sucursal: ${examen.sucursal}. Especialista: ${examen.profesional}. Estado: ${examen.estado}."
                            ttsHelper.hablar(txt, accessibilitySettings.lecturaVozAutomatica)
                        }
                        .semantics { contentDescription = "Información general del examen ${examen.tipoExamen} de ${examen.pacienteNombre}" },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(Modifier.padding(20.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = examen.tipoExamen,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .weight(1f)
                                    .semantics { heading() }
                            )

                            Surface(
                                color = fondoEstado,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    text = examen.estado,
                                    color = colorEstado,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        if (usuarioActual.rol.puedeEditarObservacionMedica()) {
                            OutlinedButton(
                                onClick = { mostrarDialogoEstadoExamen = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Cambiar estado del examen")
                            }
                            Spacer(Modifier.height(8.dp))
                        }

                        Text(
                            text = "Paciente: ${examen.pacienteNombre}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(Modifier.height(8.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Visibility, contentDescription = "Ojo evaluado", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Ojo Evaluado: ${examen.ojoEvaluado}",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CalendarToday, contentDescription = "Fecha del examen", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Fecha: ${examen.fecha}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocationOn, contentDescription = "Sucursal de atención", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Sucursal: ${examen.sucursal}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Person, contentDescription = "Especialista a cargo", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Especialista: ${examen.profesional}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Default.Description, contentDescription = "Descripción clínica", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = examen.descripcion,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Tarjeta 2: Resumen del Resultado Clínico y Estado de Entrega
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val res = if (examen.resultado != null) "Resumen del resultado: ${examen.resultado.resumen}. Observación del especialista ${examen.resultado.registradoPor}: ${examen.resultado.observacion}" else "Aún no hay resultado registrado."
                            val txt = "Resultado clínico y entrega. Estado de entrega: ${examen.estadoEntrega}. $res"
                            ttsHelper.hablar(txt, accessibilitySettings.lecturaVozAutomatica)
                        }
                        .semantics { contentDescription = "Sección de resultado clínico y lecturas de voz accesibles" },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (esRealizado) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary)
                                .padding(16.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (esRealizado) Icons.Default.CheckCircle else Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = "Resultado Clínico y Entrega",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.semantics { heading() }
                                )
                            }
                        }

                        Column(Modifier.padding(20.dp)) {
                            // Badge de Estado de Entrega
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Estado de Entrega de Resultados:",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = examen.estadoEntrega,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }

                                    if (usuarioActual.rol.puedeActualizarEstadoEntrega()) {
                                        OutlinedButton(
                                            onClick = {
                                                val nuevoEst = if (examen.estadoEntrega == "Disponible en portal") "Entregado en sucursal" else "Disponible en portal"
                                                viewModel.actualizarEstadoEntrega(examen.id, nuevoEst)
                                                Toast.makeText(context, "Estado de entrega actualizado: $nuevoEst", Toast.LENGTH_SHORT).show()
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .height(38.dp)
                                                .semantics { contentDescription = "Botón para cambiar el estado de entrega del examen" }
                                        ) {
                                            Text("Cambiar entrega", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            if (examen.resultado != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text(
                                            text = "Resumen del Resultado",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = examen.resultado.resumen,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                Spacer(Modifier.height(12.dp))

                                Button(
                                    onClick = {
                                        val textoLectura = "Examen ${examen.tipoExamen} de ${examen.pacienteNombre}. Resumen: ${examen.resultado.resumen}. Observación del profesional ${examen.resultado.registradoPor}: ${examen.resultado.observacion}"
                                        ttsHelper.hablar(textoLectura, activado = true)
                                        Toast.makeText(context, "Reproduciendo voz accesible TalkBack...", Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .semantics { contentDescription = "Botón para escuchar por voz TalkBack accesible la lectura clínica completa del examen" }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.VolumeUp,
                                        contentDescription = "Ícono de altavoz de lectura accesible por voz",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("🔊 Leer Resultados por Voz (TalkBack)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }

                                Spacer(Modifier.height(12.dp))

                                Text(
                                    text = "Observación Médica del Especialista:",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = examen.resultado.observacion,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Spacer(Modifier.height(6.dp))

                                Text(
                                    text = "Registrado por: ${examen.resultado.registradoPor} (${examen.resultado.fechaObservacion})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "Aún no hay resultado ni observación registrada para este examen.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Tarjeta 3: Revisión y Edición Controlada por Médico Oftalmólogo
                if (usuarioActual.rol.puedeEditarObservacionMedica()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Revisión Controlada por Especialista",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.semantics { heading() }
                                )
                            }

                            Spacer(Modifier.height(10.dp))

                            OutlinedTextField(
                                value = textoResumenMedico,
                                onValueChange = { textoResumenMedico = it },
                                label = { Text("Resumen de Valores Clínicos") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = "Campo para editar el resumen de valores clínicos" }
                            )

                            Spacer(Modifier.height(10.dp))

                            OutlinedTextField(
                                value = textoObservacionMedica,
                                onValueChange = { textoObservacionMedica = it },
                                label = { Text("Observación Médica / Indicaciones") },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .semantics { contentDescription = "Campo para editar las observaciones médicas e indicaciones" }
                            )

                            Spacer(Modifier.height(14.dp))

                            Button(
                                onClick = {
                                    viewModel.actualizarObservacionMedica(
                                        examenId = examen.id,
                                        resumen = textoResumenMedico,
                                        observacion = textoObservacionMedica,
                                        profesionalNombre = usuarioActual.nombre
                                    )
                                    Toast.makeText(context, "Observación guardada con éxito", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VerdeSecundario),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .semantics { contentDescription = "Botón para guardar la observación clínica en la base de datos" }
                            ) {
                                Text("Guardar Observación Clínica", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                }

                // Tarjeta 4: Documentos y Visor con Zoom / PDF
                Card(
                    modifier = Modifier.fillMaxWidth(),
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.AttachFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Documentos y Evidencias",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.semantics { heading() }
                                )
                            }

                            if (usuarioActual.rol.puedeAdjuntarDocumentos()) {
                                OutlinedButton(
                                    onClick = {
                                        launcherPdf.launch("application/pdf")
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(38.dp)
                                        .semantics { contentDescription = "Botón para subir informe PDF a la base de datos" }
                                ) {
                                    Text("+ Subir PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Botón de Acceso Rápido a Visor de Imagen con Zoom (Topografía/Retina)
                        OutlinedButton(
                            onClick = {
                                tituloImagenViewer = "Topografía Corneal - ${examen.pacienteNombre}"
                                urlImagenViewer = "https://picsum.photos/id/1025/800/800"
                                mostrarImageViewer = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .semantics { contentDescription = "Botón para abrir el visor de imágenes médicas de topografía o retina con gesto de zoom" }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Image, contentDescription = "Ícono de imagen", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("🔍 Ver Mapa Topográfico / Retina (Zoom)", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        if (documentosExamen.isEmpty()) {
                            Text(
                                text = "No hay archivos adjuntos adicionales asociados a este examen.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                documentosExamen.forEach { doc ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Description,
                                                contentDescription = "Documento ${doc.nombre}",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = doc.nombre,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "Tipo: ${doc.tipo} · Tamaño: ${doc.tamanio} · Carga: ${doc.fechaCarga}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    if (doc.tipo.equals("Imagen", ignoreCase = true)) {
                                                        tituloImagenViewer = doc.nombre
                                                        urlImagenViewer = "https://picsum.photos/id/1069/800/800"
                                                        mostrarImageViewer = true
                                                    } else {
                                                        tituloPdfParaVer = doc.nombre
                                                        pdfUriParaVer = doc.uriPath
                                                        mostrarPdfViewer = true
                                                    }
                                                },
                                                shape = RoundedCornerShape(8.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                modifier = Modifier
                                                    .height(36.dp)
                                                    .semantics { contentDescription = "Botón para ver el documento ${doc.nombre}" }
                                            ) {
                                                Text(if (doc.tipo.equals("Imagen", ignoreCase = true)) "Ver Imagen" else "Ver PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                            if (usuarioActual.rol.puedeAdjuntarDocumentos()) {
                                                IconButton(
                                                    onClick = { documentoParaEliminar = doc },
                                                    modifier = Modifier.semantics {
                                                        contentDescription = "Eliminar adjunto ${doc.nombre}"
                                                    }
                                                ) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Tarjeta 5: Funcionalidades y Acciones
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            text = "Acciones y Sincronización",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.semantics { heading() }
                        )

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    if (!generandoReporte) {
                                        generandoReporte = true
                                        scope.launch {
                                            try {
                                                val report = withContext(Dispatchers.IO) {
                                                    crearInformeExamenPdf(
                                                        context.cacheDir,
                                                        examen,
                                                        documentosExamen
                                                    )
                                                }
                                                reportePdfTemporal = report
                                                val safeName = "Informe_${examen.tipoExamen}_${examen.id}"
                                                    .replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_")
                                                launcherGuardarReporte.launch("$safeName.pdf")
                                            } catch (e: Exception) {
                                                Toast.makeText(
                                                    context,
                                                    "No se pudo generar el informe: ${e.localizedMessage}",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            } finally {
                                                generandoReporte = false
                                            }
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .semantics { contentDescription = "Botón para generar y guardar el informe PDF completo del examen" }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (generandoReporte) "Generando..." else "Descargar informe PDF",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    Toast.makeText(context, "Notificación enviada al paciente ${examen.pacienteNombre}", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .semantics { contentDescription = "Botón para notificar al paciente sobre la disponibilidad de sus resultados" }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Notificar", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // Botones de Navegación inferiores
            Button(
                onClick = onIrPerfil,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .semantics { contentDescription = "Botón para navegar a la pantalla de perfil del usuario" }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Ir a Perfil de Usuario", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onVolver,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .semantics { contentDescription = "Botón para regresar a la lista general de exámenes" }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Volver a Lista de Exámenes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Visor de PDF con PdfRenderer Nativo (soporta archivos PDF reales seleccionados de BD/almacenamiento)
        if (mostrarPdfViewer) {
            PdfViewerDialog(
                tituloDocumento = tituloPdfParaVer,
                uriString = pdfUriParaVer,
                onDismiss = { mostrarPdfViewer = false }
            )
        }

        // Visor de Imagen Médica con Zoom interactivo y Coil
        if (mostrarImageViewer) {
            ZoomableImageDialog(
                titulo = tituloImagenViewer,
                imageUrl = urlImagenViewer,
                onDismiss = { mostrarImageViewer = false }
            )
        }

        if (mostrarDialogoEstadoExamen && examen != null) {
            Dialog(onDismissRequest = { mostrarDialogoEstadoExamen = false }) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Estado del examen",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Selecciona el nuevo estado de ${examen.tipoExamen}.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        listOf("Pendiente", "En Proceso", "Realizado").forEach { estado ->
                            Button(
                                onClick = {
                                    viewModel.actualizarEstadoExamen(examen.id, estado) { localSaved, remoteSaved ->
                                        val message = when {
                                            !localSaved -> "No se pudo guardar el estado del examen."
                                            remoteSaved -> "Estado del examen actualizado: $estado"
                                            else -> "Estado actualizado localmente; no se pudo sincronizar con el servidor."
                                        }
                                        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                    }
                                    mostrarDialogoEstadoExamen = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(estado)
                            }
                        }
                        OutlinedButton(
                            onClick = { mostrarDialogoEstadoExamen = false },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cancelar")
                        }
                    }
                }
            }
        }

        documentoParaEliminar?.let { documento ->
            AlertDialog(
                onDismissRequest = { documentoParaEliminar = null },
                title = { Text("Eliminar PDF adjunto") },
                text = {
                    Text("¿Quieres eliminar “${documento.nombre}” de este examen? Esta acción no se puede deshacer.")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.eliminarDocumento(documento.id) { localDeleted, remoteDeleted, error ->
                                val message = when {
                                    !localDeleted -> "No se pudo completar la eliminación: ${error ?: "error local"}"
                                    remoteDeleted -> "PDF eliminado del dispositivo y del servidor."
                                    error != null -> "Se quitó de la lista local, pero el servidor informó: $error"
                                    else -> "PDF eliminado de este dispositivo; no tenía copia en el servidor."
                                }
                                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                            }
                            documentoParaEliminar = null
                        }
                    ) {
                        Text("Eliminar")
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = { documentoParaEliminar = null }) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }
}

private fun crearInformeExamenPdf(
                cacheDir: File,
                examen: Examen,
                documentos: List<DocumentoSimulado>
            ): File {
                val file = File(cacheDir, "informe_examen_${examen.id}_${System.currentTimeMillis()}.pdf")
                val document = PdfDocument()
                val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    textSize = 13f
                }
                val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(16, 74, 120)
                    textSize = 19f
                    typeface = android.graphics.Typeface.create(
                        android.graphics.Typeface.DEFAULT,
                        android.graphics.Typeface.BOLD
                    )
                }
                val lines = buildList {
                    add("Paciente: ${examen.pacienteNombre}")
                    add("Examen: ${examen.tipoExamen}")
                    add("Ojo evaluado: ${examen.ojoEvaluado}")
                    add("Fecha: ${examen.fecha}")
                    add("Sucursal: ${examen.sucursal}")
                    add("Especialista: ${examen.profesional}")
                    add("Estado del examen: ${examen.estado}")
                    add("Estado de entrega: ${examen.estadoEntrega}")
                    add("Descripción: ${examen.descripcion}")
                    if (examen.resultado != null) {
                        add("Resumen del resultado: ${examen.resultado.resumen}")
                        add("Observación médica: ${examen.resultado.observacion}")
                        add("Registrado por: ${examen.resultado.registradoPor}")
                        add("Fecha del resultado: ${examen.resultado.fechaObservacion}")
                    } else {
                        add("Resultado clínico: Aún no hay resultado registrado.")
                    }
                    add("Documentos adjuntos:")
                    if (documentos.isEmpty()) {
                        add("No hay archivos adjuntos.")
                    } else {
                        documentos.forEach { doc ->
                            add("${doc.nombre} — ${doc.tipo}, ${doc.tamanio}, cargado: ${doc.fechaCarga}")
                        }
                    }
                    add("Informe generado por OFTAPP")
                }

                var pageNumber = 1
                var page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
                var y = 52f
                page.canvas.drawText("Informe del examen oftalmológico", 40f, y, titlePaint)
                y += 34f

                fun nextPage() {
                    document.finishPage(page)
                    pageNumber++
                    page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
                    y = 52f
                    page.canvas.drawText("Informe del examen oftalmológico (continuación)", 40f, y, titlePaint)
                    y += 34f
                }

                lines.forEach { paragraph ->
                    var currentLine = ""
                    paragraph.split(Regex("\\s+")).forEach { word ->
                        val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
                        if (bodyPaint.measureText(candidate) > 510f && currentLine.isNotEmpty()) {
                            if (y > 790f) nextPage()
                            page.canvas.drawText(currentLine, 42f, y, bodyPaint)
                            y += 21f
                            currentLine = word
                        } else {
                            currentLine = candidate
                        }
                    }
                    if (y > 790f) nextPage()
                    page.canvas.drawText(currentLine, 42f, y, bodyPaint)
                    y += 25f
                }

                document.finishPage(page)
                try {
                    FileOutputStream(file).use(document::writeTo)
                } finally {
                    document.close()
                }
                return file
            }
