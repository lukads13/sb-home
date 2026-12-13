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
}
