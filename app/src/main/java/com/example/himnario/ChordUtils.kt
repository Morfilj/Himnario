package com.example.himnario

/**
 * Representa un fragmento de una línea en formato ChordPro:
 * un acorde opcional alineado encima de un tramo de letra.
 */
data class ChordSegment(
    val chord: String?,
    val lyric: String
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
