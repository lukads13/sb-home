package at.lukas.sbhome.todo

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Reine Logik ohne Android, damit sie in Unit-Tests läuft. */
object TodoLogik {

    /** Listen der Übersicht: eigene (nur für mich) und geteilte. */
    data class Uebersicht(val meine: List<Liste>, val geteilt: List<Liste>)

    fun uebersicht(listen: List<Liste>): Uebersicht {
        val sortiert = listen.sortedWith(compareBy<Liste> { it.reihenfolge }.thenBy { it.name.lowercase() })
        return Uebersicht(meine = sortiert.filter { !it.geteilt }, geteilt = sortiert.filter { it.geteilt })
    }

    /** Offene Aufgaben einer Liste: mit Datum zuerst (früheste oben), dann in der Reihenfolge des Anlegens. */
    fun offen(aufgaben: List<Aufgabe>, liste: String): List<Aufgabe> =
        aufgaben.filter { it.liste == liste && !it.erledigt }
            .sortedWith(compareBy<Aufgabe> { it.faellig == null }.thenBy { it.faellig }.thenBy { it.erstelltAm })

    /** Erledigte Aufgaben einer Liste, zuletzt erledigte oben. */
    fun erledigt(aufgaben: List<Aufgabe>, liste: String): List<Aufgabe> =
        aufgaben.filter { it.liste == liste && it.erledigt }
            .sortedByDescending { it.erledigtAm ?: Instant.EPOCH }

    fun anzahlOffen(aufgaben: List<Aufgabe>, liste: String): Int = aufgaben.count { it.liste == liste && !it.erledigt }

    /** Abhaken oder wieder öffnen. (Wiederkehrende Aufgaben kommen mit dem Paket „Wiederholen“.) */
    fun abhaken(a: Aufgabe, erledigt: Boolean, jetzt: Instant): Aufgabe =
        a.copy(erledigt = erledigt, erledigtAm = if (erledigt) jetzt else null)

    /** Neue Liste ganz unten in ihrem Bereich. */
    fun naechsteReihenfolge(listen: List<Liste>): Int = (listen.maxOfOrNull { it.reihenfolge } ?: -1) + 1

    /** Darf dieses Profil das Teilen der Liste ändern? Nur, wer sie angelegt hat (oder wenn der Besitzer noch unbekannt ist). */
    fun darfTeilenAendern(l: Liste, ich: String?): Boolean = l.besitzer.isEmpty() || l.besitzer == ich

    /** Text neben einer Aufgabe, z. B. „Heute“, „Morgen“, „Seit 3 Tagen“, „Mo., 21.12.“. */
    fun faelligText(datum: LocalDate, heute: LocalDate): String {
        val tage = datum.toEpochDay() - heute.toEpochDay()
        return when {
            tage == 0L -> "Heute"
            tage == 1L -> "Morgen"
            tage == -1L -> "Gestern"
            tage < -1L -> "Seit ${-tage} Tagen"
            else -> datumKurz(datum)
        }
    }

    /** „Di., 15.12.“ */
    fun datumKurz(datum: LocalDate): String =
        "%s, %d.%d.".format(WOCHENTAGE[datum.dayOfWeek.value - 1], datum.dayOfMonth, datum.monthValue)

    // --- Detailseite ---

    /** Neuer Schritt ganz unten; leerer Text wird ignoriert. */
    fun schrittDazu(a: Aufgabe, text: String): Aufgabe =
        if (text.isBlank()) a else a.copy(schritte = a.schritte + Schritt(text.trim()))

    fun schrittUmschalten(a: Aufgabe, index: Int): Aufgabe =
        a.copy(schritte = a.schritte.mapIndexed { i, s -> if (i == index) s.copy(erledigt = !s.erledigt) else s })

    fun schrittWeg(a: Aufgabe, index: Int): Aufgabe =
        a.copy(schritte = a.schritte.filterIndexed { i, _ -> i != index })

    /** „1 von 3“ über den Schritten, leer wenn es keine gibt. */
    fun schrittStand(schritte: List<Schritt>): String =
        if (schritte.isEmpty()) "" else "${schritte.count { it.erledigt }} von ${schritte.size}"

    /** Schnellwahl beim Fälligkeitsdatum: Heute, Morgen, nächster Montag. */
    data class Schnellwahl(val text: String, val datum: LocalDate)

    fun schnellwahl(heute: LocalDate): List<Schnellwahl> {
        val bisMontag = (8 - heute.dayOfWeek.value).toLong()
        return listOf(
            Schnellwahl("Heute", heute),
            Schnellwahl("Morgen", heute.plusDays(1)),
            Schnellwahl("Nächste Woche", heute.plusDays(bisMontag)),
        )
    }

    /** Langer Text für die Detailseite, z. B. „Heute, Di., 15.12.“ oder „Seit 3 Tagen, Fr., 11.12.“. */
    fun faelligLang(datum: LocalDate, heute: LocalDate): String {
        val kurz = datumKurz(datum)
        val text = faelligText(datum, heute)
        return if (text == kurz) kurz else "$text, $kurz"
    }

    /** „Erstellt am 2. Dezember“ (mit Jahr, wenn es nicht das laufende ist). */
    fun erstelltText(erstellt: Instant, zone: ZoneId, heute: LocalDate): String? {
        if (erstellt == Instant.EPOCH) return null
        val d = erstellt.atZone(zone).toLocalDate()
        val jahr = if (d.year == heute.year) "" else " ${d.year}"
        return "Erstellt am ${d.dayOfMonth}. ${MONATE[d.monthValue - 1]}$jahr"
    }

    private val WOCHENTAGE = listOf("Mo.", "Di.", "Mi.", "Do.", "Fr.", "Sa.", "So.")
    private val MONATE = listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember")
}
