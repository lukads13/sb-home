package at.lukas.sbhome.todo

import android.content.ContentValues
import android.content.Context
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

/** Was am Handy liegt. */
data class TodoStand(
    val listen: List<Liste> = emptyList(),
    val aufgaben: List<Aufgabe> = emptyList(),
    val geladen: Boolean = false,
    val meinTag: List<MeinTagEintrag> = emptyList(),
)

/**
 * Speicher am Handy (eingebautes SQLite). Jeder Datensatz liegt als JSON, so wie am Heimserver,
 * damit neue Felder keinen Umbau der Tabelle brauchen. Senden macht die Warteschlange in core.
 */
class TodoSpeicher private constructor(context: Context) : SQLiteOpenHelper(context, "todo.db", null, 1) {
    private val sperre = Mutex()
    private val _stand = MutableStateFlow(TodoStand())
    val stand: StateFlow<TodoStand> = _stand

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE datensatz (sammlung TEXT NOT NULL, id TEXT NOT NULL, json TEXT NOT NULL, PRIMARY KEY (sammlung, id))")
        db.execSQL("CREATE TABLE meta (schluessel TEXT PRIMARY KEY, wert TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, alt: Int, neu: Int) = Unit

    /** Liest den Stand neu, z. B. beim ersten Öffnen. */
    suspend fun laden() = schreiben { }

    suspend fun roh(sammlung: String, id: String): JsonObject? = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT json FROM datensatz WHERE sammlung = ? AND id = ?", arrayOf(sammlung, id)).use { c ->
            if (c.moveToFirst()) Json.parseToJsonElement(c.getString(0)) as JsonObject else null
        }
    }

    suspend fun ids(sammlung: String): Set<String> = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT id FROM datensatz WHERE sammlung = ?", arrayOf(sammlung)).use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(0)) }
        }
    }

    /** Speichert Datensätze (mit Id im JSON) und löscht andere, in einem Schritt. */
    suspend fun uebernehmen(sammlung: String, speichern: List<JsonObject>, loeschen: Collection<String>) = schreiben {
        val db = writableDatabase
        db.beginTransaction()
        try {
            speichern.forEach { o ->
                val id = (o["id"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return@forEach
                db.insertWithOnConflict(
                    "datensatz", null,
                    ContentValues().apply { put("sammlung", sammlung); put("id", id); put("json", o.toString()) },
                    SQLiteDatabase.CONFLICT_REPLACE,
                )
            }
            loeschen.forEach { db.delete("datensatz", "sammlung = ? AND id = ?", arrayOf(sammlung, it)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    suspend fun meta(schluessel: String): String? = withContext(Dispatchers.IO) {
        readableDatabase.rawQuery("SELECT wert FROM meta WHERE schluessel = ?", arrayOf(schluessel)).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }

    suspend fun metaSetzen(schluessel: String, wert: String) = withContext(Dispatchers.IO) {
        writableDatabase.insertWithOnConflict(
            "meta", null, ContentValues().apply { put("schluessel", schluessel); put("wert", wert) }, SQLiteDatabase.CONFLICT_REPLACE,
        )
        Unit
    }

    /** Beim Abmelden: alles am Handy vergessen. */
    suspend fun leeren() = schreiben {
        writableDatabase.delete("datensatz", null, null)
        writableDatabase.delete("meta", null, null)
    }

    private suspend fun schreiben(block: () -> Unit) = withContext(Dispatchers.IO) {
        sperre.withLock {
            block()
            _stand.value = lesen()
        }
    }

    private fun lesen(): TodoStand {
        val listen = mutableListOf<Liste>()
        val aufgaben = mutableListOf<Aufgabe>()
        val meinTag = mutableListOf<MeinTagEintrag>()
        readableDatabase.rawQuery("SELECT sammlung, json FROM datensatz", null).use { c ->
            while (c.moveToNext()) {
                val o = runCatching { Json.parseToJsonElement(c.getString(1)) as JsonObject }.getOrNull() ?: continue
                when (c.getString(0)) {
                    Sammlung.LISTEN -> TodoJson.liste(o)?.let(listen::add)
                    Sammlung.AUFGABEN -> TodoJson.aufgabe(o)?.let(aufgaben::add)
                    Sammlung.MEIN_TAG -> TodoJson.meinTag(o)?.let(meinTag::add)
                }
            }
        }
        return TodoStand(listen, aufgaben, geladen = true, meinTag = meinTag)
    }

    companion object {
        const val ICH = "ich"

        @Volatile private var instanz: TodoSpeicher? = null

        fun von(context: Context): TodoSpeicher =
            instanz ?: synchronized(this) { instanz ?: TodoSpeicher(context.applicationContext).also { instanz = it } }
    }
}
