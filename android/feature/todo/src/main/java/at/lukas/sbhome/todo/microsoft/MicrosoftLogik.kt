package at.lukas.sbhome.todo.microsoft

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Base64

/** Eine Liste aus Microsoft To Do. */
data class MsListe(val id: String, val name: String, val standard: Boolean)

/** Eine offene MsAufgabe. `liste` ist die Id der Liste, `faellig` das Datum in der Zeitzone des Handys. */
data class MsAufgabe(
    val id: String,
    val liste: String,
    val titel: String,
    val faellig: LocalDate?,
    val wichtig: Boolean,
)

/** Zugangsdaten von Microsoft. `ablauf` in Millisekunden seit 1970. */
data class Token(val zugang: String, val erneuern: String?, val ablauf: Long)

/** Microsoft hat die Anmeldung abgelehnt (abgelaufen oder widerrufen); neu anmelden nötig. */
class AnmeldungAbgelaufen : Exception("Die Anmeldung bei Microsoft ist abgelaufen.")

/** Reine Logik ohne Android, damit sie in Unit-Tests läuft. */
object MicrosoftLogik {
    const val ANMELDE_BASIS = "https://login.microsoftonline.com/consumers/oauth2/v2.0"
    const val GRAPH = "https://graph.microsoft.com/v1.0"
    const val WEITERLEITUNG = "at.lukas.sbhome://todo"
    const val RECHTE = "Tasks.ReadWrite offline_access"

    private val json = Json { ignoreUnknownKeys = true }
    private val zufall = SecureRandom()

    /** Zufälliger Code-Verifier für PKCE (43 Zeichen, RFC 7636). */
    fun verifier(): String = zufallsText(32)

    /** Zufälliger state gegen untergeschobene Antworten. */
    fun state(): String = zufallsText(16)

    /** S256-Challenge zum Verifier. */
    fun challenge(verifier: String): String =
        b64url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

    fun anmeldeAdresse(clientId: String, challenge: String, state: String): String {
        val teile = linkedMapOf(
            "client_id" to clientId,
            "response_type" to "code",
            "redirect_uri" to WEITERLEITUNG,
            "response_mode" to "query",
            "scope" to RECHTE,
            "state" to state,
            "code_challenge" to challenge,
            "code_challenge_method" to "S256",
            "prompt" to "select_account",
        )
        return "$ANMELDE_BASIS/authorize?" + teile.entries.joinToString("&") { (k, v) -> "$k=${enc(v)}" }
    }

    /** Liest die Token-Antwort. `jetzt` in Millisekunden; eine Minute Puffer vor dem Ablauf. */
    fun tokenLesen(text: String, jetzt: Long, altesErneuern: String? = null): Token {
        val o = json.parseToJsonElement(text).jsonObject
        val zugang = o.text("access_token") ?: error("Kein access_token in der Antwort")
        val sekunden = (o["expires_in"] as? JsonPrimitive)?.let { it.longOrNull ?: it.contentOrNull?.toLongOrNull() } ?: 3600
        return Token(zugang, o.text("refresh_token") ?: altesErneuern, jetzt + (sekunden - 60) * 1000)
    }

    /** true, wenn Microsoft den Refresh-Token nicht mehr annimmt. */
    fun istAbgelaufen(fehlerText: String): Boolean =
        runCatching { json.parseToJsonElement(fehlerText).jsonObject.text("error") }.getOrNull() in setOf("invalid_grant", "interaction_required")

    fun listenLesen(text: String): List<MsListe> =
        werte(text).mapNotNull { o ->
            val id = o.text("id") ?: return@mapNotNull null
            MsListe(id, o.text("displayName") ?: "Liste", o.text("wellknownListName") == "defaultList")
        }

    fun aufgabenLesen(text: String, liste: String, zone: ZoneId): List<MsAufgabe> =
        werte(text).mapNotNull { o ->
            val id = o.text("id") ?: return@mapNotNull null
            if (o.text("status") == "completed") return@mapNotNull null
            MsAufgabe(
                id = id,
                liste = liste,
                titel = o.text("title")?.trim().orEmpty().ifEmpty { "(ohne Titel)" },
                faellig = (o["dueDateTime"] as? JsonObject)?.let { datum(it, zone) },
                wichtig = o.text("importance") == "high",
            )
        }

    /** Adresse der nächsten Seite, falls Graph die Antwort aufgeteilt hat. */
    fun naechsteSeite(text: String): String? =
        json.parseToJsonElement(text).jsonObject.text("@odata.nextLink")

    /**
     * Graph liefert das Fälligkeitsdatum als Uhrzeit mit Zeitzone, meist Mitternacht beim Besitzer
     * umgerechnet nach UTC. In die Zone des Handys umgerechnet ergibt das wieder den richtigen Tag.
     */
    fun datum(due: JsonObject, zone: ZoneId): LocalDate? {
        val zeit = due.text("dateTime")?.take(19)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() } ?: return null
        val quelle = due.text("timeZone")?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneOffset.UTC
        return zeit.atZone(quelle).withZoneSameInstant(zone).toLocalDate()
    }

    /** Heute fällig oder überfällig, die ältesten zuerst, wichtige vor anderen am selben Tag. */
    fun faellig(aufgaben: List<MsAufgabe>, heute: LocalDate): List<MsAufgabe> =
        aufgaben.filter { it.faellig != null && !it.faellig.isAfter(heute) }
            .sortedWith(compareBy<MsAufgabe> { it.faellig }.thenBy { !it.wichtig }.thenBy { it.titel.lowercase() })

    /** Reihenfolge in einer Liste: mit Datum zuerst (früheste oben), dann wichtige, dann der Rest. */
    fun sortiert(aufgaben: List<MsAufgabe>): List<MsAufgabe> =
        aufgaben.sortedWith(
            compareBy<MsAufgabe> { it.faellig == null }.thenBy { it.faellig }.thenBy { !it.wichtig }.thenBy { it.titel.lowercase() },
        )

    /** Text neben einer MsAufgabe, z. B. „Heute“, „Gestern“, „seit 3 Tagen“, „Mo., 15.12.“. */
    fun faelligText(datum: LocalDate, heute: LocalDate): String {
        val tage = datum.toEpochDay() - heute.toEpochDay()
        return when {
            tage == 0L -> "Heute"
            tage == 1L -> "Morgen"
            tage == -1L -> "Gestern"
            tage < -1L -> "seit ${-tage} Tagen"
            else -> "%s, %02d.%02d.".format(WOCHENTAGE[datum.dayOfWeek.value - 1], datum.dayOfMonth, datum.monthValue)
        }
    }

    /** JSON für eine neue MsAufgabe, auf Wunsch heute fällig. */
    fun neueAufgabe(titel: String, faellig: LocalDate?, zone: ZoneId): String {
        val teile = mutableMapOf<String, kotlinx.serialization.json.JsonElement>("title" to JsonPrimitive(titel.trim()))
        if (faellig != null) {
            teile["dueDateTime"] = JsonObject(
                mapOf("dateTime" to JsonPrimitive("${faellig}T00:00:00"), "timeZone" to JsonPrimitive(zone.id)),
            )
        }
        return JsonObject(teile).toString()
    }

    fun statusAenderung(erledigt: Boolean): String =
        JsonObject(mapOf("status" to JsonPrimitive(if (erledigt) "completed" else "notStarted"))).toString()

    /** Liest code und state aus der Weiterleitung; `fehler` ist die Meldung von Microsoft. */
    data class Rueckmeldung(val code: String?, val state: String?, val fehler: String?)

    fun rueckmeldung(query: Map<String, String?>): Rueckmeldung =
        Rueckmeldung(query["code"], query["state"], query["error_description"] ?: query["error"])

    private val WOCHENTAGE = listOf("Mo.", "Di.", "Mi.", "Do.", "Fr.", "Sa.", "So.")

    private fun werte(text: String): List<JsonObject> =
        json.parseToJsonElement(text).jsonObject["value"]?.jsonArray?.map { it.jsonObject }.orEmpty()

    private fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.contentOrNull

    private fun zufallsText(bytes: Int): String = b64url(ByteArray(bytes).also { zufall.nextBytes(it) })

    private fun b64url(b: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(b)

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
}
