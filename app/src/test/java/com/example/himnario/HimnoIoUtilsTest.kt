package com.example.himnario

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HimnoIoUtilsTest {

    @Test
    fun parseChordPro_readsDirectivesAndLyrics() {
        val raw = """
            {title: Sublime Gracia}
            {key: G}
            {number: 12}
            [G]Sublime gracia [C]del Señor
            [G]que a un infeliz sal[D]vó
        """.trimIndent()

        val himno = HimnoIoUtils.parseChordPro(
            content = raw,
            fallbackTitle = "Fallback",
            fallbackNumber = 99
        )

        assertEquals(12, himno.numero)
        assertEquals("Sublime Gracia", himno.titulo)
        assertEquals("G", himno.tono)
        assertEquals("[G]Sublime gracia [C]del Señor\n[G]que a un infeliz sal[D]vó", himno.letraConAcordes)
    }

    @Test
    fun isChordLine_detectsChordsAndRejectsLyrics() {
        assertTrue(HimnoIoUtils.isChordLine("G       C     D7"))
        assertTrue(HimnoIoUtils.isChordLine("Am  Fmaj7  G/B  Em"))
        assertFalse(HimnoIoUtils.isChordLine("Te loamos oh Dios"))
        assertFalse(HimnoIoUtils.isChordLine("   "))
    }

    @Test
    fun convertChordOverLyricToChordPro_mergesLinesByColumn() {
        val raw = "G              C\nTe loamos, oh, Dios"
        val converted = HimnoIoUtils.convertChordOverLyricToChordPro(raw)
        assertEquals("[G]Te loamos, oh, [C]Dios", converted)
    }
}
