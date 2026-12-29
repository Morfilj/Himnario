package com.example.himnario

import org.json.JSONArray
import org.json.JSONObject

/**
 * Utilidades para importar y exportar himnos en JSON y ChordPro (.cho/.pro/.txt),
 * además de convertir texto con "acordes encima de la letra" al formato ChordPro.
 */
object HimnoIoUtils {

    private val DIRECTIVE_REGEX = Regex("^\\{([a-zA-Z_]+)\\s*:\\s*(.+?)\\s*\\}$")
    private val SINGLE_CHORD_PATTERN = Regex(
        "^[A-G][#b]?(?:maj|min|m|dim|aug|sus|add)?\\d*(?:[#b]\\d+)*(?:/[A-G][#b]?)?$"
    )
    private val CHORD_MATCH_REGEX = Regex("\\S+")

    fun exportToJson(himnos: List<Himno>): String {
        val array = JSONArray()
        himnos.forEach { himno ->
            val obj = JSONObject()
                .put("numero", himno.numero)
                .put("titulo", himno.titulo)
                .put("tono", himno.tono)
                .put("letraConAcordes", himno.letraConAcordes)
                .put("esFavorito", himno.esFavorito)
                .put("revisado", himno.revisado)
                .put("cantante", himno.cantante)
                .put("tempo", himno.tempo)
            array.put(obj)
        }
        return array.toString(2)
    }

    fun parseJson(jsonText: String): List<Himno> {
        val trimmed = jsonText.trim()
        if (trimmed.isEmpty()) return emptyList()

        val result = mutableListOf<Himno>()
        val array = if (trimmed.startsWith("[")) {
            JSONArray(trimmed)
        } else {
            JSONArray().put(JSONObject(trimmed))
        }

        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val titulo = obj.optString("titulo", "").trim()
            val letra = obj.optString("letraConAcordes", "")
            if (titulo.isEmpty() || letra.isBlank()) continue

            val numero = obj.optInt("numero", 0).coerceAtLeast(0)
            val tono = obj.optString("tono", "").trim()
            val esFavorito = obj.optBoolean("esFavorito", false)
            val revisado = obj.optBoolean("revisado", false)
            val cantante = obj.optString("cantante", "").trim()
            val tempo = obj.optString("tempo", "").trim()
            result.add(
                Himno(
                    numero = numero,
                    titulo = titulo,
                    letraConAcordes = letra,
                    tono = tono,
                    esFavorito = esFavorito,
                    revisado = revisado,
                    cantante = cantante,
                    tempo = tempo
                )
            )
        }
        return result
    }

    /**
     * Parsea un archivo ChordPro (.cho/.pro/.crd) o texto plano con directivas opcionales:
     * {title: ...}, {t: ...}, {key: ...}, {k: ...}, {number: ...}, {n: ...}.
     * Si detecta líneas con acordes encima de la letra, los convierte a [Acorde]letra.
     */
    fun parseChordPro(content: String, fallbackTitle: String, fallbackNumber: Int): Himno {
        var titulo = fallbackTitle.trim().ifEmpty { "Himno sin título" }
        var tono = ""
        var numero = if (fallbackNumber > 0) fallbackNumber else 1
        var cantante = ""
        var tempo = ""

        val bodyLines = mutableListOf<String>()

        for (rawLine in content.lines()) {
            val line = rawLine.trimEnd()
            val directive = DIRECTIVE_REGEX.matchEntire(line.trim())
            if (directive != null) {
                val key = directive.groupValues[1].lowercase()
                val value = directive.groupValues[2].trim()
                when (key) {
                    "title", "t", "titulo" -> if (value.isNotEmpty()) titulo = value
                    "key", "k", "tono" -> tono = value
                    "artist", "cantante", "autor", "author" -> cantante = value
                    "tempo", "bpm" -> tempo = value
                    "number", "n", "numero" -> {
                        value.toIntOrNull()?.takeIf { it > 0 }?.let { numero = it }
                    }
                    "comment", "c", "subtitle", "st" -> bodyLines.add(value)
                }
            } else {
                bodyLines.add(line)
            }
        }

        val bodyText = bodyLines.joinToString("\n").trim()
        val finalLyrics = if (!bodyText.contains("[") && bodyText.isNotEmpty()) {
            convertChordOverLyricToChordPro(bodyText)
        } else {
            bodyText
        }

        return Himno(
            numero = numero,
            titulo = titulo,
            letraConAcordes = finalLyrics,
            tono = tono,
            cantante = cantante,
            tempo = tempo
        )
    }

    /**
     * Convierte texto pegado/extraído de un PDF donde los acordes están en una línea
     * encima de la letra al formato ChordPro `[G]Te loamos, oh [C]Dios`.
     */
    fun convertChordOverLyricToChordPro(text: String): String {
        val lines = text.lines()
        val output = mutableListOf<String>()
        var i = 0

        while (i < lines.size) {
            val current = lines[i]
            val next = lines.getOrNull(i + 1)

            if (isChordLine(current) && next != null && next.isNotBlank() && !isChordLine(next)) {
                output.add(mergeChordAndLyricLine(current, next))
                i += 2
            } else {
                output.add(current)
                i += 1
            }
        }

        return output.joinToString("\n")
    }

    fun isChordLine(line: String): Boolean {
        val tokens = line.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return false
        return tokens.all { SINGLE_CHORD_PATTERN.matches(it) }
    }

    private fun mergeChordAndLyricLine(chordLine: String, lyricLine: String): String {
        val matches = CHORD_MATCH_REGEX.findAll(chordLine).toList()
        if (matches.isEmpty()) return lyricLine

        val builder = StringBuilder(lyricLine)
        // Asegurar longitud suficiente si algún acorde queda más allá del final de la letra
        val maxPos = matches.last().range.first
        while (builder.length < maxPos) {
            builder.append(' ')
        }

        // Insertar de derecha a izquierda para no desplazar las posiciones previas
        for (match in matches.asReversed()) {
            val pos = match.range.first.coerceIn(0, builder.length)
            builder.insert(pos, "[${match.value}]")
        }

        return builder.toString().trimEnd()
    }
}
