package at.lukas.sbhome.kalender

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SuchLogikTest {
    private val heute = LocalDate.of(2026, 12, 25)
    private fun t(id: Long, tag: LocalDate, titel: String = "Turnen", ganztags: Boolean = false) = tag.atTime(18, 0).atZone(ZoneId.of("Europe/Vienna")).let {
        Termin(id, titel, it, it.plusHours(1), ganztags, "Familie", 1, null, "Turnsaal")
    }

    @Test
    fun wiederkehrendesNurEinmalUndKommendesZuerst() {
        val alle = listOf(t(1, heute.minusDays(7)), t(1, heute.plusDays(7)), t(1, heute.plusDays(14)), t(2, heute.minusDays(3)), t(2, heute.minusDays(30)), t(3, heute))
        assertEquals(listOf(3L to heute, 1L to heute.plusDays(7), 2L to heute.minusDays(3)), SuchLogik.jeTermin(alle, heute).map { it.id to it.beginn.toLocalDate() })
    }

    @Test
    fun suchtInTitelUndOrt() {
        val alle = listOf(TerminFund("a", t(1, heute)), TerminFund("b", t(2, heute, "Zahnarzt")))
        assertEquals(listOf("a"), SuchLogik.suchen(alle, "turnsaal turnen").map { it.schluessel })
        assertEquals(emptyList<TerminFund>(), SuchLogik.suchen(alle, " "))
        assertEquals("Heute, 18:00", SuchLogik.wann(t(1, heute), heute))
        assertEquals("Freitag, 1. Jänner 2027", SuchLogik.wann(t(1, LocalDate.of(2027, 1, 1), ganztags = true), heute))
    }
}
