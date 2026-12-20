package at.lukas.sbhome.todo

import at.lukas.sbhome.core.daten.ZeitEintrag
import java.time.LocalDate

/** Reine Logik zu [TodoZeitQuelle] (ohne Android, für Unit-Tests). */
object TodoZeit {
    /** Sprungziel auf eine Aufgabe, für Heute-Karte, Kalender und Benachrichtigungen. */
    const val ZIEL_AUFGABE = "aufgabe/"

    /** Id der Aufgabe aus einem Ziel „aufgabe/<id>“ (frühere Benachrichtigungen: „aufgabe:<id>“), sonst null. */
    fun aufgabeAusZiel(ziel: String?): String? = when {
        ziel == null -> null
        ziel.startsWith(ZIEL_AUFGABE) -> ziel.removePrefix(ZIEL_AUFGABE)
        ziel.startsWith("aufgabe:") -> ziel.removePrefix("aufgabe:")
        else -> null
    }?.takeIf { it.isNotBlank() }

    /** Nur Aufgaben mit Fälligkeitsdatum im Zeitraum; erledigte mit `erledigt = true`. Ziel öffnet die Aufgabe. */
    fun eintraege(aufgaben: List<Aufgabe>, von: LocalDate, bis: LocalDate, farbe: Long): List<ZeitEintrag> =
        aufgaben.mapNotNull { a ->
            val tag = a.faellig ?: return@mapNotNull null
            if (tag.isBefore(von) || tag.isAfter(bis)) return@mapNotNull null
            ZeitEintrag(
                modul = "todo",
                id = a.id,
                titel = a.titel,
                tag = tag,
                farbe = farbe,
                erledigt = a.erledigt,
                ziel = ZIEL_AUFGABE + a.id,
            )
        }
}
