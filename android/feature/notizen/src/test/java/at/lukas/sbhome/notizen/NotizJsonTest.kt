package at.lukas.sbhome.notizen

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class NotizJsonTest {
    private val voll = Notiz(
        id = "abc", besitzer = "ich", titel = "Maße", text = "- [ ] Schuhe", geteilt = true, angeheftet = true, nachschlagen = true,
        archiviertAm = Instant.parse("2026-12-01T10:00:00Z"), merkerBis = Instant.parse("2026-12-30T10:00:00Z"),
        erstelltAm = Instant.parse("2026-11-01T10:00:00Z"), geaendertAm = Instant.parse("2026-12-02T10:00:00Z"),
        labels = listOf("l1", "l2"), quelleTitel = "Seite", quelleUrl = "https://a.at",
    )

    @Test
    fun hinUndZurueck() = assertEquals(voll, NotizJson.notiz(NotizJson.mitId("abc", NotizJson.felder(voll))))

    @Test
    fun liestDatensatzVomHeimserver() {
        val o = Json.parseToJsonElement(
            """{"id":"x","collectionName":"notizen","besitzer":"du","titel":"","text":"Hallo","geteilt":true,"archiviert_am":"","labels":null,"fassung":3}""",
        ) as JsonObject
        val n = NotizJson.notiz(o)!!
        assertEquals(3, n.fassung)
        assertEquals(null, n.archiviertAm)
        assertEquals(emptyList<String>(), n.labels)
        // Leere Felder, die der Server anders schreibt, sind keine Änderung
        assertEquals(setOf("erstellt_am", "geaendert_am", "angeheftet", "nachschlagen"), NotizJson.unterschied(o, NotizJson.felder(n)).keys)
    }

    @Test
    fun nurTextaenderungenSchickenDieBasisMit() {
        val alt = NotizJson.felder(voll)
        val fest = NotizJson.unterschied(alt, NotizJson.felder(voll.copy(angeheftet = false)))
        assertEquals(setOf("angeheftet"), NotizJson.zuSenden(fest, 4, "g").keys)
        val text = NotizJson.unterschied(alt, NotizJson.felder(voll.copy(text = "neu")))
        assertEquals(setOf("text", "basis", "geraet"), NotizJson.zuSenden(text, 4, "g").keys)
    }

    @Test
    fun zuLangesWirdGekuerzt() {
        val f = NotizJson.felder(Notiz("a", titel = "x".repeat(999), quelleTitel = "y".repeat(999), quelleUrl = "https://" + "z".repeat(5000)))
        val n = NotizJson.notiz(NotizJson.mitId("a", f))!!
        assertEquals(300, n.titel.length)
        assertEquals(500, n.quelleTitel.length)
        assertTrue(n.quelleUrl.isEmpty())
    }
}
