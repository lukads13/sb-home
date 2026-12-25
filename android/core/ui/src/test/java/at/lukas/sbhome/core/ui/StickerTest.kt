package at.lukas.sbhome.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StickerTest {
    @Test
    fun derselbeEintragBekommtDenselbenSticker() {
        assertEquals(motivNummer("abc", 6), motivNummer("abc", 6))
    }

    @Test
    fun nummerLiegtImmerImBereich() {
        // Auch Ids mit negativem Hashcode
        (0..500).forEach { assertTrue(motivNummer("aufgabe$it", 6) in 0..5) }
        assertEquals(6, (0..500).map { motivNummer("aufgabe$it", 6) }.toSet().size)
    }
}
