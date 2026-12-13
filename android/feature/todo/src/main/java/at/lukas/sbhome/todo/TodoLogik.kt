package at.lukas.sbhome.todo

import java.time.Instant
import java.time.LocalDate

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
            else -> "%s, %d.%d.".format(WOCHENTAGE[datum.dayOfWeek.value - 1], datum.dayOfMonth, datum.monthValue)
        }
    }

    private val WOCHENTAGE = listOf("Mo.", "Di.", "Mi.", "Do.", "Fr.", "Sa.", "So.")
}
