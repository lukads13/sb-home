package at.lukas.sbhome.leseliste

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/** Ein gespeicherter Artikel: bereinigtes HTML für die Anzeige, Absätze für Suche und Notizen. */
data class Artikel(val html: String, val absaetze: List<Absatz>)

/**
 * Macht aus dem Haupttext einer Seite sauberes HTML: nur Textauszeichnung, Listen, Zitate, Bilder und
 * Tabellen, keine Skripte, keine Formulare, keine Attribute außer Link-Ziel und Bildquelle.
 * Reine Logik ohne Android, damit sie sich am PC testen lässt.
 */
object ArtikelAufbereitung {
    /** Unter so viel Text gilt eine Fassung als leer und die App probiert den nächsten Weg. */
    const val MINDESTENS = 200

    private val erlaubt = setOf(
        "h1", "h2", "h3", "h4", "h5", "h6", "p", "ul", "ol", "li", "blockquote", "pre", "code",
        "em", "strong", "b", "i", "u", "s", "sup", "sub", "a", "img", "figure", "figcaption", "br", "hr",
        "table", "thead", "tbody", "tr", "th", "td", "dl", "dt", "dd",
    )
    private val ohneInhalt = setOf(
        "script", "style", "noscript", "iframe", "object", "embed", "form", "button", "input", "select",
        "textarea", "svg", "nav", "footer", "aside", "template", "video", "audio", "canvas",
    )
    private val leer = setOf("img", "br", "hr")

    fun textLaenge(e: Element): Int = e.text().trim().length

    fun html(inhalt: Element): String {
        val sb = StringBuilder()
        inhalt.childNodes().forEach { knoten(it, sb, imPre = false) }
        return sb.toString()
            .replace(Regex("<p>\\s*</p>"), "")
            .trim()
    }

    private fun knoten(n: Node, sb: StringBuilder, imPre: Boolean) {
        when (n) {
            is TextNode -> sb.append(escape(if (imPre) n.wholeText else n.text()))
            is Element -> {
                val tag = n.tagName().lowercase()
                if (tag in ohneInhalt) return
                if (tag !in erlaubt) {
                    // Hülle wie div oder span: nur den Inhalt übernehmen; Blöcke bekommen Abstand
                    val block = n.isBlock
                    if (block) sb.append('\n')
                    n.childNodes().forEach { knoten(it, sb, imPre) }
                    if (block) sb.append('\n')
                    return
                }
                when (tag) {
                    "img" -> {
                        val src = listOf("src", "data-src", "data-lazy-src").map { n.absUrl(it) }.firstOrNull { it.startsWith("https://") || it.startsWith("http://") }
                            ?: return
                        sb.append("<img src=\"").append(escape(src)).append("\" alt=\"").append(escape(n.attr("alt"))).append("\" loading=\"lazy\">")
                        return
                    }
                    "a" -> {
                        val ziel = n.absUrl("href")
                        if (ziel.startsWith("https://") || ziel.startsWith("http://")) {
                            sb.append("<a href=\"").append(escape(ziel)).append("\">")
                        } else {
                            n.childNodes().forEach { knoten(it, sb, imPre) }
                            return
                        }
                    }
                    // Der Titel steht schon oben; eine h1 im Text wird zum Zwischentitel
                    "h1" -> sb.append("<h2>")
                    else -> sb.append('<').append(tag).append('>')
                }
                if (tag in leer) return
                n.childNodes().forEach { knoten(it, sb, imPre || tag == "pre") }
                sb.append("</").append(if (tag == "h1") "h2" else tag).append('>')
            }
        }
    }

    /** Absätze für Suche und Notizen; Überschriften und Listenpunkte bekommen ihre Art. */
    fun absaetze(inhalt: Element): List<Absatz> {
        val gewaehlt = inhalt.select("h1, h2, h3, h4, p, li, blockquote, pre, figcaption")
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

    fun ausElement(inhalt: Element): Artikel? =
        if (textLaenge(inhalt) < MINDESTENS) null else Artikel(html(inhalt), absaetze(inhalt))

    // ---------- Rückfall: Artikeltext aus JSON-LD ----------

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    /** Den längsten „articleBody“ aus den JSON-LD-Blöcken der Seite, oder null. */
    fun jsonLdText(doc: Document): String? =
        doc.select("script[type=application/ld+json]")
            .mapNotNull { s -> runCatching { suchen(json.parseToJsonElement(s.data())) }.getOrNull() }
            .maxByOrNull { it.length }
            ?.takeIf { it.length >= MINDESTENS }

    private fun suchen(e: JsonElement): String? = when (e) {
        is JsonObject -> (e["articleBody"] as? JsonPrimitive)?.takeIf { it.isString }?.content
            ?: e.values.firstNotNullOfOrNull { suchen(it) }
        is JsonArray -> e.firstNotNullOfOrNull { suchen(it) }
        else -> null
    }

    /** Reiner Text (aus JSON-LD) als Artikel: Leerzeilen trennen Absätze. */
    fun ausText(text: String): Artikel {
        val teile = text.replace("\r", "").split(Regex("\\n\\s*\\n|\\n")).map { it.trim() }.filter { it.isNotEmpty() }
        return Artikel(
            html = teile.joinToString("") { "<p>" + escape(it) + "</p>" },
            absaetze = teile.map { Absatz("text", it) },
        )
    }

    /** Adresse der AMP-Fassung, wenn die Seite eine nennt. */
    fun ampAdresse(doc: Document): String? =
        doc.select("link[rel=amphtml]").firstOrNull()?.absUrl("href")?.takeIf { it.startsWith("http") }

    /** Ältere gespeicherte Artikel haben nur Absätze: daraus einfaches HTML bauen. */
    fun ausAbsaetzen(absaetze: List<Absatz>): String = buildString {
        var inListe = false
        absaetze.forEach { a ->
            if (a.art == "punkt" && !inListe) { append("<ul>"); inListe = true }
            if (a.art != "punkt" && inListe) { append("</ul>"); inListe = false }
            val t = escape(a.text)
            append(
                when (a.art) {
                    "ueberschrift" -> "<h2>$t</h2>"
                    "zwischentitel" -> "<h3>$t</h3>"
                    "punkt" -> "<li>$t</li>"
                    "zitat" -> "<blockquote>$t</blockquote>"
                    else -> "<p>$t</p>"
                },
            )
        }
        if (inListe) append("</ul>")
    }

    fun escape(s: String): String = buildString(s.length) {
        s.forEach { c ->
            when (c) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                else -> append(c)
            }
        }
    }
}
