package com.example.himnario

import android.content.Context
import android.util.Base64
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed class PublishResult {
    data class Success(
        val version: Int,
        val firestoreUpdated: Boolean,
        val message: String
    ) : PublishResult()

    data class Error(val message: String) : PublishResult()
}

/**
 * Utilidad exclusiva del flavor `admin` para publicar `catalogo/himnos.json`
 * directamente en GitHub mediante la API REST oficial y (si las reglas/Auth lo permiten)
 * actualizar `catalogo/info.version` en Firestore.
 *
 * El token de GitHub se guarda SOLO en el teléfono del administrador (SharedPreferences).
 */
object AdminPublisher {

    private const val PREFS_NAME = "himnario_admin_publish"
    private const val KEY_GITHUB_TOKEN = "github_token"
    private const val GITHUB_OWNER = "Morfilj"
    private const val GITHUB_REPO = "Himnario"
    private const val CATALOG_PATH = "catalogo/himnos.json"
    private const val CATALOG_BRANCH = "master"
    private const val FIRESTORE_DB_ID = "himnario-db"
    private const val TIMEOUT_MS = 15_000

    fun getSavedToken(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_GITHUB_TOKEN, "").orEmpty().trim()
    }

    fun saveToken(context: Context, token: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_GITHUB_TOKEN, token.trim()).apply()
    }

    fun clearToken(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_GITHUB_TOKEN).apply()
    }

    suspend fun publishCatalog(
        context: Context,
        himnos: List<Himno>,
        newVersion: Int,
        commitMessage: String,
        githubToken: String
    ): PublishResult = withContext(Dispatchers.IO) {
        val token = githubToken.trim()
        if (token.isEmpty()) {
            return@withContext PublishResult.Error("Falta el token de GitHub.")
        }
        if (himnos.isEmpty()) {
            return@withContext PublishResult.Error("No hay himnos para publicar.")
        }
        if (newVersion <= 0) {
            return@withContext PublishResult.Error("La versión debe ser un número entero mayor a 0.")
        }

        // 1. Subir catalogo/himnos.json a GitHub (commit automático)
        val jsonContent = HimnoIoUtils.exportToJson(himnos)
        val cleanMessage = commitMessage.trim().ifEmpty { "Publicar catálogo v$newVersion" }

        val githubError = uploadToGitHub(
            token = token,
            jsonContent = jsonContent,
            commitMessage = cleanMessage
        )
        if (githubError != null) {
            return@withContext PublishResult.Error(githubError)
        }

        // Guardar el token solo después de confirmar que funciona
        saveToken(context, token)

        // 2. Intentar actualizar version en Firestore (`himnario-db` -> `catalogo/info`)
        val firestoreOk = tryUpdateFirestoreVersion(newVersion)
        if (firestoreOk) {
            // Actualizar versión local para que este mismo celular no lo vuelva a descargar
            context.getSharedPreferences("himnario_sync", Context.MODE_PRIVATE)
                .edit()
                .putInt("catalogo_version", newVersion)
                .apply()
            PublishResult.Success(
                version = newVersion,
                firestoreUpdated = true,
                message = "Publicado v$newVersion en GitHub y Firebase."
            )
        } else {
            PublishResult.Success(
                version = newVersion,
                firestoreUpdated = false,
                message = "Subido a GitHub ✓. Ahora cambia version a $newVersion en Firebase Console."
            )
        }
    }

    private fun uploadToGitHub(
        token: String,
        jsonContent: String,
        commitMessage: String
    ): String? {
        return try {
            val apiUrl = "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/contents/$CATALOG_PATH"
            val currentSha = fetchExistingFileSha(apiUrl, token)

            val contentBase64 = Base64.encodeToString(
                jsonContent.toByteArray(Charsets.UTF_8),
                Base64.NO_WRAP
            )

            val body = JSONObject()
                .put("message", commitMessage)
                .put("content", contentBase64)
                .put("branch", CATALOG_BRANCH)
                .apply {
                    if (!currentSha.isNullOrEmpty()) {
                        put("sha", currentSha)
                    }
                }

            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "HimnarioAdmin-Android")
            }

            try {
                conn.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body.toString()) }
                val code = conn.responseCode
                if (code in 200..299) {
                    null
                } else {
                    val errorBody = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                    when (code) {
                        401 -> "Token de GitHub inválido o expirado (401)."
                        403 -> "El token no tiene permiso de escritura en Contents (403)."
                        404 -> "No se encontró el repositorio o la ruta (404)."
                        else -> "Error de GitHub (HTTP $code): ${errorBody.take(120)}"
                    }
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: Exception) {
            "Error de conexión con GitHub: ${e.message ?: "sin detalles"}"
        }
    }

    private fun fetchExistingFileSha(apiUrl: String, token: String): String? {
        val conn = (URL("$apiUrl?ref=$CATALOG_BRANCH").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "HimnarioAdmin-Android")
        }
        return try {
            val code = conn.responseCode
            if (code == 404) return null
            if (code !in 200..299) return null
            val responseText = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            JSONObject(responseText).optString("sha", "").ifEmpty { null }
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun tryUpdateFirestoreVersion(newVersion: Int): Boolean {
        return try {
            val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), FIRESTORE_DB_ID)
            val data = mapOf("version" to newVersion.toLong())
            suspendCancellableCoroutine<Unit> { cont ->
                db.collection("catalogo")
                    .document("info")
                    .set(data, SetOptions.merge())
                    .addOnSuccessListener {
                        if (cont.isActive) cont.resume(Unit)
                    }
                    .addOnFailureListener { e ->
                        if (cont.isActive) cont.resumeWithException(e)
                    }
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
