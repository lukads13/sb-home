package at.lukas.sbhome.kalender

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Ein Termin aus dem Kalender am Handy. Bei wiederkehrenden Terminen teilen sich alle Vorkommen
 * dieselbe `id` (die des Ereignisses); `beginn` und `ende` gehören zum jeweiligen Vorkommen.
 * `farbe` ist die Farbe aus Google als ARGB, null = keine bekannt.
 */
data class Termin(
    val id: Long,
    val titel: String,
    val beginn: ZonedDateTime,
    val ende: ZonedDateTime,
    val ganztags: Boolean,
    val kalender: String,
    val kalenderId: Long = 0,
    val farbe: Int? = null,
    val ort: String = "",
)

/** Reine Logik rund um die Tageslinie und „Als Nächstes“, ohne Android-Abhängigkeiten. */
object KalenderLogik {
    /** Die Tageslinie reicht von 6 bis 24 Uhr. */
    const val LINIE_START_STUNDE = 6
    const val LINIE_ENDE_STUNDE = 24

    /** Anteil 0..1 einer Uhrzeit auf der Tageslinie; vor 6 Uhr 0, nach Mitternacht 1. */
    fun anteil(zeit: LocalTime): Float {
        val minuten = zeit.hour * 60 + zeit.minute
        val start = LINIE_START_STUNDE * 60
        val ende = LINIE_ENDE_STUNDE * 60
        return ((minuten - start).toFloat() / (ende - start)).coerceIn(0f, 1f)
    }

    /** Anteil für einen Zeitpunkt an einem bestimmten Tag; andere Tage liegen am Rand. */
    fun anteilAm(tag: LocalDate, zeitpunkt: ZonedDateTime): Float = when {
        zeitpunkt.toLocalDate().isBefore(tag) -> 0f
        zeitpunkt.toLocalDate().isAfter(tag) -> 1f
        else -> anteil(zeitpunkt.toLocalTime())
    }

    /** Termine, die noch nicht vorbei sind, nach Beginn sortiert. Ganztägige zuerst. */
    fun alsNaechstes(termine: List<Termin>, jetzt: ZonedDateTime, max: Int = 5): List<Termin> =
        termine
            .filter { it.ende.isAfter(jetzt) }
            .sortedWith(compareByDescending<Termin> { it.ganztags }.thenBy { it.beginn })
            .take(max)

    /** Kurze Zeitangabe für die Liste: „ganztags“, „18:00“ oder „Mo 14:00“ für spätere Tage. */
    fun zeitText(termin: Termin, heute: LocalDate): String {
        val tag = termin.beginn.toLocalDate()
        if (termin.ganztags) return if (tag == heute) "ganztags" else wochentag(tag)
        val uhrzeit = "%02d:%02d".format(termin.beginn.hour, termin.beginn.minute)
        return if (tag == heute) uhrzeit else "${wochentag(tag)} $uhrzeit"
    }

    /** Gruß nach Tageszeit. */
    fun gruss(zeit: LocalTime): String = when (zeit.hour) {
        in 5..10 -> "Guten Morgen"
        in 11..17 -> "Guten Tag"
        else -> "Guten Abend"
    }

    private fun wochentag(tag: LocalDate): String =
        listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")[tag.dayOfWeek.value - 1]

    /** Ganztagstermine speichert Android in UTC; für die Anzeige zählt das Datum, nicht die Zone. */
    fun zeitpunkt(millis: Long, ganztags: Boolean, zone: ZoneId): ZonedDateTime =
        if (ganztags) {
            Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate().atStartOfDay(zone)
        } else {
            Instant.ofEpochMilli(millis).atZone(zone)
        }
}
