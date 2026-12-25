package at.lukas.sbhome.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** Extras im Intent, mit denen eine Benachrichtigung ein Modul und eine Stelle darin öffnet. */
const val ZIEL_MODUL = "sbhome_ziel_modul"
const val ZIEL_SEITE = "sbhome_ziel_seite"

/**
 * Eine Zeile einer Heute-Karte, z. B. eine Aufgabe aus „Mein Tag“. Mit [abhaken] zeigt die Hülle ein
 * Häkchen; das Modul erledigt über seine Warteschlange, also auch offline. `ziel` öffnet die Stelle im Modul.
 */
data class KartenZeile(
    val id: String,
    val text: String,
    val unter: String? = null,
    val erledigt: Boolean = false,
    val ziel: String? = null,
    val abhaken: ((Boolean) -> Unit)? = null,
)

/**
 * Eine Karte, die ein Modul auf „Heute“ zeigt. `ziel` geht beim Antippen an die Seite des Moduls.
 * [stand] steht klein neben dem Titel, z. B. „1 von 3“.
 * Mit [zeilen] zeigt die Hülle darunter eine Liste (ab 5 Zeilen scrollbar); ohne bleibt es bei Titel und Text.
 */
data class HeuteKarte(
    val modul: String,
    val farbe: Color,
    val titel: String,
    /** Leise Zeile unter dem Titel, leer lässt sie weg. */
    val text: String,
    val ziel: String? = null,
    val zeilen: List<KartenZeile> = emptyList(),
    val stand: String = "",
)

/**
 * Schnittstelle zwischen Hülle und Modul. Die Hülle kennt nur diese Schnittstelle und die Liste
 * der eingebauten Module, keine Seiten oder ViewModels der Module.
 */
interface SbModul {
    /** Fest und kurz, z. B. "leseliste"; auch Ziel von Benachrichtigungen. */
    val id: String
    val titel: String
    /** Eine Zeile für „Module anordnen“. */
    val beschreibung: String
    val symbol: ImageVector
    /** Modulfarbe für Schrift und Symbole auf dem Blatt. Beide als `get()`, sie wechseln mit dem Theme. */
    val farbe: Color
    /** Helle Modulfarbe als Fläche, z. B. für die Lasche; darauf steht `Farben.AufFarbe`. */
    val flaeche: Color
    /** false = gemergt, aber am Handy noch ausgeblendet. */
    val sichtbar: Boolean get() = true

    /** Die Seite des Moduls. `ziel` kommt von einer Heute-Karte oder Benachrichtigung, sonst null. */
    @Composable
    fun Seite(modifier: Modifier, ziel: String?, zurueck: () -> Unit)

    /**
     * true = das Modul hat eine Einstellungsseite. Sie öffnet sich über den Regler oben rechts im Umschlag,
     * solange das Modul zu sehen ist. Ohne eigene Seite öffnet der Regler die Einstellungen der App.
     */
    val hatEinstellungen: Boolean get() = false

    /** Optional: die Einstellungsseite, z. B. „Kalender auswählen“. Die Hülle öffnet sie. */
    @Composable
    fun Einstellungen(modifier: Modifier, zurueck: () -> Unit) {}

    /** Optional: Karten für „Heute“, z. B. fällige Wiedervorlagen. */
    @Composable
    fun heuteKarten(): List<HeuteKarte> = emptyList()

    /** Optional: Karten, die ohne Anheften an der Pinnwand hängen, z. B. „Irgendwann“. */
    @Composable
    fun pinnKarten(): List<PinnKarte> = emptyList()

    /**
     * Optional: die angehefteten Einträge [eintraege] dieses Moduls. Was es nicht (mehr) gibt oder diese Person
     * nicht sehen darf, fehlt einfach im Ergebnis.
     */
    @Composable
    fun pinnZettel(eintraege: Set<String>): List<PinnZettel> = emptyList()

    /**
     * Optional: Treffer für die gemeinsame Suche und die Sammlungen, die besten zuerst. Nur, was die Person auch
     * sonst sieht. [frage] ist nie leer.
     */
    @Composable
    fun suchen(frage: String): List<SuchTreffer> = emptyList()

    /** true = das Modul hat dazu eine eigene, ausführliche Suche ([ZIEL_SUCHE]). */
    val hatSuche: Boolean get() = false

    /** Optional: der Eintrag, den das gemeinsame „Neu“ hier anlegen kann; null, solange es nicht geht. */
    @Composable
    fun neuArt(): NeuArt? = null

    /** Optional: kleine Zahl an der Lasche für das, was heute noch offen ist. 0 = keine. */
    @Composable
    fun laschenZahl(): Int = 0
}
