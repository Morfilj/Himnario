package com.example.himnario

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChordUtilsTest {

    @Test
    fun parseLine_withMultipleChordsAndLeadingText() {
        val result = ChordUtils.parseLine("con [G]una voz u[D]nida...")
        assertEquals(
            listOf(
                ChordSegment(chord = null, lyric = "con "),
                ChordSegment(chord = "G", lyric = "una voz u"),
                ChordSegment(chord = "D", lyric = "nida...")
            ),
            result
        )
    }

    @Test
    fun parseLine_plainTextWithoutChords() {
        val result = ChordUtils.parseLine("Santo, Santo, Santo")
        assertEquals(listOf(ChordSegment(chord = null, lyric = "Santo, Santo, Santo")), result)
    }

    @Test
    fun parseLine_emptyLine() {
        assertTrue(ChordUtils.parseLine("").isEmpty())
    }

    @Test
    fun transposeChord_majorAndMinorUpAndDown() {
        assertEquals("A", ChordUtils.transposeChord("G", 2))
        assertEquals("F#m", ChordUtils.transposeChord("Em", 2))
        assertEquals("B", ChordUtils.transposeChord("C", -1))
        assertEquals("C", ChordUtils.transposeChord("C", 12))
    }

    @Test
    fun transposeChord_slashChordsAndFlats() {
        assertEquals("A/C#", ChordUtils.transposeChord("G/B", 2))
        assertEquals("Eb", ChordUtils.transposeChord("D", 1, useFlats = true))
        assertEquals("Gmaj7", ChordUtils.transposeChord("Fmaj7", 2))
    }

    @Test
    fun transposeLyrics_replacesAllBracketedChords() {
        val input = "[G]Te loamos, oh, [C]Dios,\ncon [G]una voz u[D]nida..."
        val expected = "[A]Te loamos, oh, [D]Dios,\ncon [A]una voz u[E]nida..."
        assertEquals(expected, ChordUtils.transposeLyrics(input, 2))
    }

    @Test
    fun prefersFlats_matchesFlatAndSubdominantKeys() {
        assertTrue(ChordUtils.prefersFlats("F"))
        assertTrue(ChordUtils.prefersFlats("Bb"))
        assertTrue(ChordUtils.prefersFlats("Dm"))
        assertFalse(ChordUtils.prefersFlats("G"))
        assertFalse(ChordUtils.prefersFlats("C"))
    }

    @Test
    fun splitIntoWordChunks_keepsWholeWordsAndAttachedChords() {
        val chunks = ChordUtils.splitIntoWordChunks("[G]Sublime gra[C]cia")
        assertEquals(2, chunks.size)
        assertEquals("Sublime ", chunks[0].lyric)
        assertEquals(listOf(PlacedChord("G", 0)), chunks[0].chords)
        assertEquals(0, chunks[0].startChordIndex)

        assertEquals("gracia", chunks[1].lyric)
        assertEquals(listOf(PlacedChord("C", 3)), chunks[1].chords)
        assertEquals(1, chunks[1].startChordIndex)
    }

    @Test
    fun moveChordInLine_nudgesRightAndLeftByOneCharacter() {
        val line = "1 [G]Señor"
        val movedRight = ChordUtils.moveChordInLine(line, 0, +1)
        assertEquals("1 S[G]eñor", movedRight)
        val movedLeft = ChordUtils.moveChordInLine(movedRight, 0, -2)
        assertEquals("1[G] Señor", movedLeft)
    }

    @Test
    fun moveChordInLine_clampsAtLineBounds() {
        assertEquals("[G]Hola", ChordUtils.moveChordInLine("[G]Hola", 0, -5))
        assertEquals("Hola[G]", ChordUtils.moveChordInLine("Ho[G]la", 0, +10))
    }

    @Test
    fun removeChordInLine_removesOnlyTargetChord() {
        val line = "[G]Sublime [C]gracia [D]fiel"
        assertEquals("[G]Sublime gracia [D]fiel", ChordUtils.removeChordInLine(line, 1))
    }

    @Test
    fun extractUniqueChords_preservesFirstAppearanceOrder() {
        val lyrics = "[G]Te loamos, oh, [C]Dios,\ncon [G]una voz u[D]nida [Em]hoy [C]aquí"
        assertEquals(listOf("G", "C", "D", "Em"), ChordUtils.extractUniqueChords(lyrics))
    }

    @Test
    fun insertChordInLine_insertsAtExactColumnAndReturnsIndex() {
        val line = "[G]Sublime gracia fiel"
        val (updated, newIndex) = ChordUtils.insertChordInLine(line, "C", 8)
        assertEquals("[G]Sublime [C]gracia fiel", updated)
        assertEquals(1, newIndex)
    }

    @Test
    fun toLatinNotation_convertsChordsAndSlashChords() {
        assertEquals("Sol", ChordUtils.toLatinNotation("G"))
        assertEquals("Fa#m7", ChordUtils.toLatinNotation("F#m7"))
        assertEquals("Sol/Si", ChordUtils.toLatinNotation("G/B"))
        assertEquals("Mib", ChordUtils.toLatinNotation("Eb"))
    }

    @Test
    fun formatLyricsNotation_convertsAllBracketedChords() {
        val input = "[G]Te loamos, oh, [C]Dios, [Em]hoy [D7]aquí"
        assertEquals(
            "[Sol]Te loamos, oh, [Do]Dios, [Mim]hoy [Re7]aquí",
            ChordUtils.formatLyricsNotation(input, useLatin = true)
        )
        assertEquals(input, ChordUtils.formatLyricsNotation(input, useLatin = false))
    }
}
