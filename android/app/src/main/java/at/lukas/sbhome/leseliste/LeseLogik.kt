package at.lukas.sbhome.leseliste

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Ein Eintrag der Leseliste, so wie PocketBase ihn liefert. */
@Serializable
data class Eintrag(
    val id: String,
    val url: String,
    val titel: String = "",
    val seite: String = "",
    val art: String = "",
    val kategorie: String = "",
    val status: String = "Neu",
    val wiedervorlage: String = "",
    val gespeichert: String = "",
)

@Serializable
data class EintragSeite(val page: Int, val totalPages: Int, val items: List<Eintrag>)

@Serializable
data class Anmeldung(val token: String)

/** Die Status in der Reihenfolge der Reiter. */
enum class Status(val text: String, val erklaerung: String) {
    Neu("Neu", "Noch nicht angeschaut. Neu Geteiltes landet hier."),
    Wiedervorlage("Wiedervorlage", "Später nochmal ansehen, mit Erinnerung am gewählten Tag."),
    Weiterverwenden("Weiterverwenden", "Gelesen, und du willst etwas daraus machen."),
    Gelesen("Gelesen", "Erledigt. Bleibt als Archiv."),
}

/** Die beiden Profile des Haushalts mit ihrem Konto am Heimserver. */
enum class Profil(val anzeige: String, val konto: String) {
    Lukas("Lukas", "lukas@heimserver.lan"),
    Juliane("Juliane", "juliane@heimserver.lan"),
}

object LeseLogik {
    val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    val KATEGORIEN = listOf(
        "Arbeit & Karriere",
        "Kochen & Brot",
        "Freizeit & Kultur",
        "Fitness & Gesundheit",
        "Wissen & Lernen",
        "Technik & Basteln",
        "Haus & Küche",
        "Reisen & Draußen",
    )

    fun seiteLesen(text: String): EintragSeite = json.decodeFromString(text)

    fun tokenLesen(text: String): String = json.decodeFromString<Anmeldung>(text).token

    /** Einträge eines Reiters, optional nur einer Kategorie, neueste zuerst. */
    fun filtern(liste: List<Eintrag>, status: Status, kategorie: String?): List<Eintrag> =
        liste.filter { it.status == status.text && (kategorie == null || it.kategorie == kategorie) }
            .sortedByDescending { it.gespeichert }

    /** Wie viele Einträge je Reiter, mit Kategorie-Filter. */
    fun anzahlJeStatus(liste: List<Eintrag>, kategorie: String?): Map<Status, Int> =
        Status.entries.associateWith { s ->
            liste.count { it.status == s.text && (kategorie == null || it.kategorie == kategorie) }
        }

    fun anzeigeTitel(e: Eintrag): String = e.titel.ifBlank { e.seite.ifBlank { e.url } }

    /** "2020-03-27 00:00:00.000Z" -> "27.03.2020", sonst leer. */
    fun datumText(wert: String): String {
        val teile = wert.take(10).split("-")
        if (teile.size != 3 || teile.any { it.isEmpty() }) return ""
        return "${teile[2]}.${teile[1]}.${teile[0]}"
    }

    /** Untere Zeile eines Eintrags: Seite und Speicherdatum. */
    fun unterzeile(e: Eintrag): String {
        val datum = datumText(e.gespeichert)
        return listOf(e.seite, if (datum.isEmpty()) "" else "gespeichert $datum")
            .filter { it.isNotEmpty() }
            .joinToString(", ")
    }

    /** Liste mit geändertem Status eines Eintrags, für die sofortige Anzeige. */
    fun mitStatus(liste: List<Eintrag>, id: String, status: Status): List<Eintrag> =
        liste.map { if (it.id == id) it.copy(status = status.text) else it }
}
