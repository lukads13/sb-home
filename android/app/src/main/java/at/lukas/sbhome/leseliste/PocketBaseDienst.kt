package at.lukas.sbhome.leseliste

import at.lukas.sbhome.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class FalschesPasswort : IOException("Das Passwort passt nicht zu diesem Profil.")

/** Ergebnis beim Senden einer Änderung. */
enum class Gesendet { Ok, GibtEsSchon, NichtMehrDa }

/** Spricht mit PocketBase am Heimserver (nur über Tailscale erreichbar). */
class PocketBaseDienst(private val basis: String = BuildConfig.POCKETBASE_URL) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val jsonTyp = "application/json".toMediaType()

    /** Meldet das Profil an und liefert Token und Konto-Id. */
    suspend fun anmelden(konto: String, passwort: String): Anmeldung = withContext(Dispatchers.IO) {
        val koerper = buildJsonObject {
            put("identity", konto)
            put("password", passwort)
        }.toString().toRequestBody(jsonTyp)
        val anfrage = Request.Builder()
            .url("$basis/api/collections/users/auth-with-password")
            .post(koerper)
            .build()
        client.newCall(anfrage).execute().use { antwort ->
            if (antwort.code == 400) throw FalschesPasswort()
            if (!antwort.isSuccessful) throw IOException("Heimserver antwortet mit ${antwort.code}")
            LeseLogik.anmeldungLesen(antwort.body.string())
        }
    }

    suspend fun alleEintraege(token: String): List<Eintrag> = withContext(Dispatchers.IO) {
        seitenweise(token, "lese_eintraege", "id,url,titel,seite,art,kategorie,status,wiedervorlage,gespeichert") {
            LeseLogik.seiteLesen(it).let { s -> Triple(s.items, s.page, s.totalPages) }
        }
    }

    suspend fun alleNotizen(token: String): List<Notiz> = withContext(Dispatchers.IO) {
        seitenweise(token, "lese_notizen", "id,eintrag,zitate,gedanke") {
            LeseLogik.notizSeiteLesen(it).let { s -> Triple(s.items, s.page, s.totalPages) }
        }
    }

    private fun <T> seitenweise(token: String, sammlung: String, felder: String, lesen: (String) -> Triple<List<T>, Int, Int>): List<T> {
        val alle = mutableListOf<T>()
        var seite = 1
        do {
            val url = "$basis/api/collections/$sammlung/records".toHttpUrl().newBuilder()
                .addQueryParameter("page", seite.toString())
                .addQueryParameter("perPage", "500")
                .addQueryParameter("fields", felder)
                .build()
            val anfrage = Request.Builder().url(url).header("Authorization", token).build()
            val (items, _, gesamt) = client.newCall(anfrage).execute().use { antwort ->
                if (!antwort.isSuccessful) throw IOException("Heimserver antwortet mit ${antwort.code}")
                lesen(antwort.body.string())
            }
            alle += items
            seite++
        } while (seite <= gesamt)
        return alle
    }

    /** Legt einen am Handy neuen Eintrag an oder schickt die Änderung eines bestehenden. */
    suspend fun eintragSenden(token: String, besitzer: String, e: Eintrag): Gesendet = withContext(Dispatchers.IO) {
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
        senden(token, "lese_eintraege", e.id, e.neu, felder)
    }

    suspend fun notizSenden(token: String, besitzer: String, n: Notiz): Gesendet = withContext(Dispatchers.IO) {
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
        senden(token, "lese_notizen", n.id, n.neu, felder)
    }

    private fun senden(token: String, sammlung: String, id: String, neu: Boolean, felder: JsonObject): Gesendet {
        val koerper = felder.toString().toRequestBody(jsonTyp)
        val anfrage = Request.Builder()
            .url(if (neu) "$basis/api/collections/$sammlung/records" else "$basis/api/collections/$sammlung/records/$id")
            .header("Authorization", token)
            .apply { if (neu) post(koerper) else patch(koerper) }
            .build()
        client.newCall(anfrage).execute().use { antwort ->
            return when {
                antwort.isSuccessful -> Gesendet.Ok
                neu && antwort.code == 400 -> Gesendet.GibtEsSchon
                !neu && antwort.code == 404 -> Gesendet.NichtMehrDa
                else -> throw IOException("Heimserver antwortet mit ${antwort.code}")
            }
        }
    }
}
