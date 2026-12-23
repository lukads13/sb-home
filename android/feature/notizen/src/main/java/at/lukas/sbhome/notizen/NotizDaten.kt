package at.lukas.sbhome.notizen

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import java.time.Instant

/** Die PocketBase-Sammlungen des Moduls. */
object Sammlung {
    const val NOTIZEN = "notizen"
    const val LABELS = "labels"
}

/** Eine Notiz. Der Text ist Markdown. */
data class Notiz(
    val id: String,
    /** Leer, solange das Handy sein Konto am Heimserver noch nicht kennt. */
    val besitzer: String = "",
    val titel: String = "",
    val text: String = "",
    val geteilt: Boolean = false,
    val angeheftet: Boolean = false,
    /** Dauerhaft aufheben, eigener Bereich in der Übersicht. */
    val nachschlagen: Boolean = false,
    val archiviertAm: Instant? = null,
    val geloeschtAm: Instant? = null,
    /** Ein Merker gilt ab diesem Zeitpunkt als archiviert. */
    val merkerBis: Instant? = null,
    val erstelltAm: Instant = Instant.EPOCH,
    val geaendertAm: Instant = Instant.EPOCH,
    /** Ids aus [Sammlung.LABELS]; auch solche, die nur die andere Person sieht. */
    val labels: List<String> = emptyList(),
    val quelleTitel: String = "",
    val quelleUrl: String = "",
    /** Zählt der Heimserver bei jeder Änderung an Titel oder Text hoch. */
    val fassung: Int = 0,
)

data class Label(val id: String, val besitzer: String, val name: String, val geteilt: Boolean)

/** Umwandlung zwischen Notiz und Datensatz. */
object NotizJson {
    // Längen wie in der Migration am Pi. Lehnt der Heimserver eine Änderung wegen der Länge ab,
    // bliebe die Warteschlange aller Module stehen; darum kürzt schon das Handy.
    const val MAX_TITEL = 300
    const val MAX_TEXT = 400_000
    const val MAX_QUELLE = 500
    const val MAX_URL = 4000
    const val MAX_LABEL = 100

    fun notiz(o: JsonObject): Notiz? {
        val id = o.text("id") ?: return null
        return Notiz(
            id = id,
            besitzer = o.text("besitzer").orEmpty(),
            titel = o.text("titel").orEmpty(),
            text = o.text("text").orEmpty(),
            geteilt = o.bool("geteilt"),
            angeheftet = o.bool("angeheftet"),
            nachschlagen = o.bool("nachschlagen"),
            archiviertAm = o.zeit("archiviert_am"),
            geloeschtAm = o.zeit("geloescht_am"),
            merkerBis = o.zeit("merker_bis"),
            erstelltAm = o.zeit("erstellt_am") ?: Instant.EPOCH,
            geaendertAm = o.zeit("geaendert_am") ?: Instant.EPOCH,
            labels = (o["labels"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty(),
            quelleTitel = o.text("quelle_titel").orEmpty(),
            quelleUrl = o.text("quelle_url").orEmpty(),
            fassung = (o["fassung"] as? JsonPrimitive)?.doubleOrNull?.toInt() ?: 0,
        )
    }

    /** Alle Felder, die das Handy setzt (ohne Id; `fassung` zählt nur der Heimserver). */
    fun felder(n: Notiz): JsonObject = JsonObject(
        mapOf(
            "besitzer" to JsonPrimitive(n.besitzer),
            "titel" to JsonPrimitive(n.titel.take(MAX_TITEL)),
            "text" to JsonPrimitive(n.text.take(MAX_TEXT)),
            "geteilt" to JsonPrimitive(n.geteilt),
            "angeheftet" to JsonPrimitive(n.angeheftet),
            "nachschlagen" to JsonPrimitive(n.nachschlagen),
            "archiviert_am" to n.archiviertAm.json(),
            "geloescht_am" to n.geloeschtAm.json(),
            "merker_bis" to n.merkerBis.json(),
            "erstellt_am" to JsonPrimitive(n.erstelltAm.toString()),
            "geaendert_am" to JsonPrimitive(n.geaendertAm.toString()),
            "labels" to JsonArray(n.labels.map(::JsonPrimitive)),
            "quelle_titel" to JsonPrimitive(n.quelleTitel.take(MAX_QUELLE)),
            // Eine abgeschnittene Adresse führt ins Leere, dann lieber keine
            "quelle_url" to JsonPrimitive(n.quelleUrl.takeIf { it.length <= MAX_URL }.orEmpty()),
        ),
    )

    fun label(o: JsonObject): Label? {
        val id = o.text("id") ?: return null
        val name = o.text("name")?.ifBlank { null } ?: return null
        return Label(id, o.text("besitzer").orEmpty(), name, o.bool("geteilt"))
    }

    fun felder(l: Label): JsonObject = JsonObject(
        mapOf(
            "besitzer" to JsonPrimitive(l.besitzer),
            "name" to JsonPrimitive(l.name.take(MAX_LABEL)),
            "geteilt" to JsonPrimitive(l.geteilt),
        ),
    )

    /** Nur die Felder, die sich zwischen `alt` und `neu` unterscheiden. */
    fun unterschied(alt: JsonObject, neu: JsonObject): JsonObject = JsonObject(neu.filter { (k, v) -> !gleich(alt[k], v) })

    fun mitId(id: String, felder: JsonObject): JsonObject = JsonObject(felder + ("id" to JsonPrimitive(id)))

    /**
     * Was bei einer Änderung zum Heimserver geht. Ändert sich Titel oder Text, reist mit, von welcher
     * Fassung das Handy ausging und welches Handy es war. Daran erkennt der Heimserver, ob inzwischen
     * jemand anderer geschrieben hat, und hebt dann beide Fassungen auf.
     */
    fun zuSenden(unterschied: JsonObject, basis: Int, geraet: String): JsonObject =
        if ("text" !in unterschied && "titel" !in unterschied) unterschied
        else JsonObject(unterschied + ("basis" to JsonPrimitive(basis)) + geraet(geraet))

    fun geraet(kennung: String): Map<String, JsonElement> = mapOf("geraet" to JsonPrimitive(kennung))

    // Leere Werte sehen vom Server je nach Feldtyp anders aus (null, "" oder [])
    private fun gleich(a: JsonElement?, b: JsonElement): Boolean = a == b || (leer(a) && leer(b))

    private fun leer(e: JsonElement?): Boolean = when (e) {
        null, JsonNull -> true
        is JsonArray -> e.isEmpty()
        is JsonPrimitive -> e.isString && e.content.isEmpty()
        else -> false
    }

    private fun Instant?.json() = JsonPrimitive(this?.toString().orEmpty())

    private fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull

    private fun JsonObject.bool(name: String): Boolean = (this[name] as? JsonPrimitive)?.booleanOrNull ?: false

    private fun JsonObject.zeit(name: String): Instant? =
        text(name)?.ifBlank { null }?.let { runCatching { Instant.parse(it) }.getOrNull() }
}
