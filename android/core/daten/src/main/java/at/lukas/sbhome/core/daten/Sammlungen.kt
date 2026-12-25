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
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant

/** Die Sammlungen der Pinnwand in PocketBase. */
const val SAMMLUNGEN = "sammlungen"

/**
 * Eine Suche, die an der Pinnwand hängt und sich selbst ergänzt. Gespeichert ist nur die Frage, nie die Treffer:
 * Jede Person sieht darin nur, was sie auch sonst sieht.
 */
data class Sammlung(
    val id: String,
    val name: String,
    val frage: String,
    val geteilt: Boolean = false,
    /** Herausgenommene Treffer, siehe [SammlungLogik.schluessel]. */
    val aus: List<String> = emptyList(),
    /** Zeitpunkt als ISO-Text, für die Reihenfolge. */
    val angelegt: String = "",
    /** Gehört der anderen Person; dann darf man sie nicht abnehmen. */
    val fremd: Boolean = false,
)

object SammlungLogik {
    fun schluessel(modul: String, eintrag: String) = "$modul/$eintrag"

    /** „raclette “ und „Raclette“ sind dieselbe Sammlung. */
    fun frage(text: String): String = text.trim().lowercase().replace(Regex("\\s+"), " ").take(200)

    fun name(frage: String): String = frage.trim().take(100).replaceFirstChar { it.uppercase() }

    fun vorhanden(alle: List<Sammlung>, text: String): Sammlung? = alle.firstOrNull { it.frage == frage(text) }

    fun felder(s: Sammlung): JsonObject = buildJsonObject {
        put("name", s.name)
        put("frage", s.frage)
        put("geteilt", s.geteilt)
        put("aus", buildJsonArray { s.aus.forEach { add(JsonPrimitive(it)) } })
        put("angelegt", s.angelegt)
    }

    /** Nur was sich geändert hat, damit zwei Handys einander nichts überschreiben. */
    fun unterschied(alt: Sammlung, neu: Sammlung): JsonObject {
        val vorher = felder(alt)
        return JsonObject(felder(neu).filter { (k, v) -> vorher[k] != v })
    }

    @Serializable
    internal data class Zeile(
        val id: String, val name: String = "", val frage: String = "", val geteilt: Boolean = false,
        val aus: List<String>? = null, val angelegt: String = "", val besitzer: String = "",
    )

    @Serializable
    private data class Seite(val totalPages: Int = 1, val items: List<Zeile> = emptyList())

    fun teilLesen(text: String, ich: String): Teil<Sammlung> = PocketBaseJson.json.decodeFromString<Seite>(text).let { s ->
        Teil(s.items.map { Sammlung(it.id, it.name, it.frage, it.geteilt, it.aus.orEmpty(), it.angelegt, fremd = it.besitzer != ich) }, s.totalPages)
    }
}

/** Die Sammlungen am Handy, damit die Pinnwand auch ohne Netz geht. */
class SammlungSpeicher private constructor(private val context: Context) : SQLiteOpenHelper(context, "sammlungen.db", null, 1) {
    private val sperre = Mutex()
    private val _alle = MutableStateFlow<List<Sammlung>>(emptyList())

    /** Zuletzt Angelegtes zuerst. */
    val alle: StateFlow<List<Sammlung>> = _alle

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE sammlung (id TEXT PRIMARY KEY, name TEXT NOT NULL, frage TEXT NOT NULL, geteilt INTEGER NOT NULL, aus TEXT NOT NULL, angelegt TEXT NOT NULL, fremd INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, alt: Int, neu: Int) = Unit

    suspend fun laden() = schreiben { }

    /** Hängt eine Suche auf. Gibt es sie schon, kommt die vorhandene zurück. */
    suspend fun anlegen(text: String): Sammlung {
        val frage = SammlungLogik.frage(text)
        var s = Sammlung(AbgleichLogik.neueId(), SammlungLogik.name(text), frage, angelegt = Instant.now().toString())
        var neu = false
        schreiben { db ->
            val da = SammlungLogik.vorhanden(lesen(), frage)
            if (da != null) s = da else { ablegen(db, s); neu = true }
        }
        if (neu) HeimserverAbgleich.aendern(context, SAMMLUNGEN, s.id, Art.Anlegen, SammlungLogik.felder(s))
        return s
    }

    suspend fun aendern(id: String, aendern: (Sammlung) -> Sammlung) {
        var felder = JsonObject(emptyMap())
        schreiben { db ->
            val alt = lesen().firstOrNull { it.id == id } ?: return@schreiben
            val neu = aendern(alt)
            felder = SammlungLogik.unterschied(alt, neu)
            ablegen(db, neu)
        }
        if (felder.isNotEmpty()) HeimserverAbgleich.aendern(context, SAMMLUNGEN, id, Art.Aendern, felder)
    }

    suspend fun abnehmen(id: String) {
        vergessen(id)
        HeimserverAbgleich.aendern(context, SAMMLUNGEN, id, Art.Loeschen)
    }

    /** Für „Rückgängig“ nach dem Abnehmen; mit neuer Id, falls der Heimserver die alte schon gelöscht hat. */
    suspend fun zurueckholen(s: Sammlung) {
        val neu = s.copy(id = AbgleichLogik.neueId())
        schreiben { ablegen(it, neu) }
        HeimserverAbgleich.aendern(context, SAMMLUNGEN, neu.id, Art.Anlegen, SammlungLogik.felder(neu))
    }

    /** Übernimmt den Stand des Heimservers; was noch wartet, bleibt. */
    suspend fun uebernehmen(server: List<Sammlung>, wartend: Set<String>) = schreiben { db ->
        val z = AbgleichLogik.zusammenfuehren(lesen().map { it.id }, server, { it.id }, wartend)
        z.speichern.forEach { ablegen(db, it) }
        z.loeschen.forEach { db.delete("sammlung", "id = ?", arrayOf(it)) }
    }

    suspend fun vergessen(id: String) = schreiben { it.delete("sammlung", "id = ?", arrayOf(id)) }

    /** Beim Abmelden: Die nächste Person am Handy soll nichts davon sehen. */
    suspend fun leeren() = schreiben { it.delete("sammlung", null, null) }

    private fun ablegen(db: SQLiteDatabase, s: Sammlung) {
        val werte = ContentValues().apply {
            put("id", s.id); put("name", s.name); put("frage", s.frage); put("geteilt", if (s.geteilt) 1 else 0)
            put("aus", PocketBaseJson.json.encodeToString(s.aus)); put("angelegt", s.angelegt); put("fremd", if (s.fremd) 1 else 0)
        }
        db.insertWithOnConflict("sammlung", null, werte, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun lesen(): List<Sammlung> =
        readableDatabase.rawQuery("SELECT id, name, frage, geteilt, aus, angelegt, fremd FROM sammlung ORDER BY angelegt DESC", null).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(Sammlung(c.getString(0), c.getString(1), c.getString(2), c.getInt(3) == 1, PocketBaseJson.json.decodeFromString(c.getString(4)), c.getString(5), c.getInt(6) == 1))
                }
            }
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
            _alle.value = lesen()
        }
    }

    companion object {
        @Volatile private var instanz: SammlungSpeicher? = null

        fun von(context: Context): SammlungSpeicher =
            instanz ?: synchronized(this) { instanz ?: SammlungSpeicher(context.applicationContext).also { instanz = it } }
    }
}

/** Die Sammlungen im gemeinsamen Abgleich. */
class SammlungAbgleicher(private val context: Context) : Abgleicher {
    private val speicher = SammlungSpeicher.von(context)

    override val sammlungen = setOf(SAMMLUNGEN)

    override suspend fun abgelehnt(aenderung: Aenderung, ergebnis: Gesendet) = speicher.vergessen(aenderung.id)

    override suspend fun holen(sitzung: Sitzung, wartend: Map<String, Set<String>>) {
        val server = sitzung.pb.alle(sitzung.token, SAMMLUNGEN, "id,name,frage,geteilt,aus,angelegt,besitzer") { SammlungLogik.teilLesen(it, sitzung.besitzer) }
        speicher.uebernehmen(server, wartend[SAMMLUNGEN].orEmpty() + Warteschlange.von(context).wartend(SAMMLUNGEN))
    }
}
