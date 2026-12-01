package com.example.oftapp.data.remote

import android.net.Uri
import com.example.oftapp.BuildConfig
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.TimeUnit

data class StoredObject(
    val bucket: String,
    val key: String
) {
    val uri: String
        get() = "insforge-storage://$bucket/${key.split('/').joinToString("/") { Uri.encode(it) }}"
}

object InsforgeStorageClient {
    const val EXAM_DOCUMENTS_BUCKET = "examenes"
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()

    fun storedObject(uriString: String?): StoredObject? {
        val uri = uriString?.let(Uri::parse) ?: return null
        if (uri.scheme != "insforge-storage") return null
        val bucket = uri.host ?: return null
        val key = uri.pathSegments.joinToString("/")
        if (key.isBlank()) return null
        return StoredObject(bucket, key)
    }

    fun uploadPdf(file: File, examId: Long): StoredObject {
        require(file.isFile && file.length() > 0) { "El PDF seleccionado no existe o está vacío." }
        val safeName = file.name.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val key = "$examId/${UUID.randomUUID()}_$safeName"
        val strategy = postJson(
            "api/storage/buckets/$EXAM_DOCUMENTS_BUCKET/upload-strategy",
            JsonObject().apply {
                addProperty("filename", key)
                addProperty("contentType", "application/pdf")
                addProperty("size", file.length())
            }
        )
        val uploadUrl = strategy.get("uploadUrl")?.asString
            ?: error("InsForge no devolvió una URL para subir el PDF.")
        val method = strategy.get("method")?.asString ?: "direct"
        val formBuilder = MultipartBody.Builder().setType(MultipartBody.FORM)
        strategy.getAsJsonObject("fields")?.entrySet()?.forEach { (name, value) ->
            formBuilder.addFormDataPart(name, value.asString)
        }
        formBuilder.addFormDataPart(
            "file",
            file.name,
            file.asRequestBody("application/pdf".toMediaType())
        )
        val requestBuilder = Request.Builder()
            .url(resolveUrl(uploadUrl))
            .method(
                if (method == "direct") "PUT" else "POST",
                formBuilder.build()
            )
        if (method == "direct") addApiHeaders(requestBuilder)
        execute(requestBuilder.build())

        if (strategy.get("confirmRequired")?.asBoolean == true) {
            val confirmUrl = strategy.get("confirmUrl")?.asString
                ?: error("InsForge requiere confirmar la carga pero no devolvió la ruta de confirmación.")
            postJson(
                confirmUrl,
                JsonObject().apply {
                    addProperty("size", file.length())
                    addProperty("contentType", "application/pdf")
                }
            )
        }
        return StoredObject(
            bucket = EXAM_DOCUMENTS_BUCKET,
            key = strategy.get("key")?.asString ?: key
        )
    }

    fun downloadToFile(storedObject: StoredObject, destination: File) {
        val bucket = encodePathSegment(storedObject.bucket)
        val key = encodeObjectKey(storedObject.key)
        val strategy = executeJson(
            Request.Builder()
                .url(resolveUrl("api/storage/buckets/$bucket/download-strategy/objects/$key"))
                .get()
                .also(::addApiHeaders)
                .build()
        )
        val downloadUrl = strategy.get("url")?.asString
            ?: error("InsForge no devolvió una URL para descargar el PDF.")
        val request = Request.Builder().url(resolveUrl(downloadUrl)).get().apply {
            if (downloadUrl.startsWith("/")) addApiHeaders(this)
        }.build()
        val response = httpClient.newCall(request).execute()
        response.use {
            if (!it.isSuccessful) error("La descarga del PDF falló (HTTP ${it.code}).")
            val body = it.body ?: error("InsForge devolvió una descarga vacía.")
            FileOutputStream(destination).use { output -> body.byteStream().copyTo(output) }
        }
        require(destination.length() > 0) { "El PDF descargado está vacío." }
    }

    fun delete(storedObject: StoredObject) {
        val bucket = encodePathSegment(storedObject.bucket)
        val key = encodeObjectKey(storedObject.key)
        val request = Request.Builder()
            .url(resolveUrl("api/storage/buckets/$bucket/objects/$key"))
            .delete()
            .also(::addApiHeaders)
            .build()
        execute(request)
    }

    private fun postJson(path: String, payload: JsonObject): JsonObject {
        val request = Request.Builder()
            .url(resolveUrl(path))
            .post(payload.toString().toRequestBody(jsonMediaType))
            .also(::addApiHeaders)
            .build()
        return executeJson(request)
    }

    private fun executeJson(request: Request): JsonObject {
        val response = httpClient.newCall(request).execute()
        response.use {
            val body = it.body?.string().orEmpty()
            if (!it.isSuccessful) {
                error("InsForge rechazó la operación de almacenamiento (HTTP ${it.code}): ${body.take(300)}")
            }
            if (body.isBlank()) return JsonObject()
            return JsonParser.parseString(body).asJsonObject
        }
    }

    private fun execute(request: Request) {
        val response = httpClient.newCall(request).execute()
        response.use {
            if (!it.isSuccessful) {
                val body = it.body?.string().orEmpty()
                error("InsForge rechazó la operación de almacenamiento (HTTP ${it.code}): ${body.take(300)}")
            }
        }
    }

    private fun addApiHeaders(builder: Request.Builder) {
        val token = InsforgeSession.accessToken?.takeIf(String::isNotBlank)
            ?: BuildConfig.INSFORGE_ANON_KEY.ifBlank { InsforgeApiService.DEFAULT_ANON_KEY }
        builder.header("Authorization", "Bearer $token")
            .header("x-api-key", InsforgeApiService.API_KEY)
    }

    private fun resolveUrl(pathOrUrl: String): String =
        if (pathOrUrl.startsWith("http://") || pathOrUrl.startsWith("https://")) pathOrUrl
        else InsforgeApiService.BASE_URL.trimEnd('/') + "/" + pathOrUrl.trimStart('/')

    private fun encodeObjectKey(key: String): String =
        key.split('/').joinToString("/") { encodePathSegment(it) }

    private fun encodePathSegment(segment: String): String =
        URLEncoder.encode(segment, Charsets.UTF_8.name()).replace("+", "%20")
}
