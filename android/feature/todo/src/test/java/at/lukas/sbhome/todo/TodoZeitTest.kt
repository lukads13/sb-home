package at.lukas.sbhome.todo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class TodoZeitTest {
    private val heute = LocalDate.of(2026, 12, 20)
    private fun a(id: String, faellig: LocalDate?, erledigt: Boolean = false, liste: String = "l") =
        Aufgabe(id = id, liste = liste, titel = "Aufgabe $id", faellig = faellig, erledigt = erledigt,
            erstelltAm = Instant.parse("2026-12-01T10:00:00Z"))

    @Test
    fun nurMitDatumImZeitraum() {
        val aufgaben = listOf(a("ohne", null), a("vorher", heute.minusDays(1)), a("heute", heute), a("erledigt", heute.plusDays(6), erledigt = true), a("danach", heute.plusDays(7)))
        val e = TodoZeit.eintraege(aufgaben, heute, heute.plusDays(6), 0xFF0E7C74)
        assertEquals(listOf("heute", "erledigt"), e.map { it.id })
        assertEquals(listOf(false, true), e.map { it.erledigt })
        assertEquals("aufgabe/heute", e[0].ziel)
        assertEquals("todo", e[0].modul)
        assertEquals(0xFF0E7C74, e[0].farbe)
    }

    @Test
    fun zielLesen() {
        assertEquals("abc", TodoZeit.aufgabeAusZiel("aufgabe/abc"))
        assertEquals("abc", TodoZeit.aufgabeAusZiel("aufgabe:abc"))
        assertNull(TodoZeit.aufgabeAusZiel("mein_tag"))
        assertNull(TodoZeit.aufgabeAusZiel("aufgabe/"))
        assertNull(TodoZeit.aufgabeAusZiel(null))
    }

    @Test
    fun heuteZeilenMeinTagSonstVorschlaege() {
        val listen = listOf(Liste("l", "Haushalt", "ich", geteilt = true))
        val aufgaben = listOf(a("x", heute.minusDays(2)), a("y", null), a("z", heute))
        val zeit = Instant.parse("2026-12-20T07:00:00Z")
        val mt = listOf(MeinTagEintrag("e", "y", heute, zeit))
        val mitMeinTag = SammelLogik.heuteZeilen(mt, aufgaben, listen, heute, "Lukas")
        assertEquals(listOf("y"), mitMeinTag.map { it.aufgabe.id })
        assertEquals("Haushalt", mitMeinTag[0].unter)

        val leer = SammelLogik.heuteZeilen(emptyList(), aufgaben, listen, heute, "Lukas")
        assertEquals(listOf("x", "z"), leer.map { it.aufgabe.id })
        assertEquals("Überfällig · Haushalt", leer[0].unter)
        assertEquals("Heute fällig · Haushalt", leer[1].unter)
    }
}
