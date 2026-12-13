package at.lukas.sbhome.todo

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class TodoDatenTest {
    private fun obj(text: String) = Json.parseToJsonElement(text) as JsonObject

    @Test
    fun listeLesenMitVorgaben() {
        val l = TodoJson.liste(obj("""{"id":"l1","name":"","besitzer":"u1","geteilt":true}"""))!!
        assertEquals(Liste("l1", "Liste", "u1", true, 0), l)
        assertNull(TodoJson.liste(obj("""{"name":"ohne Id"}""")))
    }

    @Test
    fun aufgabeHinUndZurueck() {
        val a = Aufgabe(
            id = "a1", liste = "l1", titel = "Müll rausstellen", beschreibung = "Hof links",
            erledigt = true, erledigtAm = Instant.parse("2026-12-15T18:00:00Z"), faellig = LocalDate.of(2026, 12, 15),
            wichtig = true, zustaendig = "Juliane", schritte = listOf(Schritt("Restmüll", true), Schritt("Papier")),
            erstelltAm = Instant.parse("2026-12-02T08:00:00Z"),
        )
        val zurueck = TodoJson.aufgabe(TodoJson.mitId("a1", TodoJson.felder(a)))
        assertEquals(a, zurueck)
    }

    @Test
    fun aufgabeVomServerMitLeerenFeldern() {
        // So liefert PocketBase leere Text-, Datums- und JSON-Felder
        val a = TodoJson.aufgabe(
            obj("""{"id":"a2","liste":"l1","titel":"Brot","beschreibung":"","erledigt":false,"erledigt_am":"",
                "faellig":"","wichtig":false,"zustaendig":"","wiederholung":null,"schritte":null,"kopie_von":"",
                "erstellt_am":"2026-12-13T10:00:00Z","collectionName":"todo_aufgaben"}"""),
        )!!
        assertNull(a.faellig)
        assertNull(a.erledigtAm)
        assertNull(a.zustaendig)
        assertNull(a.wiederholung)
        assertNull(a.kopieVon)
        assertTrue(a.schritte.isEmpty())
    }

    @Test
    fun faelligAuchAlsPocketBaseDatum() {
        val a = TodoJson.aufgabe(obj("""{"id":"a3","liste":"l1","faellig":"2026-12-24 00:00:00.000Z"}"""))!!
        assertEquals(LocalDate.of(2026, 12, 24), a.faellig)
    }

    @Test
    fun unterschiedNurGeaenderteFelder() {
        val jetzt = Instant.parse("2026-12-15T18:00:00Z")
        val alt = Aufgabe(id = "a1", liste = "l1", titel = "Müll", erstelltAm = jetzt)
        val neu = TodoLogik.abhaken(alt, true, jetzt)
        val diff = TodoJson.unterschied(TodoJson.mitId("a1", TodoJson.felder(alt)), TodoJson.felder(neu))
        assertEquals(setOf("erledigt", "erledigt_am"), diff.keys)
        assertEquals(JsonPrimitive(true), diff["erledigt"])
    }

    @Test
    fun unterschiedBehandeltFehlendWieNull() {
        val alt = obj("""{"id":"a1","titel":"x"}""")
        val neu = obj("""{"titel":"x","wiederholung":null}""")
        assertTrue(TodoJson.unterschied(alt, neu).isEmpty())
    }

    @Test
    fun zusammenfuehrenBehaeltServerfelder() {
        val alt = obj("""{"id":"a1","titel":"x","neuesFeld":1}""")
        val m = JsonMerge.ueber(alt, obj("""{"titel":"y"}"""))
        assertEquals(JsonPrimitive("y"), m["titel"])
        assertEquals(JsonPrimitive(1), m["neuesFeld"])
        assertFalse(m.isEmpty())
    }
}
