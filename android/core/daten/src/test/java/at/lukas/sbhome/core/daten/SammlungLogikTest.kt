package at.lukas.sbhome.core.daten

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SammlungLogikTest {
    private val s = Sammlung("1", "Raclette", "raclette", aus = listOf("todo/a"))

    @Test
    fun dieselbeFrageIstDieselbeSammlung() {
        assertEquals(s, SammlungLogik.vorhanden(listOf(s), " RACLETTE "))
        assertNull(SammlungLogik.vorhanden(listOf(s), "racl"))
        assertEquals("Kekse backen", SammlungLogik.name(" kekse backen"))
    }

    @Test
    fun schicktNurWasSichAendert() {
        assertEquals(setOf("geteilt"), SammlungLogik.unterschied(s, s.copy(geteilt = true)).keys)
        assertEquals(setOf("aus"), SammlungLogik.unterschied(s, s.copy(aus = emptyList())).keys)
        assertEquals(emptySet<String>(), SammlungLogik.unterschied(s, s).keys)
    }

    @Test
    fun liestVomHeimserverUndErkenntFremde() {
        val teil = SammlungLogik.teilLesen("""{"totalPages":1,"items":[{"id":"1","name":"Raclette","frage":"raclette","geteilt":false,"aus":["todo/a"],"angelegt":"","besitzer":"ich"},{"id":"2","name":"B","frage":"b","geteilt":true,"aus":null,"angelegt":"","besitzer":"du"}]}""", "ich")
        assertEquals(s, teil.items[0])
        assertEquals(true, teil.items[1].fremd)
        assertEquals(emptyList<String>(), teil.items[1].aus)
    }
}
