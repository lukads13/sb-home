package at.lukas.sbhome.core.daten

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ZeitLogikTest {
    private val heute = LocalDate.of(2026, 12, 20)
    private fun e(titel: String, tag: LocalDate = heute, uhr: LocalTime? = null, erledigt: Boolean = false) =
        ZeitEintrag("todo", titel, titel, tag, uhr, 0xFF0E7C74, erledigt)

    @Test
    fun sortiertNachTagGanztaegigUhrzeitUndTitel() {
        val liste = listOf(
            e("c", heute.plusDays(1)),
            e("b", uhr = LocalTime.of(9, 0)),
            e("z"),
            e("a", uhr = LocalTime.of(8, 0)),
            e("m"),
        )
        assertEquals(listOf("m", "z", "a", "b", "c"), ZeitLogik.sortieren(liste).map { it.titel })
    }

    @Test
    fun erledigteNachOffenen() {
        val liste = listOf(e("a", erledigt = true), e("b"))
        assertEquals(listOf("b", "a"), ZeitLogik.sortieren(liste).map { it.titel })
    }

    @Test
    fun zeitraumMitBeidenGrenzen() {
        val liste = listOf(e("vor", heute.minusDays(1)), e("von"), e("bis", heute.plusDays(6)), e("nach", heute.plusDays(7)))
        assertEquals(listOf("von", "bis"), ZeitLogik.imZeitraum(liste, heute, heute.plusDays(6)).map { it.titel })
    }
}
