package at.lukas.sbhome.leseliste

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.dankito.readability4j.extended.Readability4JExtended
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Holt einen Artikel direkt aus dem Internet (nicht über den Pi) und zieht den Haupttext heraus.
 * Der Reihe nach: Readability4J auf der Handy-Seite, der Artikeltext aus JSON-LD, die AMP-Fassung,
 * dann die Desktop-Seite. Klappt nichts davon, öffnet die App das Original.
 */
class ArtikelLeser {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun holen(url: String): Artikel = withContext(Dispatchers.IO) {
        val handy = laden(url, HANDY)
        aufbereiten(url, handy)
            ?: ArtikelAufbereitung.jsonLdText(Jsoup.parse(handy, url))?.let(ArtikelAufbereitung::ausText)
            ?: ArtikelAufbereitung.ampAdresse(Jsoup.parse(handy, url))?.let { amp ->
                runCatching { aufbereiten(amp, laden(amp, HANDY)) }.getOrNull()
            }
            ?: runCatching { laden(url, DESKTOP) }.getOrNull()?.let { desktop ->
                aufbereiten(url, desktop)
                    ?: ArtikelAufbereitung.jsonLdText(Jsoup.parse(desktop, url))?.let(ArtikelAufbereitung::ausText)
            }
            ?: throw IOException("Zu wenig Text gefunden")
    }

    private fun aufbereiten(url: String, html: String): Artikel? {
        val inhalt = runCatching { Readability4JExtended(url, html).parse().articleContent }.getOrNull() ?: return null
        return ArtikelAufbereitung.ausElement(inhalt)
    }

    private fun laden(url: String, agent: String): String {
        val anfrage = Request.Builder()
            .url(url)
            .header("User-Agent", agent)
            .header("Accept-Language", "de-AT,de;q=0.9,en;q=0.7")
            .build()
        return client.newCall(anfrage).execute().use { antwort ->
            if (!antwort.isSuccessful) throw IOException("Seite antwortet mit ${antwort.code}")
            val typ = antwort.header("Content-Type").orEmpty()
            if (typ.isNotEmpty() && !typ.contains("html")) throw IOException("Keine Webseite")
            antwort.body.string()
        }
    }

    private companion object {
        const val HANDY = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"
        const val DESKTOP = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Safari/537.36"
    }
}
