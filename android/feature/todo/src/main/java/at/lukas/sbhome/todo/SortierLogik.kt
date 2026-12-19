package at.lukas.sbhome.todo

import java.text.Collator
import java.time.LocalDate
import java.util.Locale

/** Wie die offenen Aufgaben einer Liste sortiert sind. Gilt pro Liste und wird am Handy gemerkt. */
enum class Sortierung(val text: String, val erklaerung: String) {
    Faelligkeit("Fälligkeit", "Mit Datum zuerst, früheste oben"),
    Erstellt("Erstelldatum", "Neueste zuerst"),
    Alphabetisch("Alphabetisch", "A bis Z"),
    MeinTag("Zu Mein Tag hinzugefügt", "Was heute in Mein Tag steht, zuerst"),
    ;

    companion object {
        fun aus(name: String?): Sortierung = entries.firstOrNull { it.name == name } ?: Faelligkeit
    }
}

/** Sortieren und Verschieben (ohne Android, für Unit-Tests). */
object SortierLogik {

    private val deutsch = Collator.getInstance(Locale.GERMAN).apply { strength = Collator.SECONDARY }

    /**
     * Offene Aufgaben einer Liste in der gewählten Reihenfolge. Bei „Zu Mein Tag hinzugefügt“ kommt
     * zuerst, was heute in Mein Tag steht (in der Reihenfolge des Hinzufügens), dann der Rest, neueste zuerst.
     */
    fun offen(aufgaben: List<Aufgabe>, liste: String, art: Sortierung, meinTag: List<MeinTagEintrag>, heute: LocalDate): List<Aufgabe> {
        val offen = TodoLogik.offen(aufgaben, liste)
        return when (art) {
            Sortierung.Faelligkeit -> offen
            Sortierung.Erstellt -> offen.sortedByDescending { it.erstelltAm }
            Sortierung.Alphabetisch -> offen.sortedWith { a, b -> deutsch.compare(a.titel, b.titel) }
            Sortierung.MeinTag -> {
                val wann = meinTag.filter { it.tag == heute }.groupBy { it.aufgabe }.mapValues { e -> e.value.minOf { it.hinzugefuegt } }
                offen.sortedWith(compareBy<Aufgabe> { wann[it.id] == null }.thenBy { wann[it.id] }.thenByDescending { it.erstelltAm })
            }
        }
    }

    /** Listen, in die eine Aufgabe aus `von` wandern kann: alle anderen, eigene zuerst. */
    fun ziele(listen: List<Liste>, von: String): List<Liste> {
        val u = TodoLogik.uebersicht(listen)
        return (u.meine + u.geteilt).filter { it.id != von }
    }

    /** Die Aufgabe in der neuen Liste. „Zuständig“ gibt es nur in geteilten Listen. */
    fun verschieben(a: Aufgabe, ziel: Liste): Aufgabe =
        a.copy(liste = ziel.id, zustaendig = if (ziel.geteilt) a.zustaendig else null)
}
