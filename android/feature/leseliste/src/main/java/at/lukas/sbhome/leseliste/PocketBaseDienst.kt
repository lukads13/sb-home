package at.lukas.sbhome.leseliste

import at.lukas.sbhome.core.daten.Anmeldung
import at.lukas.sbhome.core.daten.Gesendet
import at.lukas.sbhome.core.daten.PocketBase
import at.lukas.sbhome.core.daten.Teil
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Die Sammlungen der Leseliste in PocketBase. */
class PocketBaseDienst(private val pb: PocketBase = PocketBase()) {

    suspend fun anmelden(konto: String, passwort: String): Anmeldung = pb.anmelden(konto, passwort)

    suspend fun alleEintraege(token: String): List<Eintrag> =
        pb.alle(token, "lese_eintraege", "id,url,titel,seite,art,kategorie,status,wiedervorlage,gespeichert") {
            LeseLogik.seiteLesen(it).let { s -> Teil(s.items, s.totalPages) }
        }

    suspend fun alleNotizen(token: String): List<Notiz> =
        pb.alle(token, "lese_notizen", "id,eintrag,zitate,gedanke") {
            LeseLogik.notizSeiteLesen(it).let { s -> Teil(s.items, s.totalPages) }
        }

    /** Legt einen am Handy neuen Eintrag an oder schickt die Änderung eines bestehenden. */
    suspend fun eintragSenden(token: String, besitzer: String, e: Eintrag): Gesendet {
        val felder = buildJsonObject {
            put("titel", if (e.titelVorlaeufig) "" else e.titel)
            put("art", e.art.ifBlank { "Artikel" })
            if (e.kategorie.isNotBlank()) put("kategorie", e.kategorie)
            put("status", e.status)
            put("wiedervorlage", e.wiedervorlage)
            if (e.neu) {
                put("id", e.id)
                put("url", e.url)
                put("besitzer", besitzer)
                put("gespeichert", e.gespeichert)
            }
        }
        return pb.senden(token, "lese_eintraege", e.id, e.neu, felder)
    }

    suspend fun notizSenden(token: String, besitzer: String, n: Notiz): Gesendet {
        val felder = JsonObject(
            buildMap<String, JsonElement> {
                put("zitate", JsonArray(n.zitate.map { JsonPrimitive(it) }))
                put("gedanke", JsonPrimitive(n.gedanke))
                if (n.neu) {
                    put("id", JsonPrimitive(n.id))
                    put("eintrag", JsonPrimitive(n.eintrag))
                    put("besitzer", JsonPrimitive(besitzer))
                }
            },
        )
        return pb.senden(token, "lese_notizen", n.id, n.neu, felder)
    }
}
