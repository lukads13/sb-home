package at.lukas.sbhome.todo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class TodoLogikTest {
    private val heute = LocalDate.of(2026, 12, 15)
    private val t0 = Instant.parse("2026-12-01T08:00:00Z")
    private fun a(id: String, faellig: LocalDate? = null, erledigt: Boolean = false, minuten: Long = 0, am: Long? = null) =
        Aufgabe(
            id = id, liste = "l1", titel = id, faellig = faellig, erledigt = erledigt,
            erledigtAm = am?.let { t0.plusSeconds(it) }, erstelltAm = t0.plusSeconds(minuten * 60),
        )

    @Test
    fun uebersichtTrenntUndSortiert() {
        val u = TodoLogik.uebersicht(
            listOf(
                Liste("1", "Haushalt", "u1", true, 1),
                Liste("2", "Arbeit", "u1", false, 2),
                Liste("3", "Aufgaben", "u1", false, 0),
                Liste("4", "Einkauf", "u2", true, 0),
            ),
        )
        assertEquals(listOf("3", "2"), u.meine.map { it.id })
        assertEquals(listOf("4", "1"), u.geteilt.map { it.id })
    }

    @Test
    fun offenMitDatumZuerstDannNachAnlegen() {
        val liste = listOf(
            a("ohne1", minuten = 1),
            a("morgen", heute.plusDays(1)),
            a("fertig", erledigt = true),
            a("alt", heute.minusDays(2)),
            a("ohne0", minuten = 0),
            a("andere").copy(liste = "l2"),
        )
        assertEquals(listOf("alt", "morgen", "ohne0", "ohne1"), TodoLogik.offen(liste, "l1").map { it.id })
        assertEquals(4, TodoLogik.anzahlOffen(liste, "l1"))
    }

    @Test
    fun erledigtZuletztOben() {
        val liste = listOf(a("x", erledigt = true, am = 10), a("y", erledigt = true, am = 50), a("z"))
        assertEquals(listOf("y", "x"), TodoLogik.erledigt(liste, "l1").map { it.id })
    }

    @Test
    fun abhakenUndWiederOeffnen() {
        val jetzt = Instant.parse("2026-12-15T18:00:00Z")
        val fertig = TodoLogik.abhaken(a("x"), true, jetzt)
        assertTrue(fertig.erledigt)
        assertEquals(jetzt, fertig.erledigtAm)
        val offen = TodoLogik.abhaken(fertig, false, jetzt)
        assertFalse(offen.erledigt)
        assertNull(offen.erledigtAm)
    }

    @Test
    fun reihenfolgeUndTeilen() {
        assertEquals(0, TodoLogik.naechsteReihenfolge(emptyList()))
        assertEquals(4, TodoLogik.naechsteReihenfolge(listOf(Liste("1", "a", "u", false, 3))))
        assertTrue(TodoLogik.darfTeilenAendern(Liste("1", "a", "u1", true), "u1"))
        assertFalse(TodoLogik.darfTeilenAendern(Liste("1", "a", "u1", true), "u2"))
        assertTrue(TodoLogik.darfTeilenAendern(Liste("1", "a", "", true), null))
    }

    @Test
    fun faelligText() {
        assertEquals("Heute", TodoLogik.faelligText(heute, heute))
        assertEquals("Morgen", TodoLogik.faelligText(heute.plusDays(1), heute))
        assertEquals("Gestern", TodoLogik.faelligText(heute.minusDays(1), heute))
        assertEquals("Seit 3 Tagen", TodoLogik.faelligText(heute.minusDays(3), heute))
        assertEquals("Sa., 19.12.", TodoLogik.faelligText(heute.plusDays(4), heute))
    }

    @Test
    fun schritte() {
        var x = TodoLogik.schrittDazu(a("x"), "  Restmüll ")
        x = TodoLogik.schrittDazu(x, "   ")
        x = TodoLogik.schrittDazu(x, "Papier")
        assertEquals(listOf("Restmüll", "Papier"), x.schritte.map { it.text })
        assertEquals("0 von 2", TodoLogik.schrittStand(x.schritte))
        x = TodoLogik.schrittUmschalten(x, 1)
        assertEquals("1 von 2", TodoLogik.schrittStand(x.schritte))
        assertTrue(x.schritte[1].erledigt)
        x = TodoLogik.schrittWeg(x, 0)
        assertEquals(listOf(Schritt("Papier", true)), x.schritte)
        assertEquals("", TodoLogik.schrittStand(emptyList()))
    }

    @Test
    fun schnellwahlUndLangtext() {
        // heute ist Dienstag, 15.12.2026
        val w = TodoLogik.schnellwahl(heute)
        assertEquals(listOf(heute, heute.plusDays(1), LocalDate.of(2026, 12, 21)), w.map { it.datum })
        // Am Sonntag ist „nächste Woche“ der Montag danach
        assertEquals(LocalDate.of(2026, 12, 21), TodoLogik.schnellwahl(LocalDate.of(2026, 12, 20))[2].datum)
        assertEquals("Heute, Di., 15.12.", TodoLogik.faelligLang(heute, heute))
        assertEquals("Sa., 19.12.", TodoLogik.faelligLang(heute.plusDays(4), heute))
        assertEquals("Seit 3 Tagen, Sa., 12.12.", TodoLogik.faelligLang(heute.minusDays(3), heute))
    }

    @Test
    fun erstelltText() {
        val wien = java.time.ZoneId.of("Europe/Vienna")
        assertEquals("Erstellt am 2. Dezember", TodoLogik.erstelltText(Instant.parse("2026-12-02T10:00:00Z"), wien, heute))
        // kurz vor Mitternacht UTC ist in Wien schon der nächste Tag, und ein anderes Jahr zeigt das Jahr
        assertEquals("Erstellt am 1. Januar 2025", TodoLogik.erstelltText(Instant.parse("2024-12-31T23:30:00Z"), wien, heute))
        assertNull(TodoLogik.erstelltText(Instant.EPOCH, wien, heute))
    }
}
