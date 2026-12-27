package com.example.himnario

/**
 * Representa un fragmento de una línea en formato ChordPro:
 * un acorde opcional alineado encima de un tramo de letra.
 */
data class ChordSegment(
    val chord: String?,
    val lyric: String
)

/**
 * Un acorde ubicado en una posición exacta (índice de carácter) de la letra sin corchetes.
 */
data class PlacedChord(
    val chord: String,
    val lyricIndex: Int
)

/**
 * Una palabra completa (con sus espacios finales) y los acordes que caen sobre ella.
 * Permite hacer salto de línea por palabra sin separar nunca el acorde de su sílaba.
 */
data class WordChordChunk(
    val lyric: String,
    val chords: List<PlacedChord>,
    val startChordIndex: Int
)

object ChordUtils {

    private val NOTES_SHARP = listOf(
        "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    )

    private val NOTES_FLAT = listOf(
        "C", "Db", "D", "Eb", "E", "F", "Gb", "G", "Ab", "A", "Bb", "B"
    )

    private val NOTE_TO_INDEX = mapOf(
        "C" to 0, "B#" to 0,
        "C#" to 1, "Db" to 1,
        "D" to 2,
        "D#" to 3, "Eb" to 3,
        "E" to 4, "Fb" to 4,
        "F" to 5, "E#" to 5,
        "F#" to 6, "Gb" to 6,
        "G" to 7,
        "G#" to 8, "Ab" to 8,
        "A" to 9,
        "A#" to 10, "Bb" to 10,
        "B" to 11, "Cb" to 11
    )

    private val CHORD_TOKEN_REGEX = Regex("\\[([^]]+)]")
    private val SINGLE_CHORD_REGEX = Regex("^([A-G][#b]?)(.*)$")

    /**
     * Convierte una línea en formato ChordPro en una lista de segmentos acorde + letra.
     */
    fun parseLine(line: String): List<ChordSegment> {
        if (line.isEmpty()) return emptyList()

        val matches = CHORD_TOKEN_REGEX.findAll(line).toList()
        if (matches.isEmpty()) {
            return listOf(ChordSegment(chord = null, lyric = line))
        }

        val segments = mutableListOf<ChordSegment>()

        val firstStart = matches.first().range.first
        if (firstStart > 0) {
            segments.add(ChordSegment(chord = null, lyric = line.substring(0, firstStart)))
        }

        for (i in matches.indices) {
            val match = matches[i]
            val chord = match.groupValues[1].trim()
            val lyricStart = match.range.last + 1
            val lyricEnd = if (i + 1 < matches.size) matches[i + 1].range.first else line.length
            val lyric = line.substring(lyricStart, lyricEnd)
            segments.add(ChordSegment(chord = chord, lyric = lyric))
        }

        return segments
    }

    /**
     * Transpone una nota raíz o acorde completo (incluyendo bajos con '/', p. ej. "G/B")
     * en la cantidad de semitonos indicada.
     */
    fun transposeChord(chord: String, semitones: Int, useFlats: Boolean = false): String {
        val trimmed = chord.trim()
        if (trimmed.isEmpty() || semitones % 12 == 0) return trimmed

        return trimmed.split("/").joinToString("/") { part ->
            transposeSinglePart(part.trim(), semitones, useFlats)
        }
    }

    /**
     * Devuelve el texto en formato ChordPro con todos los acordes transpuestos.
     */
    fun transposeLyrics(lyricsWithChords: String, semitones: Int, useFlats: Boolean = false): String {
        if (semitones % 12 == 0) return lyricsWithChords
        return CHORD_TOKEN_REGEX.replace(lyricsWithChords) { match ->
            val chord = match.groupValues[1]
            "[${transposeChord(chord, semitones, useFlats)}]"
        }
    }

    /**
     * Indica si conviene preferir bemoles al mostrar una tonalidad o acorde.
     */
    fun prefersFlats(key: String): Boolean {
        return key.contains("b") || key in setOf("F", "Dm", "Gm", "Cm", "Fm", "Bbm", "Ebm")
    }

    /**
     * Separa una línea ChordPro en la letra sin corchetes y la lista de acordes con su columna exacta.
     */
    fun parsePlacedChords(line: String): Pair<String, List<PlacedChord>> {
        val lyricBuilder = StringBuilder()
        val chords = mutableListOf<PlacedChord>()
        var cursor = 0

        for (match in CHORD_TOKEN_REGEX.findAll(line)) {
            if (match.range.first > cursor) {
                lyricBuilder.append(line.substring(cursor, match.range.first))
            }
            val chord = match.groupValues[1].trim()
            if (chord.isNotEmpty()) {
                chords.add(PlacedChord(chord = chord, lyricIndex = lyricBuilder.length))
            }
            cursor = match.range.last + 1
        }
        if (cursor < line.length) {
            lyricBuilder.append(line.substring(cursor))
        }

        return lyricBuilder.toString() to chords
    }

    /**
     * Reconstruye una línea ChordPro a partir de la letra plana y la lista de acordes con posición.
     */
    fun buildChordProLine(lyric: String, chords: List<PlacedChord>): String {
        if (chords.isEmpty()) return lyric

        val maxPos = chords.maxOf { it.lyricIndex }.coerceAtLeast(0)
        val builder = StringBuilder(lyric)
        while (builder.length < maxPos) {
            builder.append(' ')
        }

        // Insertar de derecha a izquierda preservando el orden relativo si comparten posición
        val indexed = chords.withIndex()
            .sortedWith(compareByDescending<IndexedValue<PlacedChord>> { it.value.lyricIndex }
                .thenByDescending { it.index })

        for (item in indexed) {
            val pos = item.value.lyricIndex.coerceIn(0, builder.length)
            builder.insert(pos, "[${item.value.chord}]")
        }

        return builder.toString()
    }

    /**
     * Agrupa una línea en palabras completas (cada palabra con su espacio final)
     * junto con los acordes que pertenecen a esa palabra.
     * Así, si una palabra baja al siguiente renglón, su acorde baja con ella.
     */
    fun splitIntoWordChunks(line: String): List<WordChordChunk> {
        val (lyric, chords) = parsePlacedChords(line)
        if (lyric.isEmpty() && chords.isEmpty()) return emptyList()

        // Rangos [start, end) de cada palabra + sus espacios posteriores (y espacios iniciales si los hay)
        val ranges = mutableListOf<IntRange>()
        var i = 0
        while (i < lyric.length) {
            val start = i
            while (i < lyric.length && lyric[i].isWhitespace()) i++
            while (i < lyric.length && !lyric[i].isWhitespace()) i++
            while (i < lyric.length && lyric[i].isWhitespace()) i++
            ranges.add(start until i)
        }

        if (ranges.isEmpty()) {
            // Línea con acordes pero sin letra
            val maxLen = (chords.maxOfOrNull { it.lyricIndex + it.chord.length } ?: 0).coerceAtLeast(1)
            return listOf(
                WordChordChunk(
                    lyric = " ".repeat(maxLen),
                    chords = chords,
                    startChordIndex = 0
                )
            )
        }

        val chunks = mutableListOf<WordChordChunk>()
        var chordPtr = 0

        for (rangeIndex in ranges.indices) {
            val range = ranges[rangeIndex]
            val isLast = rangeIndex == ranges.lastIndex
            val chunkLyric = lyric.substring(range.first, range.last + 1)
            val startChordIdx = chordPtr
            val chunkChords = mutableListOf<PlacedChord>()

            while (chordPtr < chords.size) {
                val c = chords[chordPtr]
                val belongsHere = if (isLast) {
                    c.lyricIndex >= range.first
                } else {
                    c.lyricIndex in range.first..range.last
                }
                if (belongsHere) {
                    chunkChords.add(
                        PlacedChord(
                            chord = c.chord,
                            lyricIndex = (c.lyricIndex - range.first).coerceAtLeast(0)
                        )
                    )
                    chordPtr++
                } else {
                    break
                }
            }

            chunks.add(
                WordChordChunk(
                    lyric = chunkLyric,
                    chords = chunkChords,
                    startChordIndex = startChordIdx
                )
            )
        }

        return chunks
    }

    /**
     * Mueve el acorde en la posición `chordIndex` una cantidad `delta` de caracteres
     * (-1 izquierda, +1 derecha) dentro de la línea ChordPro.
     */
    fun moveChordInLine(line: String, chordIndex: Int, delta: Int): String {
        val (lyric, chords) = parsePlacedChords(line)
        if (chordIndex !in chords.indices || delta == 0) return line

        val target = chords[chordIndex]
        val newIndex = (target.lyricIndex + delta).coerceIn(0, lyric.length)
        if (newIndex == target.lyricIndex) return line

        val updated = chords.toMutableList()
        updated[chordIndex] = target.copy(lyricIndex = newIndex)
        return buildChordProLine(lyric, updated)
    }

    /**
     * Elimina el acorde en la posición `chordIndex` dentro de la línea ChordPro.
     */
    fun removeChordInLine(line: String, chordIndex: Int): String {
        val (lyric, chords) = parsePlacedChords(line)
        if (chordIndex !in chords.indices) return line

        val updated = chords.toMutableList()
        updated.removeAt(chordIndex)
        return buildChordProLine(lyric, updated)
    }

    /**
     * Extrae todos los acordes únicos usados en la letra, respetando el orden en que aparecen.
     */
    fun extractUniqueChords(lyricsWithChords: String): List<String> {
        val result = linkedSetOf<String>()
        for (match in CHORD_TOKEN_REGEX.findAll(lyricsWithChords)) {
            val chord = match.groupValues[1].trim()
            if (chord.isNotEmpty()) {
                result.add(chord)
            }
        }
        return result.toList()
    }

    /**
     * Inserta un acorde `[chord]` en la columna `lyricIndex` de la línea y devuelve:
     * (línea actualizada, índice del acorde recién insertado).
     */
    fun insertChordInLine(line: String, chord: String, lyricIndex: Int): Pair<String, Int> {
        val cleanChord = chord.trim()
        if (cleanChord.isEmpty()) return line to -1

        val (lyric, chords) = parsePlacedChords(line)
        val clampedIndex = lyricIndex.coerceIn(0, lyric.length)
        val updated = chords.toMutableList()
        val insertPos = updated.indexOfFirst { it.lyricIndex > clampedIndex }
            .let { if (it == -1) updated.size else it }
        updated.add(insertPos, PlacedChord(chord = cleanChord, lyricIndex = clampedIndex))

        return buildChordProLine(lyric, updated) to insertPos
    }

    private val LATIN_NOTES = mapOf(
        "C" to "Do",
        "D" to "Re",
        "E" to "Mi",
        "F" to "Fa",
        "G" to "Sol",
        "A" to "La",
        "B" to "Si"
    )

    /**
     * Convierte un acorde en cifrado americano (ej: "G/B", "F#m7") a notación latina ("Sol/Si", "Fa#m7").
     */
    fun toLatinNotation(chord: String): String {
        val trimmed = chord.trim()
        if (trimmed.isEmpty()) return trimmed

        return trimmed.split("/").joinToString("/") { part ->
            val match = SINGLE_CHORD_REGEX.matchEntire(part.trim()) ?: return@joinToString part.trim()
            val root = match.groupValues[1]
            val suffix = match.groupValues[2]
            val letter = root.first().toString()
            val accidental = root.substring(1)
            val latin = LATIN_NOTES[letter] ?: letter
            "$latin$accidental$suffix"
        }
    }

    /**
     * Formatea un acorde según la notación elegida (americano o Do Re Mi).
     */
    fun formatChord(chord: String, useLatin: Boolean): String {
        return if (useLatin) toLatinNotation(chord) else chord.trim()
    }

    /**
     * Convierte todos los acordes `[Acorde]` en un texto ChordPro a notación latina si `useLatin` es true.
     */
    fun formatLyricsNotation(lyricsWithChords: String, useLatin: Boolean): String {
        if (!useLatin) return lyricsWithChords
        return CHORD_TOKEN_REGEX.replace(lyricsWithChords) { match ->
            val chord = match.groupValues[1]
            "[${toLatinNotation(chord)}]"
        }
    }

    private fun transposeSinglePart(part: String, semitones: Int, useFlats: Boolean): String {
        val match = SINGLE_CHORD_REGEX.matchEntire(part) ?: return part
        val root = match.groupValues[1]
        val suffix = match.groupValues[2]

        val baseIndex = NOTE_TO_INDEX[root] ?: return part
        val newIndex = Math.floorMod(baseIndex + semitones, 12)
        val scale = if (useFlats) NOTES_FLAT else NOTES_SHARP
        return "${scale[newIndex]}$suffix"
    }
}
