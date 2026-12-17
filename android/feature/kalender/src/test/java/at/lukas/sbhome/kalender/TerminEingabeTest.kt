package at.lukas.sbhome.kalender

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class TerminEingabeTest {
    private val zone = ZoneId.of("Europe/Vienna")
    private val tag = LocalDate.of(2026, 12, 17)

    @Test
    fun neuerTerminHeuteZurNaechstenStunde() {
        val jetzt = ZonedDateTime.of(tag, LocalTime.of(14, 20), zone)
        val e = TerminEingabe.neu(tag, jetzt, 3)
        assertEquals(LocalDateTime.of(2026, 12, 17, 15, 0), e.beginn)
        assertEquals(LocalDateTime.of(2026, 12, 17, 16, 0), e.ende)
        assertEquals(LocalDateTime.of(2026, 12, 20, 9, 0), TerminEingabe.neu(tag.plusDays(3), jetzt, 3).beginn)
    }

    @Test
    fun fehler() {
        val e = TerminEingabe(titel = "Markt", beginn = tag.atTime(18, 0), ende = tag.atTime(19, 0), kalenderId = 1)
        assertNull(e.fehler())
        assertEquals("Bitte einen Titel eingeben.", e.copy(titel = " ").fehler())
        assertEquals("Bitte einen Kalender wählen.", e.copy(kalenderId = null).fehler())
        assertEquals("Das Ende muss nach dem Beginn liegen.", e.copy(ende = e.beginn).fehler())
        assertNull(e.mitGanztags(true).fehler())
    }

    @Test
    fun ganztaegigInUtc() {
        val e = TerminEingabe(titel = "Urlaub", ganztags = true, beginn = tag.atStartOfDay(), ende = tag.plusDays(2).atStartOfDay(), kalenderId = 1)
        val (von, bis, tz) = e.fuerSpeicher(zone)
        assertEquals("UTC", tz)
        assertEquals(1797465600000L, von) // 17.12.2026 00:00 UTC
        assertEquals(von + 3 * 86_400_000L, bis)
    }

    @Test
    fun beginnVerschiebtEnde() {
        val e = TerminEingabe(beginn = tag.atTime(18, 0), ende = tag.atTime(19, 30))
        assertEquals(tag.atTime(21, 30), e.mitBeginn(tag.atTime(20, 0)).ende)
    }

    @Test
    fun ausDetailsUndZurueck() {
        val t = Termin(5, "Urlaub", tag.atStartOfDay(zone), tag.plusDays(3).atStartOfDay(zone), true, "Lukas", 2, null, "Kärnten")
        val e = TerminEingabe.aus(TerminDetails(t, "", false, listOf(1440), true))
        assertEquals(tag.plusDays(2), e.ende.toLocalDate())
        assertEquals(1440, e.erinnerung)
        assertEquals(2L, e.kalenderId)
    }

    @Test
    fun vorschlagHauptkalender() {
        val k = listOf(
            KalenderInfo(1, "Feiertage", "a@x", 0, false),
            KalenderInfo(2, "Gemeinsam", "a@x", 0, true),
            KalenderInfo(3, "a@x", "a@x", 0, true),
        )
        assertEquals(3L, TerminEingabe.vorschlag(k))
        assertEquals(2L, TerminEingabe.vorschlag(k.take(2)))
        assertNull(TerminEingabe.vorschlag(k.take(1)))
    }
}
