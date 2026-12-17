package at.lukas.sbhome.kalender

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

/**
 * Was im Formular „Neuer Termin“ oder „Termin bearbeiten“ steht. Bei ganztägigen Terminen zählen nur
 * die Tage, `ende` ist dann der letzte Tag (einschließlich). `erinnerung` in Minuten vorher, null = keine.
 */
data class TerminEingabe(
    val titel: String = "",
    val ganztags: Boolean = false,
    val beginn: LocalDateTime,
    val ende: LocalDateTime,
    val kalenderId: Long? = null,
    val ort: String = "",
    val beschreibung: String = "",
    val erinnerung: Int? = 30,
) {
    /** Fehlertext fürs Formular, null = alles in Ordnung. */
    fun fehler(): String? = when {
        titel.isBlank() -> "Bitte einen Titel eingeben."
        kalenderId == null -> "Bitte einen Kalender wählen."
        ganztags && ende.toLocalDate().isBefore(beginn.toLocalDate()) -> "Der letzte Tag liegt vor dem ersten."
        !ganztags && !ende.isAfter(beginn) -> "Das Ende muss nach dem Beginn liegen."
        else -> null
    }

    /** Beginn und Ende in Millisekunden und die Zeitzone, so wie der Kalender-Speicher sie erwartet. */
    fun fuerSpeicher(zone: ZoneId): Triple<Long, Long, String> =
        if (ganztags) {
            // Ganztägige Termine liegen in UTC um Mitternacht, das Ende ist der Tag danach.
            val von = beginn.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            val bis = ende.toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            Triple(von, bis, "UTC")
        } else {
            Triple(beginn.atZone(zone).toInstant().toEpochMilli(), ende.atZone(zone).toInstant().toEpochMilli(), zone.id)
        }

    /** Ganztägig umschalten, ohne die Tage zu verlieren. Beim Ausschalten gilt 9 bis 10 Uhr am ersten Tag. */
    fun mitGanztags(an: Boolean): TerminEingabe =
        if (an) copy(ganztags = true, beginn = beginn.toLocalDate().atStartOfDay(), ende = ende.toLocalDate().atStartOfDay())
        else copy(ganztags = false, beginn = beginn.toLocalDate().atTime(9, 0), ende = beginn.toLocalDate().atTime(10, 0))

    /** Neuer Beginn; das Ende rückt mit, damit die Dauer gleich bleibt. */
    fun mitBeginn(neu: LocalDateTime): TerminEingabe {
        val dauer = java.time.Duration.between(beginn, ende)
        return copy(beginn = neu, ende = neu.plus(dauer))
    }

    companion object {
        /** Vorschlag für einen neuen Termin am Tag `tag`: heute zur nächsten vollen Stunde, sonst 9 Uhr, eine Stunde lang. */
        fun neu(tag: LocalDate, jetzt: ZonedDateTime, kalenderId: Long?): TerminEingabe {
            val start = if (tag == jetzt.toLocalDate() && jetzt.hour < 23) tag.atTime(LocalTime.of(jetzt.hour + 1, 0)) else tag.atTime(9, 0)
            return TerminEingabe(beginn = start, ende = start.plusHours(1), kalenderId = kalenderId)
        }

        /** Formular aus einem gespeicherten Termin. */
        fun aus(d: TerminDetails): TerminEingabe {
            val t = d.termin
            return TerminEingabe(
                titel = t.titel.takeIf { it != "(ohne Titel)" }.orEmpty(),
                ganztags = t.ganztags,
                beginn = t.beginn.toLocalDateTime(),
                ende = if (t.ganztags) t.ende.toLocalDate().minusDays(1).atStartOfDay() else t.ende.toLocalDateTime(),
                kalenderId = t.kalenderId,
                ort = t.ort,
                beschreibung = d.beschreibung,
                erinnerung = d.erinnerungen.firstOrNull(),
            )
        }

        /** Der Kalender, der ohne Einstellung für neue Termine vorgeschlagen wird: der Hauptkalender eines Kontos. */
        fun vorschlag(kalender: List<KalenderInfo>): Long? {
            val schreibbar = kalender.filter { it.schreibbar }
            return (schreibbar.firstOrNull { it.name == it.konto } ?: schreibbar.firstOrNull())?.id
        }
    }
}
