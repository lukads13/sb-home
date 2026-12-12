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

/**
 * Liest Termine aus dem Kalender-Speicher von Android. Der Google Kalender ist dort schon
 * synchronisiert, deshalb braucht die App weder Google-Login noch API-Schlüssel.
 */
class KalenderQuelle(private val context: Context) {

    fun hatErlaubnis(): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Termine von heute 0 Uhr bis Ende des Tages `tage` Tage später, nur sichtbare Kalender. */
    suspend fun termine(heute: LocalDate, tage: Long = 2, zone: ZoneId = ZoneId.systemDefault()): List<Termin> =
        withContext(Dispatchers.IO) {
            if (!hatErlaubnis()) return@withContext emptyList()
            val von = heute.atStartOfDay(zone).toInstant().toEpochMilli()
            val bis = heute.plusDays(tage).atStartOfDay(zone).toInstant().toEpochMilli()
            val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
                ContentUris.appendId(it, von)
                ContentUris.appendId(it, bis)
            }.build()
            val spalten = arrayOf(
                CalendarContract.Instances.EVENT_ID,
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
                CalendarContract.Instances.CALENDAR_DISPLAY_NAME,
            )
            val ergebnis = mutableListOf<Termin>()
            context.contentResolver.query(
                uri,
                spalten,
                "${CalendarContract.Instances.VISIBLE} = 1",
                null,
                "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val ganztags = c.getInt(4) == 1
                    ergebnis += Termin(
                        id = c.getLong(0),
                        titel = c.getString(1)?.takeIf { it.isNotBlank() } ?: "(ohne Titel)",
                        beginn = KalenderLogik.zeitpunkt(c.getLong(2), ganztags, zone),
                        ende = KalenderLogik.zeitpunkt(c.getLong(3), ganztags, zone),
                        ganztags = ganztags,
                        kalender = c.getString(5).orEmpty(),
                    )
                }
            }
            ergebnis
        }
}
