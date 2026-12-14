package at.lukas.sbhome.todo

import at.lukas.sbhome.todo.Wiederholung.WArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

class WiederholungTest {
    // Dienstag
    private val di = LocalDate.of(2026, 12, 15)

    @Test
    fun jedenDienstag() {
        val w = Wiederholung.vorlage(WArt.Woche, di)
        assertEquals("Jeden Dienstag", WiederholLogik.text(w))
        assertEquals(LocalDate.of(2026, 12, 22), WiederholLogik.naechster(w, di, di))
    }

    @Test
    fun alleZweiWochenAnZweiTagen() {
        val w = Wiederholung(WArt.Woche, abstand = 2, tage = setOf(DayOfWeek.MONDAY, DayOfWeek.THURSDAY))
        assertEquals("Alle 2 Wochen am Mo, Do", WiederholLogik.text(w))
        // Mo 14.12. -> Do 17.12. (gleiche Woche) -> Mo 28.12. (zwei Wochen weiter)
        val mo = LocalDate.of(2026, 12, 14)
        assertEquals(LocalDate.of(2026, 12, 17), WiederholLogik.schritt(w, mo))
        assertEquals(LocalDate.of(2026, 12, 28), WiederholLogik.schritt(w, LocalDate.of(2026, 12, 17)))
    }

    @Test
    fun monatsendeBleibtMonatsende() {
        val w = Wiederholung.vorlage(WArt.Monat, LocalDate.of(2027, 1, 31))
        assertEquals("Monatlich am 31.", WiederholLogik.text(w))
        val feb = WiederholLogik.naechster(w, LocalDate.of(2027, 1, 31), LocalDate.of(2027, 1, 31))
        assertEquals(LocalDate.of(2027, 2, 28), feb)
        assertEquals(LocalDate.of(2027, 3, 31), WiederholLogik.naechster(w, feb, feb))
    }

    @Test
    fun alleDreiTageAbErledigen() {
        val w = Wiederholung(WArt.Tag, abstand = 3, abErledigen = true)
        assertEquals("Alle 3 Tage nach dem Abhaken", WiederholLogik.text(w))
        // fällig Dienstag, abgehakt Freitag -> Montag
        val fr = LocalDate.of(2026, 12, 18)
        assertEquals(LocalDate.of(2026, 12, 21), WiederholLogik.naechster(w, di, fr))
    }

    @Test
    fun verspaetetNachPlanSpringtAufNaechstenTermin() {
        val w = Wiederholung.vorlage(WArt.Woche, di)
        // drei Wochen zu spät abgehakt (Do 7.1.2027): nächster Plan-Termin Di 12.1.
        assertEquals(LocalDate.of(2027, 1, 12), WiederholLogik.naechster(w, di, LocalDate.of(2027, 1, 7)))
        // ohne Datum zählt heute
        assertEquals(LocalDate.of(2026, 12, 16), WiederholLogik.naechster(Wiederholung(WArt.Tag), null, di))
    }

    @Test
    fun wochentags() {
        val w = Wiederholung.vorlage(WArt.Werktag, di)
        assertEquals("Wochentags", WiederholLogik.text(w))
        val fr = LocalDate.of(2026, 12, 18)
        assertEquals(LocalDate.of(2026, 12, 21), WiederholLogik.naechster(w, fr, fr))
    }

    @Test
    fun jsonHinUndZurueck() {
        val w = Wiederholung(WArt.Woche, abstand = 2, tage = setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY), abErledigen = false)
        assertEquals(w, Wiederholung.aus(w.json()))
        val m = Wiederholung(WArt.Monat, monatstag = 31, abErledigen = true)
        assertEquals(m, Wiederholung.aus(m.json()))
        assertNull(Wiederholung.aus(null))
        assertNull(Wiederholung.aus(kotlinx.serialization.json.JsonObject(emptyMap())))
    }

    @Test
    fun abhakenLegtKopieAnUndSetztSchritteZurueck() {
        val w = Wiederholung.vorlage(WArt.Woche, di)
        val a = Aufgabe(
            id = "orig", liste = "l", titel = "Müll", faellig = di, wiederholung = w.json(),
            schritte = listOf(Schritt("Restmüll", true), Schritt("Papier")), erstelltAm = Instant.EPOCH,
        )
        val jetzt = Instant.parse("2026-12-15T19:00:00Z")
        val r = WiederholLogik.abhaken(a, w, "kopie", jetzt, di)
        assertEquals("kopie", r.kopie.id)
        assertEquals("orig", r.kopie.kopieVon)
        assertTrue(r.kopie.erledigt)
        assertEquals(jetzt, r.kopie.erledigtAm)
        assertNull(r.kopie.wiederholung)
        assertEquals(di, r.kopie.faellig)
        assertFalse(r.naechste.erledigt)
        assertEquals(LocalDate.of(2026, 12, 22), r.naechste.faellig)
        assertTrue(r.naechste.schritte.none { it.erledigt })
        // zwei Handys haken offline ab: beide schicken denselben neuen Termin
        assertEquals(r.naechste.faellig, WiederholLogik.abhaken(a, w, "k2", jetzt, di).naechste.faellig)
    }

    @Test
    fun startTerminOhneDatum() {
        // Dienstag, Regel „jeden Donnerstag“ -> Do 17.12.; Regel „wochentags“ -> heute
        assertEquals(LocalDate.of(2026, 12, 17), WiederholLogik.startTermin(Wiederholung(WArt.Woche, tage = setOf(DayOfWeek.THURSDAY)), di))
        assertEquals(di, WiederholLogik.startTermin(Wiederholung.vorlage(WArt.Werktag, di), di))
        val sa = LocalDate.of(2026, 12, 19)
        assertEquals(LocalDate.of(2026, 12, 21), WiederholLogik.startTermin(Wiederholung.vorlage(WArt.Werktag, sa), sa))
    }
}
