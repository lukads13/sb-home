package at.lukas.sbhome.todo

import android.content.Context
import at.lukas.sbhome.core.daten.AbgleichLogik
import at.lukas.sbhome.core.daten.Abgleicher
import at.lukas.sbhome.core.daten.Aenderung
import at.lukas.sbhome.core.daten.Gesendet
import at.lukas.sbhome.core.daten.Sitzung
import at.lukas.sbhome.core.daten.Teil
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/**
 * To-do beim gemeinsamen Abgleich. Gesendet wird aus der Warteschlange nur, was ein Handy geändert hat
 * (Feld für Feld). So gewinnt pro Feld die letzte Änderung, die beim Heimserver ankommt, und zwei Handys
 * überschreiben sich nicht gegenseitig ganze Aufgaben.
 */
class TodoAbgleicher(private val context: Context) : Abgleicher {
    private val speicher = TodoSpeicher.von(context)

    override val sammlungen = setOf(Sammlung.LISTEN, Sammlung.AUFGABEN, Sammlung.MEIN_TAG)

    override suspend fun holen(sitzung: Sitzung, wartend: Map<String, Set<String>>) {
        speicher.metaSetzen(TodoSpeicher.ICH, sitzung.besitzer)
        for (sammlung in listOf(Sammlung.LISTEN, Sammlung.AUFGABEN, Sammlung.MEIN_TAG)) {
            val server = sitzung.pb.alle(sitzung.token, sammlung, "*", ::teilLesen)
            val z = AbgleichLogik.zusammenfuehren(
                lokalIds = speicher.ids(sammlung),
                server = server,
                id = { (it["id"] as JsonPrimitive).content },
                wartend = wartend[sammlung].orEmpty(),
            )
            speicher.uebernehmen(sammlung, z.speichern.map(::ohneMeta), z.loeschen)
        }
        // Neue oder geänderte Erinnerungen vom anderen Handy planen
        runCatching { TodoErinnerung.planen(context) }
    }

    /** Am Server gelöscht (oder Id-Konflikt): Der Datensatz verschwindet auch am Handy. */
    override suspend fun abgelehnt(aenderung: Aenderung, ergebnis: Gesendet) {
        speicher.uebernehmen(aenderung.sammlung, emptyList(), listOf(aenderung.id))
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val META = setOf("collectionId", "collectionName", "expand")

        fun teilLesen(text: String): Teil<JsonObject> {
            val o = json.parseToJsonElement(text).jsonObject
            val items = o["items"]?.jsonArray?.map { it.jsonObject }.orEmpty().filter { it["id"] is JsonPrimitive }
            val seiten = (o["totalPages"] as? JsonPrimitive)?.intOrNull ?: 1
            return Teil(items, seiten)
        }

        fun ohneMeta(o: JsonObject): JsonObject = JsonObject(o.filterKeys { it !in META })
    }
}
