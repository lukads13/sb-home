package at.lukas.sbhome.leseliste

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.dankito.readability4j.extended.Readability4JExtended
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.nodes.Element
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Holt einen Artikel direkt aus dem Internet (nicht über den Pi) und zieht mit Readability4J
 * den Haupttext heraus. Klappt das nicht, öffnet die App das Original.
 */
class ArtikelLeser {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun holen(url: String): List<Absatz> = withContext(Dispatchers.IO) {
        val anfrage = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36")
            .header("Accept-Language", "de-AT,de;q=0.9,en;q=0.7")
            .build()
        val html = client.newCall(anfrage).execute().use { antwort ->
            if (!antwort.isSuccessful) throw IOException("Seite antwortet mit ${antwort.code}")
            val typ = antwort.header("Content-Type").orEmpty()
            if (typ.isNotEmpty() && !typ.contains("html")) throw IOException("Keine Webseite")
            antwort.body.string()
        }
        val artikel = Readability4JExtended(url, html).parse()
        val inhalt = artikel.articleContent ?: throw IOException("Kein Haupttext gefunden")
        val absaetze = absaetzeAus(inhalt)
        if (absaetze.sumOf { it.text.length } < 200) throw IOException("Zu wenig Text gefunden")
        absaetze
    }

    private fun absaetzeAus(inhalt: Element): List<Absatz> {
        val gewaehlt = inhalt.select("h1, h2, h3, h4, p, li, blockquote, pre")
        val menge = gewaehlt.toSet()
        return gewaehlt.mapNotNull { el ->
            if (el.parents().any { it in menge }) return@mapNotNull null
            val text = el.text().trim()
            if (text.isEmpty()) return@mapNotNull null
            val art = when (el.tagName()) {
                "h1", "h2" -> "ueberschrift"
                "h3", "h4" -> "zwischentitel"
                "li" -> "punkt"
                "blockquote" -> "zitat"
                else -> "text"
            }
            Absatz(art, text)
        }
    }
}
