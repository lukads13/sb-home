package at.lukas.sbhome.core.daten

import java.time.LocalDate
import java.time.LocalTime

/**
 * Etwas mit Datum aus einem Modul, das andere Module zeigen dürfen, z. B. eine fällige Aufgabe
 * im Kalender. `farbe` ist ARGB (core:daten kennt kein Compose), `ziel` die Stelle im Modul.
 */
data class ZeitEintrag(
    val modul: String,
    val id: String,
    val titel: String,
    val tag: LocalDate,
    val uhrzeit: LocalTime? = null,
    val farbe: Long,
    val erledigt: Boolean = false,
    val ziel: String? = null,
    /** false = nur anzeigen, kein Häkchen. */
    val abhakbar: Boolean = true,
)

object ZeitLogik {
    /** Nach Tag; ganztägige zuerst, dann nach Uhrzeit; offene vor erledigten; dann nach Titel. */
    fun sortieren(eintraege: List<ZeitEintrag>): List<ZeitEintrag> = eintraege.sortedWith(
        compareBy<ZeitEintrag> { it.tag }
            .thenBy { it.uhrzeit != null }
            .thenBy { it.uhrzeit }
            .thenBy { it.erledigt }
            .thenBy { it.titel.lowercase() },
    )

    /** Nur Einträge im Zeitraum [von, bis] (beide Tage eingeschlossen). */
    fun imZeitraum(eintraege: List<ZeitEintrag>, von: LocalDate, bis: LocalDate): List<ZeitEintrag> =
        eintraege.filter { !it.tag.isBefore(von) && !it.tag.isAfter(bis) }
}
