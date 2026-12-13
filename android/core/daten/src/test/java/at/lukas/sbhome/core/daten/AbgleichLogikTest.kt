package at.lukas.sbhome.core.daten

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AbgleichLogikTest {
    private fun felder(vararg p: Pair<String, String>) = JsonObject(p.associate { it.first to JsonPrimitive(it.second) })

    @Test
    fun neueIdWiePocketBase() {
        val id = AbgleichLogik.neueId(Random(1))
        assertEquals(15, id.length)
        assertTrue(id.all { it in 'a'..'z' || it in '0'..'9' })
    }

    @Test
    fun ersteAenderungBleibtWieSie() {
        val f = felder("titel" to "A")
        assertEquals(Art.Anlegen to f, AbgleichLogik.zusammenfassen(null, Art.Anlegen, f))
    }

    @Test
    fun aendernNachAnlegenBleibtAnlegenMitAllenFeldern() {
        val r = AbgleichLogik.zusammenfassen(Art.Anlegen to felder("titel" to "A", "status" to "Neu"), Art.Aendern, felder("status" to "Gelesen"))
        assertEquals(Art.Anlegen to felder("titel" to "A", "status" to "Gelesen"), r)
    }

    @Test
    fun loeschenNachAnlegenSendetNichts() {
        assertNull(AbgleichLogik.zusammenfassen(Art.Anlegen to felder("titel" to "A"), Art.Loeschen, felder()))
    }

    @Test
    fun loeschenNachAendernWirdLoeschen() {
        assertEquals(Art.Loeschen to felder(), AbgleichLogik.zusammenfassen(Art.Aendern to felder("a" to "1"), Art.Loeschen, felder()))
    }

    @Test
    fun aendernNachAendernVereint() {
        val r = AbgleichLogik.zusammenfassen(Art.Aendern to felder("a" to "1", "b" to "1"), Art.Aendern, felder("b" to "2"))
        assertEquals(Art.Aendern to felder("a" to "1", "b" to "2"), r)
    }

    @Test
    fun anlegenSchicktEigeneIdMit() {
        val a = Aenderung(1, "lese_eintraege", "abc", Art.Anlegen, felder("titel" to "A"), 0)
        assertEquals(felder("titel" to "A", "id" to "abc"), AbgleichLogik.mitId(a))
    }

    @Test
    fun wartendeGewinnenUndFehlendeFallenWeg() {
        val server = listOf("a", "b", "c")
        val z = AbgleichLogik.zusammenfuehren(listOf("a", "b", "x", "y"), server, { it }, wartend = setOf("b", "y"))
        assertEquals(listOf("a", "c"), z.speichern)
        assertEquals(listOf("x"), z.loeschen)
    }
}
