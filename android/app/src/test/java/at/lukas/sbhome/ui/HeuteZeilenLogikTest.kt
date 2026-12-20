package at.lukas.sbhome.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HeuteZeilenLogikTest {
    private fun mit(zeilen: List<String>, vararg k: Pair<Int, String>) =
        HeuteZeilenLogik.mitKuerzlich(zeilen, k.map { Kuerzlich(it.first, it.second) }) { it }

    @Test
    fun ohneKuerzlichUnveraendert() {
        assertEquals(listOf("a", "b"), mit(listOf("a", "b")))
    }

    @Test
    fun abgehakteBleibtAnIhrerStelle() {
        assertEquals(listOf("a", "b", "c"), mit(listOf("a", "c"), 1 to "b"))
        assertEquals(listOf("x", "a"), mit(listOf("a"), 0 to "x"))
    }

    @Test
    fun mehrereAbgehakteInReihenfolge() {
        assertEquals(listOf("a", "b", "c", "d"), mit(listOf("b", "d"), 2 to "c", 0 to "a"))
    }

    @Test
    fun stelleHinterDemEnde() {
        assertEquals(listOf("a", "z"), mit(listOf("a"), 7 to "z"))
    }

    @Test
    fun zeileDesModulsGewinnt() {
        assertEquals(listOf("a", "b"), mit(listOf("a", "b"), 0 to "b"))
    }
}
