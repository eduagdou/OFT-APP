package com.example.oftapp.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.widget.Toast
import com.example.oftapp.data.remote.InsforgeStorageClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private data class PdfSession(
    val file: File,
    val descriptor: ParcelFileDescriptor,
    val renderer: PdfRenderer
)

@Composable
fun PdfViewerDialog(
    tituloDocumento: String,
    uriString: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var session by remember(uriString, tituloDocumento) { mutableStateOf<PdfSession?>(null) }
    var currentPageIndex by remember(uriString) { mutableIntStateOf(0) }
    var bitmapPage by remember(uriString) { mutableStateOf<Bitmap?>(null) }
    var errorCarga by remember(uriString) { mutableStateOf<String?>(null) }
    var totalPages by remember(uriString) { mutableIntStateOf(0) }
    var zoom by remember(uriString) { mutableFloatStateOf(1f) }
    var panX by remember(uriString) { mutableFloatStateOf(0f) }
    var panY by remember(uriString) { mutableFloatStateOf(0f) }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextZoom = (zoom * zoomChange).coerceIn(1f, 4f)
        zoom = nextZoom
        panX = if (nextZoom > 1f) panX + panChange.x else 0f
        panY = if (nextZoom > 1f) panY + panChange.y else 0f
    }

    val downloadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { destination ->
        val source = session?.file
        if (destination != null && source != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(destination, "w")?.use { output ->
                            source.inputStream().use { input -> input.copyTo(output) }
                        } ?: error("No se pudo crear el archivo de destino")
                    }
                    Toast.makeText(context, "PDF descargado", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(
                        context,
                        "No se pudo descargar el PDF: ${e.localizedMessage}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    LaunchedEffect(uriString, tituloDocumento) {
        session = null
        bitmapPage = null
        errorCarga = null
        totalPages = 0
        currentPageIndex = 0
        try {
            val opened = withContext(Dispatchers.IO) {
                val file = obtainPdfFile(context, uriString, tituloDocumento)
                val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                try {
                    PdfSession(file, descriptor, PdfRenderer(descriptor))
                } catch (e: Exception) {
                    descriptor.close()
                    throw e
                }
            }
            session = opened
            totalPages = opened.renderer.pageCount
            if (totalPages == 0) errorCarga = "El PDF no contiene páginas."
        } catch (e: Exception) {
            errorCarga = "No se pudo abrir el PDF: ${e.localizedMessage}"
        }
    }

    DisposableEffect(session) {
        val activeSession = session
        onDispose {
            activeSession?.let {
                runCatching { it.renderer.close() }
                runCatching { it.descriptor.close() }
            }
        }
    }

    LaunchedEffect(session, currentPageIndex) {
        val activeSession = session ?: return@LaunchedEffect
        try {
            bitmapPage = withContext(Dispatchers.IO) {
                synchronized(activeSession.renderer) {
                    activeSession.renderer.openPage(currentPageIndex).use { page ->
                        val scale = minOf(2.5f, 4096f / maxOf(page.width, page.height))
                        Bitmap.createBitmap(
                            (page.width * scale).toInt().coerceAtLeast(1),
                            (page.height * scale).toInt().coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888
                        ).also { bitmap ->
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            errorCarga = "No se pudo renderizar la página: ${e.localizedMessage}"
        }
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier.fillMaxWidth().height(560.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = tituloDocumento,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        errorCarga != null -> Text(
                            text = errorCarga.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp)
                        )
                        bitmapPage != null -> Image(
                            bitmap = bitmapPage!!.asImageBitmap(),
                            contentDescription = "Página ${currentPageIndex + 1} del PDF $tituloDocumento",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = zoom,
                                    scaleY = zoom,
                                    translationX = panX,
                                    translationY = panY
                                )
                                .transformable(transformState)
                        )
                        else -> Text("Cargando PDF...", color = MaterialTheme.colorScheme.onSurface)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { currentPageIndex--; zoom = 1f; panX = 0f; panY = 0f },
                        enabled = currentPageIndex > 0
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Página anterior")
                    }
                    Text(
                        text = if (totalPages > 0) "Página ${currentPageIndex + 1} de $totalPages" else "Página —",
                        style = MaterialTheme.typography.labelLarge
                    )
                    IconButton(
                        onClick = { currentPageIndex++; zoom = 1f; panX = 0f; panY = 0f },
                        enabled = currentPageIndex < totalPages - 1
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Página siguiente")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                zoom = (zoom - 0.25f).coerceAtLeast(1f)
                                if (zoom == 1f) { panX = 0f; panY = 0f }
                            },
                            enabled = zoom > 1f
                        ) {
                            Icon(Icons.Default.ZoomOut, contentDescription = "Alejar")
                        }
                        Text("${(zoom * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                        IconButton(
                            onClick = { zoom = (zoom + 0.25f).coerceAtMost(4f) },
                            enabled = zoom < 4f
                        ) {
                            Icon(Icons.Default.ZoomIn, contentDescription = "Acercar")
                        }
                    }
                    IconButton(
                        onClick = {
                            val safeName = tituloDocumento
                                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                                .removeSuffix(".pdf")
                                .ifBlank { "documento" }
                            downloadLauncher.launch("$safeName.pdf")
                        },
                        enabled = session != null
                    ) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = "Descargar PDF",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedButton(onClick = onDismiss) { Text("Cerrar") }
                }
            }
        }
    }
}

private fun obtainPdfFile(context: Context, uriString: String?, title: String): File {
    if (uriString.isNullOrBlank()) {
        val file = File(context.cacheDir, "oftapp_preview.pdf")
        if (!file.exists()) {
            val document = PdfDocument()
            try {
                val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
                val page = document.startPage(pageInfo)
                val paint = Paint().apply {
                    color = android.graphics.Color.BLACK
                    textSize = 20f
                    isAntiAlias = true
                }
                page.canvas.drawText("OFTAPP - Informe clínico", 40f, 60f, paint)
                paint.textSize = 14f
                page.canvas.drawText("Documento: $title", 40f, 100f, paint)
                document.finishPage(page)
                FileOutputStream(file).use(document::writeTo)
            } finally {
                document.close()
            }
        }
        return file
    }

    val uri = Uri.parse(uriString)
    if (uri.scheme == "file") {
        return File(uri.path ?: error("Ruta del PDF vacía")).also {
            require(it.isFile) { "El PDF seleccionado ya no existe." }
        }
    }
    val target = File(context.cacheDir, "pdf_${uriString.hashCode().toUInt()}.pdf")
    if (!target.exists() || target.length() == 0L) {
        val storedObject = InsforgeStorageClient.storedObject(uriString)
        if (storedObject != null) {
            InsforgeStorageClient.downloadToFile(storedObject, target)
        } else if (uri.scheme == "http" || uri.scheme == "https") {
            val connection = java.net.URL(uriString).openConnection() as java.net.HttpURLConnection
            try {
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.instanceFollowRedirects = true
                connection.inputStream.use { input -> FileOutputStream(target).use(input::copyTo) }
            } finally {
                connection.disconnect()
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use(input::copyTo)
            } ?: error("No se pudo leer el documento seleccionado.")
        }
    }
    require(target.length() > 0) { "El archivo PDF está vacío." }
    return target
}
