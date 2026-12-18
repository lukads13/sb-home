package at.lukas.sbhome.kalender

import java.time.LocalDate

/** Welches Vorkommen eines Termins offen ist. Zeiten in Millisekunden wie im Kalender-Speicher. */
data class TerminAuswahl(val id: Long, val beginnMs: Long, val endeMs: Long)

/** Sprungziele in das Modul, z. B. von „Heute“. */
object KalenderZiel {
    fun tag(d: LocalDate): String = "tag/$d"

    fun termin(t: Termin): String = "termin/${t.id}/${t.beginn.toInstant().toEpochMilli()}/${t.ende.toInstant().toEpochMilli()}"

    fun termin(ziel: String?): TerminAuswahl? {
        val teile = ziel?.split("/") ?: return null
        if (teile.size != 4 || teile[0] != "termin") return null
        val zahlen = teile.drop(1).map { it.toLongOrNull() ?: return null }
        return TerminAuswahl(zahlen[0], zahlen[1], zahlen[2])
    }

    fun tag(ziel: String?): LocalDate? =
        ziel?.removePrefix("tag/")?.takeIf { ziel.startsWith("tag/") }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
}
