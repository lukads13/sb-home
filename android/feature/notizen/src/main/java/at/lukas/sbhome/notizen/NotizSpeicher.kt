package at.lukas.sbhome.notizen

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import at.lukas.sbhome.core.daten.AbgleichLogik
import at.lukas.sbhome.core.daten.Profil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Was am Handy liegt. */
data class NotizStand(
    val notizen: List<Notiz> = emptyList(),
    val labels: List<Label> = emptyList(),
    val geladen: Boolean = false,
)

/**
 * Speicher am Handy (eingebautes SQLite), je Datensatz ein JSON wie am Heimserver. Senden macht die
 * Warteschlange in core.
 */
class NotizSpeicher private constructor(context: Context) : SQLiteOpenHelper(context, "notizen.db", null, 1) {
    private val sperre = Mutex()
    private val _stand = MutableStateFlow(NotizStand())
    val stand: StateFlow<NotizStand> = _stand

    /** Am Handy geänderte Datensätze mit laufender Nummer, siehe [vomServer]. */
    private val geaendert = HashMap<Pair<String, String>, Long>()
    private var nummer = 0L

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

    /** Änderung am Handy: speichert Datensätze (mit Id im JSON) und löscht andere, in einem Schritt. */
    suspend fun vomHandy(sammlung: String, speichern: List<JsonObject>, loeschen: Collection<String> = emptyList()) = schreiben {
        nummer++
        (speichern.mapNotNull(::idVon) + loeschen).forEach { geaendert[sammlung to it] = nummer }
        ablegen(sammlung, speichern, loeschen)
    }

    /** Merkt sich den Zeitpunkt vor dem Holen, für [vomServer]. */
    suspend fun marke(): Long = sperre.withLock { nummer }

    /**
     * Übernimmt den Stand des Servers. Was am Handy seit [marke] geändert wurde, bleibt: Sonst würde
     * beim Tippen während eines Abgleichs der ältere Text vom Server zurückkommen.
     */
    suspend fun vomServer(sammlung: String, speichern: List<JsonObject>, loeschen: Collection<String>, marke: Long) = schreiben {
        fun frei(id: String?) = id != null && (geaendert[sammlung to id] ?: 0) <= marke
        ablegen(sammlung, speichern.filter { frei(idVon(it)) }, loeschen.filter(::frei))
    }

    private fun ablegen(sammlung: String, speichern: List<JsonObject>, loeschen: Collection<String>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            speichern.forEach { o ->
                val id = idVon(o) ?: return@forEach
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

    suspend fun meta(schluessel: String): String? = withContext(Dispatchers.IO) { metaLesen(schluessel) }

    suspend fun metaSetzen(schluessel: String, wert: String) = withContext(Dispatchers.IO) { metaSchreiben(schluessel, wert) }

    /** Zufällige Kennung dieses Handys. Daran erkennt der Heimserver, ob zwei Geräte dieselbe Notiz geändert haben. */
    suspend fun geraet(): String = withContext(Dispatchers.IO) {
        sperre.withLock { metaLesen(GERAET) ?: AbgleichLogik.neueId().also { metaSchreiben(GERAET, it) } }
    }

    /**
     * Gehört die Kopie am Handy zu diesem Profil? Nach einem Wechsel wird sie geleert, denn darin liegen
     * private Notizen der anderen Person.
     */
    suspend fun fuerProfil(profil: Profil) {
        val vorher = meta(PROFIL)
        if (vorher == profil.name) return
        if (vorher != null) {
            schreiben {
                writableDatabase.delete("datensatz", null, null)
                writableDatabase.delete("meta", "schluessel != ?", arrayOf(GERAET))
            }
        }
        metaSetzen(PROFIL, profil.name)
    }

    private fun metaLesen(schluessel: String): String? =
        readableDatabase.rawQuery("SELECT wert FROM meta WHERE schluessel = ?", arrayOf(schluessel)).use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }

    private fun metaSchreiben(schluessel: String, wert: String) {
        writableDatabase.insertWithOnConflict(
            "meta", null, ContentValues().apply { put("schluessel", schluessel); put("wert", wert) }, SQLiteDatabase.CONFLICT_REPLACE,
        )
    }

    private suspend fun schreiben(block: () -> Unit) = withContext(Dispatchers.IO) {
        sperre.withLock {
            block()
            _stand.value = lesen()
        }
    }

    private fun lesen(): NotizStand {
        val notizen = mutableListOf<Notiz>()
        val labels = mutableListOf<Label>()
        readableDatabase.rawQuery("SELECT sammlung, json FROM datensatz", null).use { c ->
            while (c.moveToNext()) {
                val o = runCatching { Json.parseToJsonElement(c.getString(1)) as JsonObject }.getOrNull() ?: continue
                when (c.getString(0)) {
                    Sammlung.NOTIZEN -> NotizJson.notiz(o)?.let(notizen::add)
                    Sammlung.LABELS -> NotizJson.label(o)?.let(labels::add)
                }
            }
        }
        return NotizStand(notizen, labels, geladen = true)
    }

    companion object {
        /** Konto-Id am Heimserver, bekannt ab dem ersten Abgleich. */
        const val ICH = "ich"
        private const val PROFIL = "profil"
        private const val GERAET = "geraet"

        private fun idVon(o: JsonObject): String? = (o["id"] as? JsonPrimitive)?.content

        @Volatile private var instanz: NotizSpeicher? = null

        fun von(context: Context): NotizSpeicher =
            instanz ?: synchronized(this) { instanz ?: NotizSpeicher(context.applicationContext).also { instanz = it } }
    }
}
