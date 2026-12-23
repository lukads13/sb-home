package at.lukas.sbhome.notizen

import android.content.Context
import at.lukas.sbhome.core.daten.AbgleichLogik
import at.lukas.sbhome.core.daten.Abgleicher
import at.lukas.sbhome.core.daten.Aenderung
import at.lukas.sbhome.core.daten.Gesendet
import at.lukas.sbhome.core.daten.Sitzung
import at.lukas.sbhome.core.daten.Teil
import at.lukas.sbhome.core.daten.Warteschlange
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/**
 * Notizen beim gemeinsamen Abgleich. Haben beide dieselbe Notiz geändert, hebt der Hook am Pi die
 * ältere Fassung als eigene Notiz auf (server/pocketbase/pb_hooks/notizen.pb.js).
 */
class NotizAbgleicher(private val context: Context) : Abgleicher {
    private val speicher = NotizSpeicher.von(context)

    override val sammlungen = setOf(Sammlung.LABELS, Sammlung.NOTIZEN)

    override suspend fun holen(sitzung: Sitzung, wartend: Map<String, Set<String>>) {
        speicher.metaSetzen(NotizSpeicher.ICH, sitzung.besitzer)
        for (sammlung in sammlungen) {
            val marke = speicher.marke()
            val server = sitzung.pb.alle(sitzung.token, sammlung, "*", ::teilLesen)
            // Noch einmal nachsehen: Während des Holens kann etwas dazugekommen sein.
            val wartet = wartend[sammlung].orEmpty() + Warteschlange.von(context).wartend(sammlung)
            val z = AbgleichLogik.zusammenfuehren(
                lokalIds = speicher.ids(sammlung),
                server = server,
                id = { (it["id"] as JsonPrimitive).content },
                wartend = wartet,
            )
            speicher.vomServer(sammlung, z.speichern.map(::ohneMeta), z.loeschen, marke)
        }
    }

    /**
     * Am Heimserver gibt es die Notiz nicht mehr, oder sie wird nicht mehr geteilt. Hat dieses Handy
     * inzwischen am Text geschrieben, bleibt der Text als eigene Notiz erhalten.
     */
    override suspend fun abgelehnt(aenderung: Aenderung, ergebnis: Gesendet) {
        val id = aenderung.id
        val notiz = speicher.roh(aenderung.sammlung, id)?.takeIf { aenderung.sammlung == Sammlung.NOTIZEN }?.let(NotizJson::notiz)
        if (notiz != null && NotizLogik.aufheben(notiz, "text" in aenderung.felder)) {
            NotizAenderungen(context).anlegen(NotizLogik.andereFassung(notiz, AbgleichLogik.neueId()))
        }
        speicher.vomServer(aenderung.sammlung, emptyList(), listOf(id), Long.MAX_VALUE)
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
