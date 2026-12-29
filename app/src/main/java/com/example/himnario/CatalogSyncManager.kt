package com.example.himnario

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed class SyncResult {
    data class Updated(val version: Int, val added: Int, val updated: Int) : SyncResult()
    data class UpToDate(val version: Int) : SyncResult()
    data class Error(val message: String) : SyncResult()
}

/**
 * Sincroniza el catálogo de himnos de forma offline-first:
 * 1. Lee solo 1 documento en Firestore (`catalogo/info` en `himnario-db`).
 * 2. Si `version` es mayor a la guardada localmente, descarga el JSON desde GitHub.
 * 3. Actualiza Room conservando el `id` y el estado `esFavorito` de cada himno.
 */
object CatalogSyncManager {

    private const val TAG = "CatalogSyncManager"
    private const val DATABASE_ID = "himnario-db"
    private const val COLLECTION_CATALOGO = "catalogo"
    private const val DOC_INFO = "info"
    private const val PREFS_NAME = "himnario_sync"
    private const val KEY_VERSION = "catalogo_version"
    private const val TIMEOUT_MS = 10_000

    fun getLocalVersion(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_VERSION, 0)
    }

    private fun saveLocalVersion(context: Context, version: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_VERSION, version).apply()
    }

    suspend fun syncIfNeeded(
        context: Context,
        dao: HimnoDao,
        forceDownload: Boolean = false
    ): SyncResult = withContext(Dispatchers.IO) {
        try {
            val localVersion = getLocalVersion(context)
            val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), DATABASE_ID)
            val doc = fetchInfoDocument(db)

            if (!doc.exists()) {
                return@withContext SyncResult.Error("No se encontró catalogo/info en Firebase.")
            }

            val remoteVersion = doc.getLong("version")?.toInt() ?: 0
            val jsonUrl = doc.getString("url")?.trim().orEmpty()

            if (remoteVersion <= 0 || jsonUrl.isEmpty()) {
                return@withContext SyncResult.Error("Faltan campos version o url en catalogo/info.")
            }

            if (!forceDownload && remoteVersion <= localVersion) {
                return@withContext SyncResult.UpToDate(localVersion)
            }

            val jsonText = downloadText(jsonUrl)
            val remoteHymns = HimnoIoUtils.parseJson(jsonText)

            if (remoteHymns.isEmpty()) {
                // El JSON remoto está vacío (ej. recién creado). Guardamos la versión para no bajarlo en bucle.
                saveLocalVersion(context, remoteVersion)
                return@withContext SyncResult.UpToDate(remoteVersion)
            }

            val existentes = dao.obtenerTodos().first()
            val porTitulo = existentes.associateBy { claveTitulo(it.titulo) }.toMutableMap()

            val nuevos = mutableListOf<Himno>()
            var actualizados = 0

            for (remoto in remoteHymns) {
                val clave = claveTitulo(remoto.titulo)
                if (clave.isEmpty()) continue

                val existente = porTitulo[clave]
                if (existente != null) {
                    val cambiado = existente.numero != remoto.numero ||
                        existente.titulo != remoto.titulo ||
                        existente.tono != remoto.tono ||
                        existente.letraConAcordes != remoto.letraConAcordes ||
                        existente.cantante != remoto.cantante ||
                        existente.tempo != remoto.tempo
                    if (cambiado) {
                        dao.actualizarHimno(
                            existente.copy(
                                numero = remoto.numero,
                                titulo = remoto.titulo,
                                tono = remoto.tono,
                                letraConAcordes = remoto.letraConAcordes,
                                cantante = remoto.cantante,
                                tempo = remoto.tempo
                                // esFavorito se conserva intacto
                            )
                        )
                        actualizados += 1
                    }
                } else {
                    val nuevo = remoto.copy(id = 0)
                    nuevos.add(nuevo)
                    porTitulo[clave] = nuevo
                }
            }

            if (nuevos.isNotEmpty()) {
                dao.insertarTodos(nuevos)
            }

            saveLocalVersion(context, remoteVersion)
            SyncResult.Updated(
                version = remoteVersion,
                added = nuevos.size,
                updated = actualizados
            )
        } catch (e: Exception) {
            Log.w(TAG, "Error sincronizando catálogo", e)
            SyncResult.Error("Sin conexión — usando himnario offline.")
        }
    }

    private suspend fun fetchInfoDocument(db: FirebaseFirestore): DocumentSnapshot {
        return suspendCancellableCoroutine { cont ->
            db.collection(COLLECTION_CATALOGO)
                .document(DOC_INFO)
                .get()
                .addOnSuccessListener { snapshot ->
                    if (cont.isActive) cont.resume(snapshot)
                }
                .addOnFailureListener { exception ->
                    if (cont.isActive) cont.resumeWithException(exception)
                }
        }
    }

    private fun downloadText(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Cache-Control", "no-cache")
        }
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                error("HTTP $code al descargar el catálogo")
            }
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun claveTitulo(titulo: String): String {
        val sinAcentos = Normalizer.normalize(titulo, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return sinAcentos.lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
    }
}
