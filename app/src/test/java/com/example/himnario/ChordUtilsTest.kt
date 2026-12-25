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
}
