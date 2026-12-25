package at.lukas.sbhome.leseliste

import java.time.LocalDate
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import at.lukas.sbhome.core.daten.Zusammenfuehrung
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

private const val VIDEO_STAND =
    "CREATE TABLE IF NOT EXISTS video_stand (eintrag TEXT PRIMARY KEY, sekunden REAL NOT NULL, dauer REAL NOT NULL)"

/**
 * Speicher der Leseliste am Handy (eingebautes SQLite). Die App liest und schreibt nur hier;
 * der Abgleich bringt Änderungen später zum Heimserver und holt dessen Stand.
 */
class LeseSpeicher private constructor(context: Context) :
    SQLiteOpenHelper(context, "leseliste.db", null, 5) {

    private val _stand = MutableStateFlow(0)

    /** Zählt bei jeder Änderung hoch, damit Seiten neu lesen. */
    val stand: StateFlow<Int> = _stand

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE eintraege (
                id TEXT PRIMARY KEY, url TEXT NOT NULL, titel TEXT NOT NULL, seite TEXT NOT NULL,
                art TEXT NOT NULL, kategorie TEXT NOT NULL, status TEXT NOT NULL, wiedervorlage TEXT NOT NULL,
                gespeichert TEXT NOT NULL, neu INTEGER NOT NULL, offen INTEGER NOT NULL, titel_vorlaeufig INTEGER NOT NULL,
                fertig_am TEXT NOT NULL DEFAULT '')""",
        )
        db.execSQL(
            """CREATE TABLE notizen (
                id TEXT PRIMARY KEY, eintrag TEXT NOT NULL UNIQUE, zitate TEXT NOT NULL, gedanke TEXT NOT NULL,
                neu INTEGER NOT NULL, offen INTEGER NOT NULL)""",
        )
        db.execSQL(
            """CREATE TABLE artikel (eintrag TEXT PRIMARY KEY, absaetze TEXT NOT NULL, html TEXT NOT NULL DEFAULT '',
                woerter INTEGER NOT NULL DEFAULT 0, fortschritt REAL NOT NULL DEFAULT 0)""",
        )
        db.execSQL("CREATE TABLE meta (schluessel TEXT PRIMARY KEY, wert TEXT NOT NULL)")
        db.execSQL(VIDEO_STAND)
    }

    override fun onUpgrade(db: SQLiteDatabase, alt: Int, neu: Int) {
        // Version 2: Artikel auch als HTML. Ältere Artikel behalten ihre Absätze und werden neu geholt.
        if (alt < 2) db.execSQL("ALTER TABLE artikel ADD COLUMN html TEXT NOT NULL DEFAULT ''")
        // Version 3: Wörter (für die Lesedauer) und Lesefortschritt, nur am Handy
        if (alt < 3) {
            db.execSQL("ALTER TABLE artikel ADD COLUMN woerter INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE artikel ADD COLUMN fortschritt REAL NOT NULL DEFAULT 0")
        }
        // Version 4: wo ein Video steht (Sekunden) und wie lang es ist, nur am Handy
        if (alt < 4) db.execSQL(VIDEO_STAND)
        // Version 5: wann etwas fertig gelesen oder geschaut war, nur am Handy
        if (alt < 5) db.execSQL("ALTER TABLE eintraege ADD COLUMN fertig_am TEXT NOT NULL DEFAULT ''")
    }

    private fun geaendert() { _stand.value++ }

    // ---------- Einträge ----------

    suspend fun eintraege(): List<Eintrag> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT * FROM eintraege", null).use { c ->
            buildList { while (c.moveToNext()) add(eintragAus(c)) }
        }
    }

    suspend fun eintrag(id: String): Eintrag? = withContext(Dispatchers.IO) { gemerkt(readableDatabase, id) }

    private fun gemerkt(db: SQLiteDatabase, id: String): Eintrag? =
        db.rawQuery("SELECT * FROM eintraege WHERE id = ?", arrayOf(id)).use { c -> if (c.moveToFirst()) eintragAus(c) else null }

    suspend fun eintragNachUrl(url: String): Eintrag? = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT * FROM eintraege WHERE url = ?", arrayOf(url)).use { c ->
            if (c.moveToFirst()) eintragAus(c) else null
        }
    }

    /** Speichert eine Änderung am Handy und merkt sie für den Abgleich vor. */
    suspend fun eintragAendern(e: Eintrag) = withContext(Dispatchers.IO) {
        writableDatabase.insertWithOnConflict("eintraege", null, werte(LeseLogik.mitFertigTag(e.copy(offen = true), gemerkt(writableDatabase, e.id), LocalDate.now())), SQLiteDatabase.CONFLICT_REPLACE)
        geaendert()
    }

    /** Übernimmt den Stand vom Heimserver. */
    suspend fun eintraegeUebernehmen(z: Zusammenfuehrung<Eintrag>) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            z.speichern.map { LeseLogik.mitFertigTag(it, gemerkt(db, it.id), LocalDate.now()) }.forEach {
                db.insertWithOnConflict("eintraege", null, werte(it.copy(neu = false, offen = false, titelVorlaeufig = false)), SQLiteDatabase.CONFLICT_REPLACE)
            }
            z.loeschen.forEach { db.delete("eintraege", "id = ?", arrayOf(it)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        geaendert()
    }

    /** Der Server hat den Eintrag abgelehnt (gleiche Adresse unter anderer Id, oder dort gelöscht): am Handy entfernen. */
    suspend fun eintragErsetzen(alteId: String) = withContext(Dispatchers.IO) {
        writableDatabase.delete("eintraege", "id = ?", arrayOf(alteId))
        geaendert()
    }

    /** Löscht einen Eintrag am Handy samt Notiz und gespeichertem Artikel. Gibt die Id der Notiz zurück, falls es eine gab. */
    suspend fun eintragLoeschen(id: String): String? = withContext(Dispatchers.IO) {
        val db = writableDatabase
        val notiz = db.rawQuery("SELECT id FROM notizen WHERE eintrag = ?", arrayOf(id)).use { c -> if (c.moveToFirst()) c.getString(0) else null }
        db.beginTransaction()
        try {
            db.delete("notizen", "eintrag = ?", arrayOf(id))
            db.delete("artikel", "eintrag = ?", arrayOf(id))
            db.delete("video_stand", "eintrag = ?", arrayOf(id))
            db.delete("eintraege", "id = ?", arrayOf(id))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        geaendert()
        notiz
    }

    private fun eintragAus(c: Cursor) = Eintrag(
        id = c.text("id"), url = c.text("url"), titel = c.text("titel"), seite = c.text("seite"),
        art = c.text("art"), kategorie = c.text("kategorie"), status = c.text("status"),
        wiedervorlage = c.text("wiedervorlage"), gespeichert = c.text("gespeichert"),
        neu = c.zahl("neu") == 1, offen = c.zahl("offen") == 1, titelVorlaeufig = c.zahl("titel_vorlaeufig") == 1,
        fertigAm = c.text("fertig_am"),
    )

    private fun werte(e: Eintrag) = ContentValues().apply {
        put("id", e.id); put("url", e.url); put("titel", e.titel); put("seite", e.seite)
        put("art", e.art); put("kategorie", e.kategorie); put("status", e.status)
        put("wiedervorlage", e.wiedervorlage); put("gespeichert", e.gespeichert)
        put("neu", if (e.neu) 1 else 0); put("offen", if (e.offen) 1 else 0)
        put("titel_vorlaeufig", if (e.titelVorlaeufig) 1 else 0)
        put("fertig_am", e.fertigAm)
    }

    // ---------- Notizen ----------

    suspend fun notizen(): List<Notiz> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT * FROM notizen", null).use { c ->
            buildList { while (c.moveToNext()) add(notizAus(c)) }
        }
    }

    suspend fun notizZu(eintrag: String): Notiz? = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT * FROM notizen WHERE eintrag = ?", arrayOf(eintrag)).use { c ->
            if (c.moveToFirst()) notizAus(c) else null
        }
    }

    suspend fun notizAendern(n: Notiz) = withContext(Dispatchers.IO) {
        writableDatabase.insertWithOnConflict("notizen", null, werte(n.copy(offen = true)), SQLiteDatabase.CONFLICT_REPLACE)
        geaendert()
    }

    suspend fun notizenUebernehmen(z: Zusammenfuehrung<Notiz>) = withContext(Dispatchers.IO) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            z.speichern.forEach {
                db.insertWithOnConflict("notizen", null, werte(it.copy(neu = false, offen = false)), SQLiteDatabase.CONFLICT_REPLACE)
            }
            z.loeschen.forEach { db.delete("notizen", "id = ?", arrayOf(it)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        geaendert()
    }

    /** Der Server hat die Notiz abgelehnt: am Handy entfernen, beim Holen kommt sein Stand. */
    suspend fun notizEntfernen(id: String) = withContext(Dispatchers.IO) {
        writableDatabase.delete("notizen", "id = ?", arrayOf(id))
        geaendert()
    }

    private fun notizAus(c: Cursor) = Notiz(
        id = c.text("id"), eintrag = c.text("eintrag"), zitate = LeseLogik.zitateLesen(c.text("zitate")),
        gedanke = c.text("gedanke"), neu = c.zahl("neu") == 1, offen = c.zahl("offen") == 1,
    )

    private fun werte(n: Notiz) = ContentValues().apply {
        put("id", n.id); put("eintrag", n.eintrag); put("zitate", LeseLogik.zitateText(n.zitate))
        put("gedanke", n.gedanke); put("neu", if (n.neu) 1 else 0); put("offen", if (n.offen) 1 else 0)
    }

    // ---------- Artikel für die Leseansicht ----------

    /** Einträge, deren gespeicherter Artikel den Text enthält (Groß/klein nur bei a–z egal). */
    suspend fun artikelSuchen(frage: String): Set<String> = withContext(Dispatchers.IO) {
        val muster = "%" + frage.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
        readableDatabase.rawQuery("SELECT eintrag FROM artikel WHERE absaetze LIKE ? ESCAPE '\\'", arrayOf(muster)).use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(0)) }
        }
    }

    /** Der gespeicherte Artikel; bei älteren ist [Artikel.html] leer, dann gibt es nur Absätze. */
    suspend fun artikel(eintrag: String): Artikel? = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT absaetze, html FROM artikel WHERE eintrag = ?", arrayOf(eintrag)).use { c ->
            if (!c.moveToFirst()) return@use null
            val absaetze = runCatching { LeseLogik.absaetzeLesen(c.getString(0)) }.getOrNull() ?: return@use null
            Artikel(c.getString(1).orEmpty(), absaetze)
        }
    }

    suspend fun artikelSpeichern(eintrag: String, artikel: Artikel) = withContext(Dispatchers.IO) {
        val v = ContentValues().apply {
            put("eintrag", eintrag)
            put("absaetze", LeseLogik.absaetzeText(artikel.absaetze))
            put("html", artikel.html)
            put("woerter", LeseLogik.woerter(artikel.absaetze))
        }
        writableDatabase.insertWithOnConflict("artikel", null, v, SQLiteDatabase.CONFLICT_REPLACE)
        Unit
    }

    /** Wörter und Fortschritt je Eintrag mit gespeichertem Artikel, für die Liste. */
    suspend fun artikelInfos(): Map<String, ArtikelInfo> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT eintrag, woerter, fortschritt, absaetze FROM artikel", null).use { c ->
            buildMap {
                while (c.moveToNext()) {
                    // Ältere Artikel haben noch keine Wortzahl: einmal aus den Absätzen zählen
                    val woerter = c.getInt(1).takeIf { it > 0 }
                        ?: runCatching { LeseLogik.woerter(LeseLogik.absaetzeLesen(c.getString(3))) }.getOrDefault(0)
                    put(c.getString(0), ArtikelInfo(woerter, c.getFloat(2)))
                }
            }
        }
    }

    /** Lesefortschritt 0..1 merken. Ohne Neu-Lesen der Liste, das passiert beim Schließen. */
    suspend fun fortschrittSetzen(eintrag: String, anteil: Float) = withContext(Dispatchers.IO) {
        val v = ContentValues().apply { put("fortschritt", anteil.coerceIn(0f, 1f)) }
        writableDatabase.update("artikel", v, "eintrag = ?", arrayOf(eintrag))
        Unit
    }

    suspend fun fortschritt(eintrag: String): Float = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT fortschritt FROM artikel WHERE eintrag = ?", arrayOf(eintrag)).use { c ->
            if (c.moveToFirst()) c.getFloat(0) else 0f
        }
    }

    // ---------- Videos ----------

    suspend fun videoStaende(): Map<String, VideoStand> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT eintrag, sekunden, dauer FROM video_stand", null).use { c ->
            buildMap { while (c.moveToNext()) put(c.getString(0), VideoStand(c.getDouble(1), c.getDouble(2))) }
        }
    }

    suspend fun videoStand(eintrag: String): VideoStand? = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT sekunden, dauer FROM video_stand WHERE eintrag = ?", arrayOf(eintrag)).use { c ->
            if (c.moveToFirst()) VideoStand(c.getDouble(0), c.getDouble(1)) else null
        }
    }

    /** Merkt die Stelle. Eine unbekannte Dauer (0) überschreibt keine bekannte. */
    suspend fun videoStandSetzen(eintrag: String, stand: VideoStand) = withContext(Dispatchers.IO) {
        val alt = videoStand(eintrag)
        val v = ContentValues().apply {
            put("eintrag", eintrag)
            put("sekunden", stand.sekunden.coerceAtLeast(0.0))
            put("dauer", if (stand.dauer > 0) stand.dauer else alt?.dauer ?: 0.0)
        }
        writableDatabase.insertWithOnConflict("video_stand", null, v, SQLiteDatabase.CONFLICT_REPLACE)
        Unit
    }

    /** Liste neu lesen lassen (nach dem Lesen, wegen des Fortschritts). */
    fun neuAnzeigen() = geaendert()

    /** Einträge mit Artikel als HTML (ältere ohne HTML zählen nicht, damit sie neu geholt werden). */
    suspend fun artikelIds(): Set<String> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT eintrag FROM artikel WHERE html != ''", null).use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(0)) }
        }
    }

    // ---------- Merkzettel ----------

    suspend fun meta(schluessel: String): String? = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT wert FROM meta WHERE schluessel = ?", arrayOf(schluessel)).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }

    suspend fun metaSetzen(schluessel: String, wert: String) = withContext(Dispatchers.IO) {
        val v = ContentValues().apply { put("schluessel", schluessel); put("wert", wert) }
        writableDatabase.insertWithOnConflict("meta", null, v, SQLiteDatabase.CONFLICT_REPLACE)
        geaendert()
    }

    /** Beim Abmelden: alles am Handy vergessen. */
    suspend fun leeren() = withContext(Dispatchers.IO) {
        val db = writableDatabase
        listOf("eintraege", "notizen", "artikel", "meta", "video_stand").forEach { db.delete(it, null, null) }
        geaendert()
    }

    private fun Cursor.text(spalte: String): String = getString(getColumnIndexOrThrow(spalte)) ?: ""
    private fun Cursor.zahl(spalte: String): Int = getInt(getColumnIndexOrThrow(spalte))

    companion object {
        @Volatile private var instanz: LeseSpeicher? = null

        fun von(context: Context): LeseSpeicher =
            instanz ?: synchronized(this) {
                instanz ?: LeseSpeicher(context.applicationContext).also { instanz = it }
            }
    }
}
