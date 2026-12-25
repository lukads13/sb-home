package at.lukas.sbhome.kalender

import at.lukas.sbhome.core.ui.NeuLogik
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Ein Termin mit seinem Schlüssel, der auf beiden Handys gleich ist. */
data class TerminFund(val schluessel: String, val termin: Termin)

/** Termine für die gemeinsame Suche (ohne Android, für Unit-Tests). */
object SuchLogik {
    /** Von wiederkehrenden Terminen nur das nächste Mal, sonst das letzte. Kommendes zuerst, dann rückwärts. */
    fun jeTermin(alle: List<Termin>, heute: LocalDate): List<Termin> {
        val je = alle.groupBy { it.id }.values.map { v ->
            v.filter { !it.beginn.toLocalDate().isBefore(heute) }.minByOrNull { it.beginn } ?: v.maxBy { it.beginn }
        }
        val (kommt, war) = je.partition { !it.beginn.toLocalDate().isBefore(heute) }
        return kommt.sortedBy { it.beginn } + war.sortedByDescending { it.beginn }
    }

    /** Jedes Wort muss in Titel oder Ort stehen. */
    fun suchen(alle: List<TerminFund>, frage: String): List<TerminFund> {
        val woerter = frage.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (woerter.isEmpty()) return emptyList()
        return alle.filter { f -> (f.termin.titel + "\n" + f.termin.ort).lowercase().let { t -> woerter.all { it in t } } }
    }

    private val ZEIT = DateTimeFormatter.ofPattern("HH:mm")

    fun wann(t: Termin, heute: LocalDate): String {
        val tag = t.beginn.toLocalDate()
        val text = NeuLogik.tagText(tag, heute) + if (tag.year != heute.year) " ${tag.year}" else ""
        return if (t.ganztags) text else "$text, ${ZEIT.format(t.beginn)}"
    }
}
