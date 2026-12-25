package at.lukas.sbhome.core.daten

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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant

/** Die Sammlung der Pinnwand in PocketBase. */
const val PINNWAND = "pinnwand"

/**
 * Etwas, das an der Pinnwand hängt: nur der Verweis, nie der Inhalt. Beide im Haushalt haben dieselben Verweise,
 * das Modul zeigt aber nur, was die Person auch sonst sieht. So hängt Geteiltes bei beiden und Privates nur bei einem.
 */
@Serializable
data class Pin(
    val id: String,
    val modul: String,
    val eintrag: String,
    /** Zeitpunkt als ISO-Text, für die Reihenfolge. */
    val angelegt: String = "",
)

object PinnwandLogik {
    /** Zuletzt Angeheftetes zuerst; doppelte Verweise zählen einmal. */
    fun ordnen(pins: List<Pin>): List<Pin> = pins.sortedByDescending { it.angelegt }.distinctBy { it.modul to it.eintrag }

    fun felder(p: Pin): JsonObject = buildJsonObject {
        put("modul", p.modul)
        put("eintrag", p.eintrag)
        put("angelegt", p.angelegt)
    }

    @Serializable
    private data class Seite(val totalPages: Int = 1, val items: List<Pin> = emptyList())

    fun teilLesen(text: String): Teil<Pin> = PocketBaseJson.json.decodeFromString<Seite>(text).let { Teil(it.items, it.totalPages) }
}

/** Die Verweise am Handy, damit die Pinnwand auch ohne Netz geht. */
class PinnwandSpeicher private constructor(private val context: Context) : SQLiteOpenHelper(context, "pinnwand.db", null, 1) {
    private val sperre = Mutex()
    private val _pins = MutableStateFlow<List<Pin>>(emptyList())

    /** Geordnet für die Anzeige. */
    val pins: StateFlow<List<Pin>> = _pins

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE pin (id TEXT PRIMARY KEY, modul TEXT NOT NULL, eintrag TEXT NOT NULL, angelegt TEXT NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, alt: Int, neu: Int) = Unit

    suspend fun laden() = schreiben { }

    /** Hängt einen Eintrag an oder nimmt ihn ab, am Handy sofort, am Heimserver beim nächsten Abgleich. */
    suspend fun setzen(modul: String, eintrag: String, an: Boolean) {
        val aenderungen = mutableListOf<Triple<String, Art, JsonObject>>()
        schreiben {
            val da = lesen().filter { it.modul == modul && it.eintrag == eintrag }
            if (an && da.isEmpty()) {
                val p = Pin(AbgleichLogik.neueId(), modul, eintrag, Instant.now().toString())
                ablegen(it, p)
                aenderungen += Triple(p.id, Art.Anlegen, PinnwandLogik.felder(p))
            } else if (!an) {
                da.forEach { p ->
                    it.delete("pin", "id = ?", arrayOf(p.id))
                    aenderungen += Triple(p.id, Art.Loeschen, JsonObject(emptyMap()))
                }
            }
        }
        aenderungen.forEach { (id, art, felder) -> HeimserverAbgleich.aendern(context, PINNWAND, id, art, felder) }
    }

    /** Übernimmt den Stand des Heimservers; was noch wartet, bleibt. */
    suspend fun uebernehmen(server: List<Pin>, wartend: Set<String>) = schreiben { db ->
        val z = AbgleichLogik.zusammenfuehren(lesen().map { it.id }, server, { it.id }, wartend)
        z.speichern.forEach { ablegen(db, it) }
        z.loeschen.forEach { db.delete("pin", "id = ?", arrayOf(it)) }
    }

    suspend fun vergessen(id: String) = schreiben { it.delete("pin", "id = ?", arrayOf(id)) }

    /** Beim Abmelden. */
    suspend fun leeren() = schreiben { it.delete("pin", null, null) }

    private fun ablegen(db: SQLiteDatabase, p: Pin) {
        val werte = ContentValues().apply { put("id", p.id); put("modul", p.modul); put("eintrag", p.eintrag); put("angelegt", p.angelegt) }
        db.insertWithOnConflict("pin", null, werte, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun lesen(): List<Pin> = readableDatabase.rawQuery("SELECT id, modul, eintrag, angelegt FROM pin", null).use { c ->
        buildList { while (c.moveToNext()) add(Pin(c.getString(0), c.getString(1), c.getString(2), c.getString(3))) }
    }

    private suspend fun schreiben(block: (SQLiteDatabase) -> Unit) = withContext(Dispatchers.IO) {
        sperre.withLock {
            val db = writableDatabase
            db.beginTransaction()
            try {
                block(db)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            _pins.value = PinnwandLogik.ordnen(lesen())
        }
    }

    companion object {
        @Volatile private var instanz: PinnwandSpeicher? = null

        fun von(context: Context): PinnwandSpeicher =
            instanz ?: synchronized(this) { instanz ?: PinnwandSpeicher(context.applicationContext).also { instanz = it } }
    }
}

/** Die Pinnwand im gemeinsamen Abgleich. */
class PinnwandAbgleicher(private val context: Context) : Abgleicher {
    private val speicher = PinnwandSpeicher.von(context)

    override val sammlungen = setOf(PINNWAND)

    /** Hat die andere Person denselben Eintrag schon angeheftet, gilt deren Verweis; er kommt beim Holen. */
    override suspend fun abgelehnt(aenderung: Aenderung, ergebnis: Gesendet) = speicher.vergessen(aenderung.id)

    override suspend fun holen(sitzung: Sitzung, wartend: Map<String, Set<String>>) {
        val server = sitzung.pb.alle(sitzung.token, PINNWAND, "id,modul,eintrag,angelegt", PinnwandLogik::teilLesen)
        // Noch einmal nachsehen: Während des Holens kann etwas dazugekommen sein.
        speicher.uebernehmen(server, wartend[PINNWAND].orEmpty() + Warteschlange.von(context).wartend(PINNWAND))
    }
}
