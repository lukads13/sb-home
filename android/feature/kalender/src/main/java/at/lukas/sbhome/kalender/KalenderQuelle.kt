package at.lukas.sbhome.kalender

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/** Ein Kalender am Handy, z. B. ein Google-Kalender. `farbe` als ARGB. */
data class KalenderInfo(
    val id: Long,
    val name: String,
    val konto: String,
    val farbe: Int,
    val schreibbar: Boolean,
)

/**
 * Liest Termine aus dem Kalender-Speicher von Android. Der Google Kalender ist dort schon
 * synchronisiert, deshalb braucht die App weder Google-Login noch API-Schlüssel.
 */
class KalenderQuelle(private val context: Context) {

    fun hatErlaubnis(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Termine von heute 0 Uhr bis Ende des Tages `tage` Tage später, nur sichtbare Kalender. */
    suspend fun termine(heute: LocalDate, tage: Long = 2, zone: ZoneId = ZoneId.systemDefault()): List<Termin> =
        termine(heute, heute.plusDays(tage), emptySet(), zone)

    /**
     * Termine, die zwischen `von` 0 Uhr und `bis` 0 Uhr liegen (auch teilweise), ohne die Kalender in `aus`.
     * Nur Kalender, die am Handy als sichtbar eingestellt sind.
     */
    suspend fun termine(von: LocalDate, bis: LocalDate, aus: Set<Long>, zone: ZoneId = ZoneId.systemDefault()): List<Termin> =
        withContext(Dispatchers.IO) {
            if (!hatErlaubnis()) return@withContext emptyList()
            // Ganztägige Termine liegen in UTC; einen Tag Rand auf beiden Seiten, gefiltert wird danach.
            val vonMs = von.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val bisMs = bis.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
                ContentUris.appendId(it, vonMs)
                ContentUris.appendId(it, bisMs)
            }.build()
            val spalten = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
                CalendarContract.Instances.CALENDAR_ID,
                CalendarContract.Instances.DISPLAY_COLOR,
                CalendarContract.Instances.EVENT_LOCATION,
            )
            val start = von.atStartOfDay(zone)
            val ende = bis.atStartOfDay(zone)
            val ergebnis = mutableListOf<Termin>()
            context.contentResolver.query(
                uri,
                spalten,
                "${CalendarContract.Instances.VISIBLE} = 1",
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val kalenderId = c.getLong(6)
                    if (kalenderId in aus) continue
                    val ganztags = c.getInt(4) == 1
                    val t = Termin(
                        id = c.getLong(0),
                        titel = c.getString(1)?.takeIf { it.isNotBlank() } ?: "(ohne Titel)",
                        beginn = KalenderLogik.zeitpunkt(c.getLong(2), ganztags, zone),
                        ende = KalenderLogik.zeitpunkt(c.getLong(3), ganztags, zone),
                        ganztags = ganztags,
                        kalender = c.getString(5).orEmpty(),
                        kalenderId = kalenderId,
                        farbe = if (c.isNull(7)) null else c.getInt(7),
                        ort = c.getString(8).orEmpty(),
                    )
                    if (t.beginn.isBefore(ende) && (t.ende.isAfter(start) || t.ende == t.beginn && !t.beginn.isBefore(start))) ergebnis += t
                }
            }
            ergebnis
        }

    /** Alle Kalender am Handy, die synchronisiert werden, nach Konto und Name sortiert. */
    suspend fun kalender(): List<KalenderInfo> = withContext(Dispatchers.IO) {
        if (!hatErlaubnis()) return@withContext emptyList()
        val spalten = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.CALENDAR_COLOR,
            CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL,
            CalendarContract.Calendars.VISIBLE,
        )
        val liste = mutableListOf<KalenderInfo>()
        context.contentResolver.query(
            CalendarContract.Calendars.CONTENT_URI,
            spalten,
            "${CalendarContract.Calendars.SYNC_EVENTS} = 1",
            null,
            null,
        )?.use { c ->
            while (c.moveToNext()) {
                if (c.getInt(5) != 1) continue
                liste += KalenderInfo(
                    id = c.getLong(0),
                    name = c.getString(1).orEmpty(),
                    konto = c.getString(2).orEmpty(),
                    farbe = c.getInt(3),
                    schreibbar = c.getInt(4) >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR,
                )
            }
        }
        liste.sortedWith(compareBy({ it.konto }, { it.name.lowercase() }))
    }
}
