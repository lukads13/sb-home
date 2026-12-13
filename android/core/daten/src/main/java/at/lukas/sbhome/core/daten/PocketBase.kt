package at.lukas.sbhome.core.daten

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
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

@Serializable
data class AnmeldeKonto(val id: String)

@Serializable
data class Anmeldung(val token: String, val record: AnmeldeKonto)

/** Eine Seite einer PocketBase-Liste. */
data class Teil<T>(val items: List<T>, val gesamtSeiten: Int)

object PocketBaseJson {
    val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    fun anmeldungLesen(text: String): Anmeldung = json.decodeFromString(text)
}

/** Spricht mit PocketBase am Heimserver (nur über Tailscale erreichbar). */
class PocketBase(private val basis: String = BuildConfig.POCKETBASE_URL) {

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
            PocketBaseJson.anmeldungLesen(antwort.body.string())
        }
    }

    /** Holt alle Datensätze einer Sammlung, Seite für Seite. */
    suspend fun <T> alle(token: String, sammlung: String, felder: String, lesen: (String) -> Teil<T>): List<T> =
        withContext(Dispatchers.IO) {
            val alle = mutableListOf<T>()
            var seite = 1
            do {
                val url = "$basis/api/collections/$sammlung/records".toHttpUrl().newBuilder()
                    .addQueryParameter("page", seite.toString())
                    .addQueryParameter("perPage", "500")
                    .addQueryParameter("fields", felder)
                    .build()
                val anfrage = Request.Builder().url(url).header("Authorization", token).build()
                val teil = client.newCall(anfrage).execute().use { antwort ->
                    if (!antwort.isSuccessful) throw IOException("Heimserver antwortet mit ${antwort.code}")
                    lesen(antwort.body.string())
                }
                alle += teil.items
                seite++
            } while (seite <= teil.gesamtSeiten)
            alle
        }

    /** Legt einen Datensatz an (neu) oder ändert ihn. */
    suspend fun senden(token: String, sammlung: String, id: String, neu: Boolean, felder: JsonObject): Gesendet =
        withContext(Dispatchers.IO) {
            val koerper = felder.toString().toRequestBody(jsonTyp)
            val anfrage = Request.Builder()
                .url(if (neu) "$basis/api/collections/$sammlung/records" else "$basis/api/collections/$sammlung/records/$id")
                .header("Authorization", token)
                .apply { if (neu) post(koerper) else patch(koerper) }
                .build()
            client.newCall(anfrage).execute().use { antwort ->
                when {
                    antwort.isSuccessful -> Gesendet.Ok
                    neu && antwort.code == 400 -> Gesendet.GibtEsSchon
                    !neu && antwort.code == 404 -> Gesendet.NichtMehrDa
                    else -> throw IOException("Heimserver antwortet mit ${antwort.code}")
                }
            }
        }

    /** Löscht einen Datensatz. Gibt es ihn nicht mehr, ist das auch erledigt. */
    suspend fun loeschen(token: String, sammlung: String, id: String): Gesendet = withContext(Dispatchers.IO) {
        val anfrage = Request.Builder()
            .url("$basis/api/collections/$sammlung/records/$id")
            .header("Authorization", token)
            .delete()
            .build()
        client.newCall(anfrage).execute().use { antwort ->
            when {
                antwort.isSuccessful -> Gesendet.Ok
                antwort.code == 404 -> Gesendet.NichtMehrDa
                else -> throw IOException("Heimserver antwortet mit ${antwort.code}")
            }
        }
    }
}
