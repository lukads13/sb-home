package at.lukas.sbhome.notizen

/** Text aus der Schnellnotiz oder aus einer anderen App wird zur Notiz (ohne Android, für Unit-Tests). */
object EingangLogik {

    data class Geteilt(val titel: String, val text: String, val quelleTitel: String, val quelleUrl: String) {
        val leer get() = (titel + text + quelleUrl).isBlank()
    }

    /**
     * „Teilen → Notiz“: Ein einzelner Link am Anfang oder Ende wird zur Quelle, der Rest bleibt Text.
     * Ein Link mitten im Satz bleibt stehen und ist zusätzlich die Quelle.
     */
    fun geteilt(text: String, betreff: String): Geteilt {
        val roh = text.trim()
        val links = LINK.findAll(roh).map { it.value.trimEnd('.', ',', ')', ';') }.toList()
        val url = links.singleOrNull()
        val rest = when {
            url == null -> roh
            roh == url -> ""
            roh.startsWith(url) -> roh.removePrefix(url).trim()
            roh.endsWith(url) -> roh.removeSuffix(url).trim()
            else -> roh
        }
        val titel = betreff.trim().replace(Regex("\\s+"), " ")
        return Geteilt(
            // Ohne eigenen Text braucht die Notiz wenigstens einen Namen
            titel = titel.ifEmpty { if (rest.isEmpty() && url != null) seite(url) else "" },
            text = rest,
            quelleTitel = if (url == null) "" else titel,
            quelleUrl = url.orEmpty(),
        )
    }

    private fun seite(url: String): String = url.substringAfter("://").removePrefix("www.").substringBefore('/').substringBefore('?')

    /**
     * Einfacher Text als Markdown. Sieht er schon nach Markdown aus (z. B. aus einem KI-Chat), bleibt er.
     * Sonst sollen Zeilen Zeilen bleiben und ein Stern ein Stern. Getippte Listen („- Milch“, „1. …“,
     * „[ ] …“) werden echte Listen.
     */
    fun alsMarkdown(text: String): String {
        val roh = text.replace("\r\n", "\n").trim()
        if (istMarkdown(roh)) return roh
        val aus = StringBuilder()
        var vorher = Zeilenart.Leer
        for (zeile in roh.split("\n")) {
            val liste = LISTE.find(zeile)
            val haken = HAKEN.find(zeile)
            val art = if (zeile.isBlank()) Zeilenart.Leer else if (liste != null || haken != null) Zeilenart.Liste else Zeilenart.Text
            if (aus.isNotEmpty() && art != Zeilenart.Leer) {
                aus.append(
                    when {
                        vorher == Zeilenart.Text && art == Zeilenart.Text -> "  \n"
                        vorher == Zeilenart.Liste && art == Zeilenart.Liste -> "\n"
                        else -> "\n\n"
                    },
                )
            }
            when {
                art == Zeilenart.Leer -> Unit
                haken != null -> aus.append("- [").append(if (haken.groupValues[1].isBlank()) " " else "x").append("] ").append(schuetzen(haken.groupValues[2]))
                liste != null -> aus.append(liste.groupValues[1].let { if (it == "•" || it == "–") "-" else it }).append(' ').append(schuetzen(liste.groupValues[2]))
                else -> aus.append(schuetzen(zeile.trim()))
            }
            vorher = art
        }
        return aus.toString()
    }

    /** Dieselbe Regel wie im Editor (web/notiz-editor/markdown.js), aber ohne Listen: Die setzt [alsMarkdown] selbst. */
    internal fun istMarkdown(text: String): Boolean = MARKDOWN.any { it.containsMatchIn(text) }

    private fun schuetzen(text: String): String = text
        .replace(Regex("[\\\\`*_\\[\\]]"), "\\\\$0")
        .replace("~~", "\\~\\~")
        .replace("++", "\\+\\+")
        .replace("&", "&amp;").replace("<", "&lt;")
        // Am Zeilenanfang würden diese Zeichen eine Überschrift, ein Zitat oder eine Tabelle
        .replace(Regex("^([#>|=+-])"), "\\\\$1")

    private enum class Zeilenart { Leer, Text, Liste }

    private val LINK = Regex("""https?://[^\s<>"]+""")
    private val LISTE = Regex("^\\s*([-*•–]|\\d{1,3}[.)])\\s+(\\S.*)$")
    private val HAKEN = Regex("^\\s*(?:[-*•–]\\s+)?\\[([ xX]?)]\\s+(\\S.*)$")
    private val MARKDOWN = listOf(
        Regex("^ {0,3}#{1,6} \\S", RegexOption.MULTILINE),
        Regex("\\*\\*[^*\\n]+\\*\\*"),
        Regex("^\\s*\\|.+\\|\\s*\\n\\s*\\|[\\s:|-]+\\|", RegexOption.MULTILINE),
        Regex("^```", RegexOption.MULTILINE),
        Regex("\\[[^\\]\\n]+]\\(https?://[^\\s)]+\\)"),
    )
}
