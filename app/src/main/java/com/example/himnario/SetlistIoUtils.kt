package com.example.himnario

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.Normalizer

data class SetlistImportItem(
    val numero: Int,
    val titulo: String,
    val semitonosOffset: Int
)

data class SetlistImportData(
    val nombre: String,
    val items: List<SetlistImportItem>
)

/**
 * Exporta e importa listas del día como archivos `.himlist` (JSON compacto),
 * para compartir por WhatsApp y abrir directamente en la app Himnario.
 */
object SetlistIoUtils {

    private const val FORMAT_ID = "himlist"
    private const val FORMAT_VERSION = 1
    private const val SETLISTS_DIR = "setlists"
    const val FILE_EXTENSION = "himlist"

    fun exportToJson(lista: ListaCulto, items: List<ItemPresentacion>): String {
        val itemsArray = JSONArray()
        items.forEach { item ->
            itemsArray.put(
                JSONObject()
                    .put("numero", item.himno.numero)
                    .put("titulo", item.himno.titulo)
                    .put("semitonosOffset", item.semitonosOffset)
            )
        }
        return JSONObject()
            .put("format", FORMAT_ID)
            .put("version", FORMAT_VERSION)
            .put("nombre", lista.nombre)
            .put("items", itemsArray)
            .toString(2)
    }

    fun parseJson(jsonText: String): SetlistImportData {
        val obj = JSONObject(jsonText.trim())
        val nombre = obj.optString("nombre", "Lista compartida").trim().ifEmpty { "Lista compartida" }
        val itemsArray = obj.optJSONArray("items") ?: JSONArray()
        val items = mutableListOf<SetlistImportItem>()
        for (i in 0 until itemsArray.length()) {
            val itemObj = itemsArray.optJSONObject(i) ?: continue
            val titulo = itemObj.optString("titulo", "").trim()
            val numero = itemObj.optInt("numero", 0).coerceAtLeast(0)
            val offset = itemObj.optInt("semitonosOffset", 0)
            if (titulo.isNotEmpty() || numero > 0) {
                items.add(SetlistImportItem(numero = numero, titulo = titulo, semitonosOffset = offset))
            }
        }
        return SetlistImportData(nombre = nombre, items = items)
    }

    fun readFromUri(context: Context, uri: Uri): Result<SetlistImportData> {
        return runCatching {
            val text = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } ?: error("No se pudo abrir el archivo de lista.")
            parseJson(text)
        }
    }

    fun shareSetlistFile(context: Context, lista: ListaCulto, items: List<ItemPresentacion>) {
        val json = exportToJson(lista, items)
        val dir = File(context.cacheDir, SETLISTS_DIR).apply { mkdirs() }
        val safeName = sanitizeFileName(lista.nombre).ifEmpty { "lista" }
        val file = File(dir, "$safeName.$FILE_EXTENSION")
        file.writeText(json, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Lista: ${lista.nombre}")
            putExtra(
                Intent.EXTRA_TEXT,
                "Lista \"${lista.nombre}\" (${items.size} canciones) — ábrela con Himnario."
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Compartir archivo .himlist"))
    }

    fun normalizarClaveTitulo(titulo: String): String {
        val sinAcentos = Normalizer.normalize(titulo, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return sinAcentos.lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
    }

    private fun sanitizeFileName(name: String): String {
        val sinAcentos = Normalizer.normalize(name, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return sinAcentos
            .replace(Regex("[^a-zA-Z0-9_-]+"), "_")
            .trim('_')
            .take(48)
    }
}
