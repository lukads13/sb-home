package at.lukas.sbhome.notizen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class SuchLogikTest {
    private val jetzt = Instant.parse("2026-12-23T12:00:00Z")
    private val labels = listOf(Label("l1", "ich", "Kleidung", false), Label("l2", "du", "Haushalt", true))
    private val alle = listOf(
        Notiz("a", titel = "Größen", text = "| Marke | Größe |\n|---|---|\n| **Boss** | 33/32 |", labels = listOf("l1", "fremd")),
        Notiz("b", titel = "Boss anrufen", geaendertAm = jetzt),
        Notiz("c", text = "Boss im Archiv", archiviertAm = jetzt),
        Notiz("d", titel = "Boss", geloeschtAm = jetzt),
        Notiz("e", titel = "Artikel", quelleUrl = "https://boss.example/x"),
    )

    private fun suche(frage: String) = SuchLogik.suchen(alle, labels, frage, jetzt)

    @Test
    fun findetAuchArchiviertesAberNichtsGeloeschtes() {
        val e = suche("boss")
        assertEquals(listOf("b", "a", "e"), e.aktuell.map { it.notiz.id })
        assertEquals(listOf("c"), e.archiv.map { it.notiz.id })
        assertNull(e.aktuell[0].fund)
        assertEquals("Boss, 33/32", e.aktuell[1].fund)
        assertEquals("Quelle: https://boss.example/x", e.aktuell[2].fund)
    }

    @Test
    fun alleWoerterMuessenVorkommen() {
        assertEquals(listOf("a"), suche("GRÖßEN kleid").aktuell.map { it.notiz.id })
        assertEquals("Label: Kleidung", suche("größen kleid").aktuell.single().fund)
        assertEquals(0, suche("boss mars").anzahl)
        assertEquals(0, suche("  ").anzahl)
    }

    @Test
    fun ausschnittRundUmDasWort() {
        val lang = "x".repeat(200) + " ziel " + "y".repeat(200)
        val a = SuchLogik.ausschnitt(lang, "ziel")
        assertTrue("ziel" in a && a.startsWith("… ") && a.endsWith(" …") && a.length < 110)
    }

    @Test
    fun labelsBehaltenFremdeIds() {
        val n = alle[0]
        assertEquals(listOf("fremd"), SuchLogik.umschalten(n, "l1").labels)
        assertEquals(listOf("l1", "fremd", "l2"), SuchLogik.umschalten(n, "l2").labels)
        assertEquals("l1", SuchLogik.mitName(labels, " kleidung ")?.id)
        assertEquals(listOf("l1"), SuchLogik.benutzt(labels, alle).map { it.id })
        assertEquals(listOf("Haushalt", "Kleidung"), SuchLogik.sortiert(labels).map { it.name })
    }
}
