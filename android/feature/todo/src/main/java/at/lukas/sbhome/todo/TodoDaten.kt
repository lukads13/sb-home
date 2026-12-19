package at.lukas.sbhome.todo

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.time.Instant
import java.time.LocalDate

/** Namen der PocketBase-Sammlungen am Heimserver. */
object Sammlung {
    const val LISTEN = "todo_listen"
    const val AUFGABEN = "todo_aufgaben"
    const val MEIN_TAG = "todo_mein_tag"
}

/** Eine Aufgabe in „Mein Tag“ einer Person. Gilt nur für `tag`; am nächsten Tag ist Mein Tag wieder leer. */
data class MeinTagEintrag(
    val id: String,
    val aufgabe: String,
    val tag: LocalDate,
    val hinzugefuegt: Instant,
    val besitzer: String = "",
)

/** Eine Liste. `geteilt` = Lukas und Juliane sehen sie beide; sonst nur `besitzer`. */
data class Liste(
    val id: String,
    val name: String,
    val besitzer: String,
    val geteilt: Boolean,
    val reihenfolge: Int = 0,
)

/** Ein Schritt innerhalb einer Aufgabe. */
data class Schritt(val text: String, val erledigt: Boolean = false)

/**
 * Eine Aufgabe. `faellig` ist ein Tag ohne Uhrzeit. `zustaendig` ist der Name eines Profils
 * („Lukas“, „Juliane“) oder null. `kopieVon` zeigt bei einer erledigten Kopie einer
 * wiederkehrenden Aufgabe auf das Original.
 */
data class Aufgabe(
    val id: String,
    val liste: String,
    val titel: String,
    val beschreibung: String = "",
    val erledigt: Boolean = false,
    val erledigtAm: Instant? = null,
    val faellig: LocalDate? = null,
    val wichtig: Boolean = false,
    val zustaendig: String? = null,
    val wiederholung: JsonObject? = null,
    val schritte: List<Schritt> = emptyList(),
    val kopieVon: String? = null,
    val erstelltAm: Instant,
    /** Zeitpunkt der Erinnerung. In geteilten Listen erinnert jedes Handy selbst (siehe ErinnerLogik.fuerMich). */
    val erinnerung: Instant? = null,
)

/** Umwandlung zwischen den Datensätzen am Heimserver (JSON) und den Klassen oben. */
object TodoJson {

    fun liste(o: JsonObject): Liste? {
        val id = o.text("id") ?: return null
        return Liste(
            id = id,
            name = o.text("name")?.ifBlank { null } ?: "Liste",
            besitzer = o.text("besitzer").orEmpty(),
            geteilt = o.bool("geteilt"),
            reihenfolge = (o["reihenfolge"] as? JsonPrimitive)?.intOrNull ?: 0,
        )
    }

    fun felder(l: Liste): JsonObject = JsonObject(
        mapOf(
            "name" to JsonPrimitive(l.name),
            "besitzer" to JsonPrimitive(l.besitzer),
            "geteilt" to JsonPrimitive(l.geteilt),
            "reihenfolge" to JsonPrimitive(l.reihenfolge),
        ),
    )

    fun aufgabe(o: JsonObject): Aufgabe? {
        val id = o.text("id") ?: return null
        val liste = o.text("liste") ?: return null
        return Aufgabe(
            id = id,
            liste = liste,
            titel = o.text("titel").orEmpty(),
            beschreibung = o.text("beschreibung").orEmpty(),
            erledigt = o.bool("erledigt"),
            erledigtAm = o.text("erledigt_am")?.let { runCatching { Instant.parse(it) }.getOrNull() },
            faellig = o.text("faellig")?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            wichtig = o.bool("wichtig"),
            zustaendig = o.text("zustaendig")?.ifBlank { null },
            wiederholung = (o["wiederholung"] as? JsonObject)?.takeIf { it.isNotEmpty() },
            schritte = (o["schritte"] as? JsonArray)?.mapNotNull { s ->
                (s as? JsonObject)?.let { Schritt(it.text("text").orEmpty(), it.bool("erledigt")) }
            }.orEmpty(),
            kopieVon = o.text("kopie_von")?.ifBlank { null },
            erstelltAm = o.text("erstellt_am")?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: Instant.EPOCH,
            erinnerung = o.text("erinnerung")?.ifBlank { null }?.let { runCatching { Instant.parse(it) }.getOrNull() },
        )
    }

    /** Alle Felder, zum Anlegen und für den Speicher am Handy (ohne Id). */
    fun felder(a: Aufgabe): JsonObject = JsonObject(
        mapOf(
            "liste" to JsonPrimitive(a.liste),
            "titel" to JsonPrimitive(a.titel),
            "beschreibung" to JsonPrimitive(a.beschreibung),
            "erledigt" to JsonPrimitive(a.erledigt),
            "erledigt_am" to JsonPrimitive(a.erledigtAm?.toString().orEmpty()),
            "faellig" to JsonPrimitive(a.faellig?.toString().orEmpty()),
            "wichtig" to JsonPrimitive(a.wichtig),
            "zustaendig" to JsonPrimitive(a.zustaendig.orEmpty()),
            "wiederholung" to (a.wiederholung ?: JsonNull),
            "schritte" to JsonArray(a.schritte.map { JsonObject(mapOf("text" to JsonPrimitive(it.text), "erledigt" to JsonPrimitive(it.erledigt))) }),
            "kopie_von" to JsonPrimitive(a.kopieVon.orEmpty()),
            "erstellt_am" to JsonPrimitive(a.erstelltAm.toString()),
            "erinnerung" to JsonPrimitive(a.erinnerung?.toString().orEmpty()),
        ),
    )

    fun meinTag(o: JsonObject): MeinTagEintrag? {
        val id = o.text("id") ?: return null
        val aufgabe = o.text("aufgabe")?.ifBlank { null } ?: return null
        val tag = o.text("tag")?.take(10)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
        return MeinTagEintrag(
            id = id,
            aufgabe = aufgabe,
            tag = tag,
            hinzugefuegt = o.text("hinzugefuegt")?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: Instant.EPOCH,
            besitzer = o.text("besitzer").orEmpty(),
        )
    }

    fun felder(e: MeinTagEintrag): JsonObject = JsonObject(
        mapOf(
            "besitzer" to JsonPrimitive(e.besitzer),
            "aufgabe" to JsonPrimitive(e.aufgabe),
            "tag" to JsonPrimitive(e.tag.toString()),
            "hinzugefuegt" to JsonPrimitive(e.hinzugefuegt.toString()),
        ),
    )

    /** Nur die Felder, die sich zwischen `alt` und `neu` unterscheiden. So überschreibt ein Handy nur, was es geändert hat. */
    fun unterschied(alt: JsonObject, neu: JsonObject): JsonObject =
        JsonObject(neu.filter { (k, v) -> !gleich(alt[k], v) })

    fun mitId(id: String, felder: JsonObject): JsonObject = JsonObject(felder + ("id" to JsonPrimitive(id)))

    private fun gleich(a: JsonElement?, b: JsonElement): Boolean =
        a == b || ((a == null || a is JsonNull) && b is JsonNull)

    private fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull

    private fun JsonObject.bool(name: String): Boolean = (this[name] as? JsonPrimitive)?.booleanOrNull ?: false
}
