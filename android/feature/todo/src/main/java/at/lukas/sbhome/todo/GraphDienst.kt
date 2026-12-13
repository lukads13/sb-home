package at.lukas.sbhome.todo

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId

/** Microsoft To Do über Microsoft Graph: Listen, offene Aufgaben, abhaken, anlegen. */
class GraphDienst(private val konto: MicrosoftKonto, private val zone: ZoneId = ZoneId.systemDefault()) {
    private val http = OkHttpClient()
    private val jsonTyp = "application/json".toMediaType()

    suspend fun listen(): List<TodoListe> =
        seiten("${TodoLogik.GRAPH}/me/todo/lists", TodoLogik::listenLesen)

    suspend fun offeneAufgaben(liste: String): List<Aufgabe> {
        val url = "${TodoLogik.GRAPH}/me/todo/lists/$liste/tasks".toHttpUrl().newBuilder()
            .addQueryParameter("\$filter", "status ne 'completed'")
            .addQueryParameter("\$top", "100")
            .build().toString()
        return seiten(url) { TodoLogik.aufgabenLesen(it, liste, zone) }
    }

    /** Alle Listen mit ihren offenen Aufgaben, die Listen gleichzeitig geholt. */
    suspend fun alles(): Pair<List<TodoListe>, List<Aufgabe>> = coroutineScope {
        val listen = listen()
        val aufgaben = listen.map { l -> async { offeneAufgaben(l.id) } }.awaitAll().flatten()
        listen to aufgaben
    }

    suspend fun erledigt(a: Aufgabe, erledigt: Boolean) {
        senden("PATCH", "${TodoLogik.GRAPH}/me/todo/lists/${a.liste}/tasks/${a.id}", TodoLogik.statusAenderung(erledigt).toRequestBody(jsonTyp))
    }

    suspend fun anlegen(liste: String, titel: String, faellig: LocalDate?): Aufgabe {
        val text = senden("POST", "${TodoLogik.GRAPH}/me/todo/lists/$liste/tasks", TodoLogik.neueAufgabe(titel, faellig, zone).toRequestBody(jsonTyp))
        return TodoLogik.aufgabenLesen("{\"value\":[$text]}", liste, zone).first()
    }

    private suspend fun <T> seiten(start: String, lesen: (String) -> List<T>): List<T> {
        val alle = mutableListOf<T>()
        var url: String? = start
        while (url != null) {
            val text = senden("GET", url, null)
            alle += lesen(text)
            url = TodoLogik.naechsteSeite(text)
        }
        return alle
    }

    /** Eine Anfrage; bei 401 einmal mit erneuertem Token. */
    private suspend fun senden(methode: String, url: String, inhalt: RequestBody?): String = withContext(Dispatchers.IO) {
        var (code, text) = ausfuehren(methode, url, inhalt, erzwingen = false)
        if (code == 401) {
            val zweiter = ausfuehren(methode, url, inhalt, erzwingen = true)
            code = zweiter.first
            text = zweiter.second
        }
        if (code !in 200..299) throw IOException("Microsoft To Do antwortet mit $code")
        text
    }

    private suspend fun ausfuehren(methode: String, url: String, inhalt: RequestBody?, erzwingen: Boolean): Pair<Int, String> {
        val anfrage = Request.Builder().url(url)
            .header("Authorization", "Bearer ${konto.zugang(erzwingen)}")
            .method(methode, inhalt)
            .build()
        return http.newCall(anfrage).execute().use { it.code to it.body.string() }
    }
}
