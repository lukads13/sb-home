package at.lukas.sbhome.core.daten

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.random.Random

/** Was mit einem Datensatz am Heimserver passieren soll. */
enum class Art { Anlegen, Aendern, Loeschen }

/**
 * Eine wartende Änderung. `nr` hält die Reihenfolge (zuerst Angelegtes zuerst senden),
 * `version` zählt jede Zusammenfassung, damit ein Senden nur entfernt, was es gesendet hat.
 */
data class Aenderung(
    val nr: Long,
    val sammlung: String,
    val id: String,
    val art: Art,
    val felder: JsonObject,
    val version: Int,
)

/** Ergebnis beim Zusammenführen mit dem Stand des Servers. */
data class Zusammenfuehrung<T>(val speichern: List<T>, val loeschen: List<String>)

object AbgleichLogik {

    /** PocketBase-Ids: 15 Zeichen aus a-z und 0-9. So kann das Handy offline anlegen. */
    fun neueId(zufall: Random = Random.Default): String {
        val zeichen = "abcdefghijklmnopqrstuvwxyz0123456789"
        return (1..15).map { zeichen[zufall.nextInt(zeichen.length)] }.joinToString("")
    }

    /**
     * Fasst eine neue Änderung mit einer schon wartenden am selben Datensatz zusammen.
     * null = nichts mehr zu senden (am Handy angelegt und wieder gelöscht, bevor der Server es sah).
     */
    fun zusammenfassen(alt: Pair<Art, JsonObject>?, art: Art, felder: JsonObject): Pair<Art, JsonObject>? {
        if (alt == null) return art to felder
        val (altArt, altFelder) = alt
        val vereint = JsonObject(altFelder + felder)
        return when {
            art == Art.Loeschen && altArt == Art.Anlegen -> null
            art == Art.Loeschen -> Art.Loeschen to JsonObject(emptyMap())
            altArt == Art.Anlegen -> Art.Anlegen to vereint
            altArt == Art.Loeschen -> art to felder
            else -> Art.Aendern to vereint
        }
    }

    /** Beim Anlegen schickt das Handy seine eigene Id mit. */
    fun mitId(a: Aenderung): JsonObject = JsonObject(a.felder + ("id" to JsonPrimitive(a.id)))

    /**
     * Übliche Regel: Was noch in der Warteschlange steht, gewinnt gegen den Server, bis es gesendet ist.
     * Lokale Datensätze, die der Server nicht mehr hat und die nicht warten, fallen weg.
     * Ein Modul darf eigene Regeln haben; dies ist nur die Vorgabe.
     */
    fun <T> zusammenfuehren(
        lokalIds: Collection<String>,
        server: List<T>,
        id: (T) -> String,
        wartend: Set<String>,
    ): Zusammenfuehrung<T> {
        val serverIds = server.map(id).toSet()
        return Zusammenfuehrung(
            speichern = server.filter { id(it) !in wartend },
            loeschen = lokalIds.filter { it !in serverIds && it !in wartend },
        )
    }
}
