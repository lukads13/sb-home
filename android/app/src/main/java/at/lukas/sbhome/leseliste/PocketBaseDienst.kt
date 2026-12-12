package at.lukas.sbhome.leseliste

import at.lukas.sbhome.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

/** Spricht mit PocketBase am Heimserver (nur über Tailscale erreichbar). */
class PocketBaseDienst(private val basis: String = BuildConfig.POCKETBASE_URL) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    private val jsonTyp = "application/json".toMediaType()

    /** Meldet das Profil an und liefert den Token. */
    suspend fun anmelden(konto: String, passwort: String): String = withContext(Dispatchers.IO) {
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
            LeseLogik.tokenLesen(antwort.body.string())
        }
    }

    /** Holt alle Einträge des angemeldeten Profils, Seite für Seite. */
    suspend fun alleEintraege(token: String): List<Eintrag> = withContext(Dispatchers.IO) {
        val alle = mutableListOf<Eintrag>()
        var seite = 1
        do {
            val url = "$basis/api/collections/lese_eintraege/records".toHttpUrl().newBuilder()
                .addQueryParameter("page", seite.toString())
                .addQueryParameter("perPage", "500")
                .addQueryParameter("sort", "-gespeichert")
                .addQueryParameter("fields", "id,url,titel,seite,art,kategorie,status,wiedervorlage,gespeichert")
                .build()
            val anfrage = Request.Builder().url(url).header("Authorization", token).build()
            val teil = client.newCall(anfrage).execute().use { antwort ->
                if (!antwort.isSuccessful) throw IOException("Heimserver antwortet mit ${antwort.code}")
                LeseLogik.seiteLesen(antwort.body.string())
            }
            alle += teil.items
            seite++
        } while (seite <= teil.totalPages)
        alle
    }

    /** Ändert den Status eines Eintrags. */
    suspend fun statusSetzen(token: String, id: String, status: Status) = withContext(Dispatchers.IO) {
        val koerper = buildJsonObject { put("status", status.text) }.toString().toRequestBody(jsonTyp)
        val anfrage = Request.Builder()
            .url("$basis/api/collections/lese_eintraege/records/$id")
            .header("Authorization", token)
            .patch(koerper)
            .build()
        client.newCall(anfrage).execute().use { antwort ->
            if (!antwort.isSuccessful) throw IOException("Heimserver antwortet mit ${antwort.code}")
        }
    }
}
