package at.lukas.sbhome.todo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SuchLogikTest {
    private val haushalt = Liste("h", "Haushalt", "ich", geteilt = true, reihenfolge = 1)
    private val aufgabenListe = Liste("a", "Aufgaben", "ich", geteilt = false, reihenfolge = 0)
    private val einkauf = Liste("e", "Einkauf", "ich", geteilt = false, reihenfolge = 2)
    private val listen = listOf(haushalt, einkauf, aufgabenListe)

    private var n = 0
    private fun a(liste: String, titel: String, schritte: List<String> = emptyList(), text: String = "", erledigt: Boolean = false) =
        Aufgabe(id = "t${n++}", liste = liste, titel = titel, beschreibung = text, erledigt = erledigt,
            schritte = schritte.map { Schritt(it) }, erstelltAm = Instant.parse("2026-12-01T10:00:00Z").plusSeconds(n * 60L))

    private val alle = listOf(
        a("h", "Fahrradreifen flicken", listOf("Flickzeug kaufen")),
        a("a", "Auto zum Service", listOf("Winterreifen wechseln lassen", "Pickerl")),
        a("e", "Schlauch 28 Zoll", text = "Für den Reifen hinten, Ventil Presta", erledigt = true),
        a("h", "Müll rausstellen", listOf("Restmüll", "Papier")),
        a("e", "Milch"),
    )

    @Test
    fun findetInTitelSchrittUndBeschreibungGruppiertNachListe() {
        val g = SuchLogik.suchen(alle, listen, "  REIFEN ", mitErledigten = false)
        // eigene Listen zuerst, dann geteilte; erledigte fehlen
        assertEquals(listOf("Aufgaben", "Haushalt"), g.map { it.liste.name })
        assertEquals("Schritt: Winterreifen wechseln lassen", g[0].treffer.single().fund)
        assertNull(g[1].treffer.single().fund)
        assertEquals("2 Treffer in 2 Listen", SuchLogik.zusammenfassung(g))
    }

    @Test
    fun erledigteNurWennZugeschaltet() {
        val g = SuchLogik.suchen(alle, listen, "reifen", mitErledigten = true)
        assertEquals(listOf("Aufgaben", "Einkauf", "Haushalt"), g.map { it.liste.name })
        val einkauf = g[1].treffer.single()
        assertTrue(einkauf.aufgabe.erledigt)
        assertEquals("Beschreibung: Für den Reifen hinten, Ventil Presta", einkauf.fund)
    }

    @Test
    fun alleWoerterMuessenVorkommen() {
        assertEquals(1, SuchLogik.anzahl(SuchLogik.suchen(alle, listen, "müll papier", false)))
        assertEquals(0, SuchLogik.anzahl(SuchLogik.suchen(alle, listen, "müll milch", false)))
        // Wort im Titel, zweites nur im Schritt: Fund zeigt den Schritt
        assertEquals("Schritt: Papier", SuchLogik.suchen(alle, listen, "müll papier", false).single().treffer.single().fund)
    }

    @Test
    fun leereFrageGibtNichts() {
        assertEquals(emptyList<Any>(), SuchLogik.suchen(alle, listen, "   ", true))
        assertEquals("1 Treffer in 1 Liste", SuchLogik.zusammenfassung(SuchLogik.suchen(alle, listen, "milch", false)))
    }

    @Test
    fun ausschnittKuerztLangeBeschreibung() {
        val text = "Anfang " + "x".repeat(100) + " Ventil Presta " + "y".repeat(100)
        val s = SuchLogik.ausschnitt(text, "ventil")
        assertTrue(s.startsWith("… ") && s.endsWith(" …"))
        assertTrue("Ventil" in s)
        assertEquals("kurz und\nknapp".replace("\n", " "), SuchLogik.ausschnitt("kurz und\nknapp", "knapp"))
    }
}
