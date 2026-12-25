package at.lukas.sbhome.core.ui

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Was die App aus einem frei getippten Text herausliest, z. B. „Zahnarzt am Freitag um 15 Uhr“. */
data class NeuText(
    val roh: String,
    /** Der Text ohne Tag und Uhrzeit. */
    val titel: String,
    /** Der Text ohne Tag, für Einträge, die keine Uhrzeit kennen. */
    val titelMitZeit: String,
    val tag: LocalDate? = null,
    val zeit: LocalTime? = null,
    val url: String? = null,
)

/** Versteht Tag, Uhrzeit und Link in einem Text. Feste Regeln, kein Dienst. */
object NeuLogik {
    private val LINK = Regex("""https?://[^\s<>"]+""")
    private val DATUM = Regex("""(?<![\d.])(?:am )?(\d{1,2})\.\s?(\d{1,2})\.(\d{4})?(?!\d)""", RegexOption.IGNORE_CASE)
    // „Guten Morgen“ ist kein Tag, darum zählt „Morgen“ groß nur am Anfang.
    private val NAH = Regex("""^(Heute|Morgen|Übermorgen)(?= )|(?<![\p{L}])(heute|morgen|übermorgen)(?![\p{L}])""")
    private val WOCHENTAG = Regex("""(?<![\p{L}])(?:am |nächsten )?(Montag|Dienstag|Mittwoch|Donnerstag|Freitag|Samstag|Sonntag)(?![\p{L}])""", RegexOption.IGNORE_CASE)
    private val ZEIT = Regex("""(?<![\d.,:])(?:um )?(?:(\d{1,2})[:.](\d{2}) ?Uhr|(\d{1,2}):(\d{2})|(\d{1,2}) ?Uhr)(?![\d\p{L}])""", RegexOption.IGNORE_CASE)
    private val TAGE = listOf("montag", "dienstag", "mittwoch", "donnerstag", "freitag", "samstag", "sonntag")

    fun lesen(text: String, heute: LocalDate): NeuText {
        val roh = text.trim()
        LINK.find(roh)?.let { return NeuText(roh, roh, roh, url = it.value.trimEnd('.', ',', ')', ';')) }
        val (tag, ohneTag) = tag(roh, heute)
        val (zeit, ohneZeit) = zeit(ohneTag)
        // Bleibt nichts übrig, war der Tag selbst gemeint, z. B. „Freitag“
        return NeuText(roh, ohneZeit.ifEmpty { roh }, ohneTag.ifEmpty { roh }, tag, zeit)
    }

    private fun tag(t: String, heute: LocalDate): Pair<LocalDate?, String> {
        DATUM.find(t)?.let { m ->
            val (d, mo, j) = m.destructured
            val tag = runCatching { LocalDate.of(j.toIntOrNull() ?: heute.year, mo.toInt(), d.toInt()) }.getOrNull()
            if (tag != null) return (if (j.isEmpty() && tag.isBefore(heute)) tag.plusYears(1) else tag) to ohne(t, m.range)
        }
        NAH.find(t)?.let { m ->
            val plus = when (m.value.lowercase()) { "heute" -> 0L; "morgen" -> 1L; else -> 2L }
            return heute.plusDays(plus) to ohne(t, m.range)
        }
        WOCHENTAG.find(t)?.let { m ->
            return heute.with(TemporalAdjusters.next(DayOfWeek.of(TAGE.indexOf(m.groupValues[1].lowercase()) + 1))) to ohne(t, m.range)
        }
        return null to t
    }

    private fun zeit(t: String): Pair<LocalTime?, String> {
        val m = ZEIT.find(t) ?: return null to t
        val g = m.groupValues
        val zeit = runCatching { LocalTime.of((g[1] + g[3] + g[5]).toInt(), (g[2] + g[4]).ifEmpty { "0" }.toInt()) }.getOrNull() ?: return null to t
        return zeit to ohne(t, m.range)
    }

    private fun ohne(t: String, weg: IntRange): String =
        t.removeRange(weg).replace(Regex("\\s+"), " ").replace(" ,", ",").trim(' ', ',').replaceFirstChar { it.uppercase() }

    private val TAG = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)

    /** „Morgen“, „Freitag, 1. Jänner“ … */
    fun tagText(tag: LocalDate, heute: LocalDate): String = when (tag) {
        heute -> "Heute"
        heute.plusDays(1) -> "Morgen"
        else -> TAG.format(tag).replace("Januar", "Jänner")
    }
}
