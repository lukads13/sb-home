package at.lukas.sbhome.kalender

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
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

    /**
     * Details zu einem Termin. `beginnMs` und `endeMs` gehören zum Vorkommen, das angetippt wurde
     * (bei wiederkehrenden Terminen sonst nicht eindeutig). null = Termin gibt es nicht mehr.
     */
    suspend fun details(id: Long, beginnMs: Long, endeMs: Long, zone: ZoneId = ZoneId.systemDefault()): TerminDetails? =
        withContext(Dispatchers.IO) {
            if (!hatErlaubnis()) return@withContext null
            val spalten = arrayOf(
                CalendarContract.Events.TITLE,
                CalendarContract.Events.EVENT_LOCATION,
                CalendarContract.Events.DESCRIPTION,
                CalendarContract.Events.CALENDAR_ID,
                CalendarContract.Events.RRULE,
                CalendarContract.Events.RDATE,
                CalendarContract.Events.ALL_DAY,
                CalendarContract.Events.DISPLAY_COLOR,
                CalendarContract.Events.CALENDAR_DISPLAY_NAME,
                CalendarContract.Events.CALENDAR_ACCESS_LEVEL,
                CalendarContract.Events._SYNC_ID,
            )
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id)
            val details = context.contentResolver.query(uri, spalten, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return@use null
                val ganztags = c.getInt(6) == 1
                TerminDetails(
                    termin = Termin(
                        id = id,
                        titel = c.getString(0)?.takeIf { it.isNotBlank() } ?: "(ohne Titel)",
                        beginn = KalenderLogik.zeitpunkt(beginnMs, ganztags, zone),
                        ende = KalenderLogik.zeitpunkt(endeMs, ganztags, zone),
                        ganztags = ganztags,
                        kalender = c.getString(8).orEmpty(),
                        kalenderId = c.getLong(3),
                        farbe = if (c.isNull(7)) null else c.getInt(7),
                        ort = c.getString(1).orEmpty(),
                    ),
                    beschreibung = c.getString(2).orEmpty().trim(),
                    wiederkehrend = !c.getString(4).isNullOrBlank() || !c.getString(5).isNullOrBlank(),
                    erinnerungen = emptyList(),
                    schreibbar = c.getInt(9) >= CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR,
                    syncId = c.getString(10),
                )
            } ?: return@withContext null
            val erinnerungen = mutableListOf<Int>()
            context.contentResolver.query(
                CalendarContract.Reminders.CONTENT_URI,
                arrayOf(CalendarContract.Reminders.MINUTES),
                "${CalendarContract.Reminders.EVENT_ID} = ?",
                arrayOf(id.toString()),
                "${CalendarContract.Reminders.MINUTES} ASC",
            )?.use { c -> while (c.moveToNext()) erinnerungen += c.getInt(0) }
            details.copy(erinnerungen = erinnerungen.distinct())
        }

    /** Zu angehefteten Schlüsseln ([TerminPin]) das nächste Vorkommen ab heute, höchstens gut ein Jahr voraus. */
    suspend fun angeheftete(schluessel: Set<String>, heute: LocalDate): Map<String, Termin> {
        if (schluessel.isEmpty() || !hatErlaubnis()) return emptyMap()
        val ids = withContext(Dispatchers.IO) {
            schluessel.mapNotNull { s -> TerminPin.syncId(s)?.let { s to eventIds(it) } }.toMap()
        }
        val termine = termine(heute, heute.plusDays(400), emptySet()).sortedBy { it.beginn }
        return schluessel.mapNotNull { s ->
            termine.firstOrNull { t -> ids[s]?.contains(t.id) ?: TerminPin.passt(s, t) }?.let { s to it }
        }.toMap()
    }

    /** Alles für die Suche: ein Jahr zurück und gut ein Jahr voraus, von jedem Termin nur ein Vorkommen. */
    suspend fun fuerSuche(heute: LocalDate): List<TerminFund> {
        val je = SuchLogik.jeTermin(termine(heute.minusDays(365), heute.plusDays(400), emptySet()), heute)
        val kennung = withContext(Dispatchers.IO) {
            if (!hatErlaubnis()) return@withContext emptyMap()
            context.contentResolver.query(CalendarContract.Events.CONTENT_URI, arrayOf(CalendarContract.Events._ID, CalendarContract.Events._SYNC_ID), null, null, null)
                ?.use { c -> buildMap { while (c.moveToNext()) c.getString(1)?.let { put(c.getLong(0), it) } } }.orEmpty()
        }
        return je.map { TerminFund(TerminPin.schluessel(it, kennung[it.id]), it) }
    }

    private fun eventIds(syncId: String): Set<Long> = context.contentResolver.query(
        CalendarContract.Events.CONTENT_URI, arrayOf(CalendarContract.Events._ID),
        "${CalendarContract.Events._SYNC_ID} = ? AND ${CalendarContract.Events.DELETED} = 0", arrayOf(syncId), null,
    )?.use { c -> buildSet { while (c.moveToNext()) add(c.getLong(0)) } }.orEmpty()

    fun darfSchreiben(): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /**
     * Legt einen Termin an (`id` = null) oder ändert ihn. Android gleicht die Änderung selbst mit Google ab.
     * Wiederkehrende Termine ändert das Modul nicht, das bleibt der Google-Kalender-App.
     */
    suspend fun speichern(e: TerminEingabe, id: Long?, zone: ZoneId = ZoneId.systemDefault()): Long =
        withContext(Dispatchers.IO) {
            val (von, bis, tz) = e.fuerSpeicher(zone)
            val werte = ContentValues().apply {
                put(CalendarContract.Events.TITLE, e.titel.trim())
                put(CalendarContract.Events.DTSTART, von)
                put(CalendarContract.Events.DTEND, bis)
                put(CalendarContract.Events.EVENT_TIMEZONE, tz)
                put(CalendarContract.Events.ALL_DAY, if (e.ganztags) 1 else 0)
                put(CalendarContract.Events.EVENT_LOCATION, e.ort.trim())
                put(CalendarContract.Events.DESCRIPTION, e.beschreibung.trim())
                put(CalendarContract.Events.CALENDAR_ID, requireNotNull(e.kalenderId))
                put(CalendarContract.Events.HAS_ALARM, if (e.erinnerung != null) 1 else 0)
            }
            val r = context.contentResolver
            val eventId = if (id == null) {
                val uri = requireNotNull(r.insert(CalendarContract.Events.CONTENT_URI, werte)) { "Termin konnte nicht angelegt werden" }
                ContentUris.parseId(uri)
            } else {
                r.update(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id), werte, null, null)
                r.delete(CalendarContract.Reminders.CONTENT_URI, "${CalendarContract.Reminders.EVENT_ID} = ?", arrayOf(id.toString()))
                id
            }
            e.erinnerung?.let { minuten ->
                r.insert(CalendarContract.Reminders.CONTENT_URI, ContentValues().apply {
                    put(CalendarContract.Reminders.EVENT_ID, eventId)
                    put(CalendarContract.Reminders.MINUTES, minuten)
                    put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                })
            }
            eventId
        }

    suspend fun loeschen(id: Long) = withContext(Dispatchers.IO) {
        context.contentResolver.delete(ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id), null, null)
    }
}
