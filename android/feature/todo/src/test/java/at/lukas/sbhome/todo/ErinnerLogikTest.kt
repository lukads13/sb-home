package at.lukas.sbhome.todo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class ErinnerLogikTest {
    // Freitag, 18.12.2026
    private val fr = LocalDate.of(2026, 12, 18)
    private val wien = ZoneId.of("Europe/Vienna")

    @Test
    fun optionenWieImMockup() {
        val o = ErinnerLogik.optionen(fr.atTime(10, 0), LocalDate.of(2026, 12, 22))
        assertEquals(listOf("Später heute", "Morgen", "1 Tag vorher", "1 Woche vorher", "Datum und Uhrzeit wählen"), o.map { it.text })
        assertEquals(fr.atTime(18, 0), o[0].zeit)
        assertEquals("Heute, 18:00", o[0].hinweis)
        assertEquals("Morgen, 9:00", o[1].hinweis)
        assertEquals("Mo., 21.12., 9:00", o[2].hinweis)
        assertFalse(o[3].geht)
        assertEquals("schon vorbei", o[3].hinweis)
        assertTrue(o[4].geht)
        assertNull(o[4].zeit)
    }

    @Test
    fun ohneDatumGehtVorherNicht() {
        val o = ErinnerLogik.optionen(fr.atTime(10, 0), null)
        assertFalse(o[2].geht)
        assertEquals("erst mit Fälligkeitsdatum", o[2].hinweis)
    }

    @Test
    fun spaeterHeuteAmAbend() {
        assertEquals(fr.atTime(18, 0), ErinnerLogik.spaeterHeute(fr.atTime(16, 59)))
        assertEquals(fr.atTime(19, 0), ErinnerLogik.spaeterHeute(fr.atTime(17, 10)))
        assertEquals(fr.atTime(23, 0), ErinnerLogik.spaeterHeute(fr.atTime(21, 59)))
        assertNull(ErinnerLogik.spaeterHeute(fr.atTime(22, 10)))
    }

    @Test
    fun werWirdErinnert() {
        val eigen = Liste("l1", "Arbeit", "u1", false)
        val geteilt = Liste("l2", "Haushalt", "u1", true)
        val a = Aufgabe(id = "a", liste = "l2", titel = "Müll", erstelltAm = Instant.EPOCH)
        assertTrue(ErinnerLogik.fuerMich(a.copy(liste = "l1"), eigen, "Lukas"))
        assertTrue(ErinnerLogik.fuerMich(a, geteilt, "Lukas"))
        assertTrue(ErinnerLogik.fuerMich(a, geteilt, "Juliane"))
        assertTrue(ErinnerLogik.fuerMich(a.copy(zustaendig = "Juliane"), geteilt, "Juliane"))
        assertFalse(ErinnerLogik.fuerMich(a.copy(zustaendig = "Juliane"), geteilt, "Lukas"))
        assertFalse(ErinnerLogik.fuerMich(a, null, "Lukas"))
    }

    @Test
    fun planenUndAbgleichen() {
        val jetzt = Instant.parse("2026-12-18T10:00:00Z")
        val spaeter = Instant.parse("2026-12-18T17:00:00Z")
        val listen = listOf(Liste("l", "Haushalt", "u", true))
        val aufgaben = listOf(
            Aufgabe(id = "a", liste = "l", titel = "a", erinnerung = spaeter, erstelltAm = Instant.EPOCH),
            Aufgabe(id = "b", liste = "l", titel = "b", erinnerung = Instant.parse("2026-12-18T09:00:00Z"), erstelltAm = Instant.EPOCH),
            Aufgabe(id = "c", liste = "l", titel = "c", erinnerung = spaeter, erledigt = true, erstelltAm = Instant.EPOCH),
            Aufgabe(id = "d", liste = "l", titel = "d", erinnerung = spaeter, zustaendig = "Juliane", erstelltAm = Instant.EPOCH),
        )
        val soll = ErinnerLogik.zuPlanen(aufgaben, listen, "Lukas", jetzt)
        assertEquals(mapOf("a" to spaeter), soll)
        val plan = ErinnerLogik.abgleichen(mapOf("a" to spaeter, "x" to spaeter), soll)
        assertEquals(emptyMap<String, Instant>(), plan.neu)
        assertEquals(setOf("x"), plan.weg)
        assertEquals(soll, ErinnerLogik.abgleichen(emptyMap(), soll).neu)
    }

    @Test
    fun erinnerungRuecktMitWiederholung() {
        val di = LocalDate.of(2026, 12, 22)
        val w = Wiederholung.vorlage(Wiederholung.WArt.Woche, di)
        // 1 Tag vorher um 9:00 Wiener Zeit
        val erinnerung = LocalDateTime.of(2026, 12, 21, 9, 0).atZone(wien).toInstant()
        val a = Aufgabe(id = "m", liste = "l", titel = "Müll", faellig = di, wiederholung = w.json(), erinnerung = erinnerung, erstelltAm = Instant.EPOCH)
        val r = WiederholLogik.abhaken(a, w, "k", Instant.parse("2026-12-22T18:00:00Z"), di, wien)
        assertEquals(LocalDate.of(2026, 12, 29), r.naechste.faellig)
        assertEquals(LocalDateTime.of(2026, 12, 28, 9, 0).atZone(wien).toInstant(), r.naechste.erinnerung)
        assertNull(r.kopie.erinnerung)
    }

    @Test
    fun erinnerungImJson() {
        val a = Aufgabe(id = "a", liste = "l", titel = "t", erinnerung = Instant.parse("2026-12-18T17:00:00Z"), erstelltAm = Instant.EPOCH)
        assertEquals(a, TodoJson.aufgabe(TodoJson.mitId("a", TodoJson.felder(a))))
        val ohne = a.copy(erinnerung = null)
        assertEquals(ohne, TodoJson.aufgabe(TodoJson.mitId("a", TodoJson.felder(ohne))))
    }
}
