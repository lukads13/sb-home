package at.lukas.sbhome.core.daten

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Änderungen, die noch zum Heimserver müssen, für alle Module. Ein Modul speichert zuerst in seinem
 * eigenen Speicher am Handy und legt die Änderung hier ab; gesendet wird zentral beim Abgleich.
 */
class Warteschlange private constructor(context: Context) :
    SQLiteOpenHelper(context, "heimserver.db", null, 1) {

    private val sperre = Mutex()
    private val _anzahl = MutableStateFlow(0)

    /** Wie viele Änderungen noch warten, über alle Module. */
    val anzahl: StateFlow<Int> = _anzahl

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE ausstehend (
                nr INTEGER PRIMARY KEY AUTOINCREMENT, sammlung TEXT NOT NULL, id TEXT NOT NULL,
                art TEXT NOT NULL, felder TEXT NOT NULL, version INTEGER NOT NULL, UNIQUE(sammlung, id))""",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, alt: Int, neu: Int) = Unit

    /** Legt eine Änderung ab und fasst sie mit einer schon wartenden am selben Datensatz zusammen. */
    suspend fun ablegen(sammlung: String, id: String, art: Art, felder: JsonObject = JsonObject(emptyMap())) =
        schreiben {
            val alt = eine(sammlung, id)
            val neu = AbgleichLogik.zusammenfassen(alt?.let { it.art to it.felder }, art, felder)
            when {
                neu == null -> writableDatabase.delete("ausstehend", "nr = ?", arrayOf(alt!!.nr.toString()))
                alt == null -> writableDatabase.insert("ausstehend", null, werte(sammlung, id, neu.first, neu.second, 0))
                else -> writableDatabase.update(
                    "ausstehend", werte(sammlung, id, neu.first, neu.second, alt.version + 1), "nr = ?", arrayOf(alt.nr.toString()),
                )
            }
            Unit
        }

    /** Alle wartenden Änderungen in der Reihenfolge, in der sie entstanden sind. */
    suspend fun alle(): List<Aenderung> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT * FROM ausstehend ORDER BY nr", null).use { c ->
            buildList { while (c.moveToNext()) add(aus(c)) }
        }
    }

    /** Ids einer Sammlung, die noch warten. Die schützt ein Modul beim Zusammenführen. */
    suspend fun wartend(sammlung: String): Set<String> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT id FROM ausstehend WHERE sammlung = ?", arrayOf(sammlung)).use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(0)) }
        }
    }

    /**
     * Nach dem Senden: Entfernt die Änderung, wenn sie seither unverändert ist. Wurde sie inzwischen
     * erweitert, bleibt sie, aber als Ändern, denn angelegt ist der Datensatz jetzt.
     */
    suspend fun erledigt(gesendet: Aenderung) = schreiben {
        val jetzt = eine(gesendet.sammlung, gesendet.id) ?: return@schreiben
        if (jetzt.version == gesendet.version) {
            writableDatabase.delete("ausstehend", "nr = ?", arrayOf(jetzt.nr.toString()))
        } else if (jetzt.art == Art.Anlegen) {
            writableDatabase.update("ausstehend", ContentValues().apply { put("art", Art.Aendern.name) }, "nr = ?", arrayOf(jetzt.nr.toString()))
        }
    }

    /** Vergisst wartende Änderungen, z. B. beim Abmelden eines Moduls (nur dessen Sammlungen) oder Profilwechsel (alle). */
    suspend fun leeren(sammlungen: Collection<String>? = null) = schreiben {
        if (sammlungen == null) {
            writableDatabase.delete("ausstehend", null, null)
        } else {
            sammlungen.forEach { writableDatabase.delete("ausstehend", "sammlung = ?", arrayOf(it)) }
        }
    }

    private suspend fun <T> schreiben(block: () -> T): T = withContext(Dispatchers.IO) {
        sperre.withLock {
            val ergebnis = block()
            _anzahl.value = zaehlen()
            ergebnis
        }
    }

    private fun zaehlen(): Int =
        readableDatabase.rawQuery("SELECT COUNT(*) FROM ausstehend", null).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    private fun eine(sammlung: String, id: String): Aenderung? =
        readableDatabase.rawQuery("SELECT * FROM ausstehend WHERE sammlung = ? AND id = ?", arrayOf(sammlung, id)).use { c ->
            if (c.moveToFirst()) aus(c) else null
        }

    private fun aus(c: Cursor) = Aenderung(
        nr = c.getLong(c.getColumnIndexOrThrow("nr")),
        sammlung = c.getString(c.getColumnIndexOrThrow("sammlung")),
        id = c.getString(c.getColumnIndexOrThrow("id")),
        art = Art.valueOf(c.getString(c.getColumnIndexOrThrow("art"))),
        felder = Json.parseToJsonElement(c.getString(c.getColumnIndexOrThrow("felder"))) as JsonObject,
        version = c.getInt(c.getColumnIndexOrThrow("version")),
    )

    private fun werte(sammlung: String, id: String, art: Art, felder: JsonObject, version: Int) = ContentValues().apply {
        put("sammlung", sammlung); put("id", id); put("art", art.name); put("felder", felder.toString()); put("version", version)
    }

    companion object {
        @Volatile private var instanz: Warteschlange? = null

        fun von(context: Context): Warteschlange =
            instanz ?: synchronized(this) {
                instanz ?: Warteschlange(context.applicationContext).also {
                    instanz = it
                    it._anzahl.value = it.zaehlen()
                }
            }
    }
}
