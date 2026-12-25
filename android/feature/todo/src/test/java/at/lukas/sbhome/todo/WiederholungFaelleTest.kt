package at.lukas.sbhome.todo

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

/** Dieselben Fälle prüft die Web-App (web/home/test/wiederholung.test.mjs). So rechnen beide gleich. */
class WiederholungFaelleTest {
    private val faelle: JsonObject =
        Json.parseToJsonElement(javaClass.getResource("/faelle/wiederholung.json")!!.readText()).jsonObject

    private fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.tag(name: String): LocalDate? = text(name)?.let(LocalDate::parse)

    @Test
    fun naechsterTerminUndText() {
        for (f in faelle["naechster"]!!.jsonArray.map { it.jsonObject }) {
            val w = Wiederholung.aus(f["regel"]!!.jsonObject)!!
            assertEquals(f.text("name"), f.tag("erwartet"), WiederholLogik.naechster(w, f.tag("faellig"), f.tag("heute")!!))
            assertEquals(f.text("name"), f.text("text"), WiederholLogik.text(w))
        }
    }

    @Test
    fun ersterTermin() {
        for (f in faelle["start"]!!.jsonArray.map { it.jsonObject }) {
            val w = Wiederholung.aus(f["regel"]!!.jsonObject)!!
            assertEquals(f.text("name"), f.tag("erwartet"), WiederholLogik.startTermin(w, f.tag("heute")!!))
        }
    }

    @Test
    fun ungueltigeRegelnZaehlenNicht() {
        for (f in faelle["ungueltig"]!!.jsonArray) assertNull(Wiederholung.aus(f.jsonObject))
    }
}
