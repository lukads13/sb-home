package at.lukas.sbhome.kalender

import java.time.temporal.ChronoUnit
import java.time.Duration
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

    /**
     * Der Tag in zwei kurzen Zeilen für den Kopf von „Heute“, z. B. „Frei bis 14:30“ und „noch 4 Stunden“.
     * Ganztägige Termine belegen den Tag nicht.
     */
    fun stand(termine: List<Termin>, jetzt: ZonedDateTime): Pair<String, String> {
        val heute = termine.filter { !it.ganztags && it.beginn.toLocalDate() <= jetzt.toLocalDate() && it.ende.isAfter(jetzt.toLocalDate().atStartOfDay(jetzt.zone)) }
        val laeuft = heute.filter { !it.beginn.isAfter(jetzt) && it.ende.isAfter(jetzt) }.minByOrNull { it.ende }
        if (laeuft != null) return laeuft.titel to "bis ${uhr(laeuft.ende)}"
        val naechster = heute.filter { it.beginn.isAfter(jetzt) }.minByOrNull { it.beginn }
            ?: return if (heute.isEmpty()) "Heute frei" to "keine Termine" else "Ab jetzt frei" to "keine Termine mehr"
        return "Frei bis ${uhr(naechster.beginn)}" to dauer(Duration.between(jetzt, naechster.beginn).toMinutes())
    }

    /** Der nächste Termin mit Uhrzeit, der noch nicht begonnen hat. */
    fun naechster(termine: List<Termin>, jetzt: ZonedDateTime): Termin? =
        termine.filter { !it.ganztags && it.beginn.isAfter(jetzt) }.minByOrNull { it.beginn }

    /** „in 2 Stunden“, „morgen, 12:00“ oder „Mo, 18:30“. */
    fun wannText(t: Termin, jetzt: ZonedDateTime): String = when (val tage = ChronoUnit.DAYS.between(jetzt.toLocalDate(), t.beginn.toLocalDate())) {
        0L -> dauer(Duration.between(jetzt, t.beginn).toMinutes()).replace("noch ", "in ")
        1L -> "morgen, ${uhr(t.beginn)}"
        else -> if (tage < 7) "${KURZTAGE[t.beginn.dayOfWeek.value - 1]}, ${uhr(t.beginn)}" else "${t.beginn.dayOfMonth}.${t.beginn.monthValue}., ${uhr(t.beginn)}"
    }

    private val KURZTAGE = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")

    private fun uhr(z: ZonedDateTime) = "%02d:%02d".format(z.hour, z.minute)

    private fun dauer(minuten: Long): String {
        if (minuten < 1) return "gleich"
        if (minuten < 60) return if (minuten == 1L) "noch 1 Minute" else "noch $minuten Minuten"
        val stunden = (minuten + 30) / 60
        return if (stunden == 1L) "noch 1 Stunde" else "noch $stunden Stunden"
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
