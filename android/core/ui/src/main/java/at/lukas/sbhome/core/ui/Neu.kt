package at.lukas.sbhome.core.ui

/** Wohin ein neuer Eintrag kommt, z. B. eine Liste. */
data class NeuOrt(val id: String, val name: String, val geteilt: Boolean = false)

/** Was nach dem Anlegen passiert. */
data class NeuErgebnis(
    /** Schlüssel des neuen Eintrags, damit er gleich an die Pinnwand kann; null, wenn er das nicht soll. */
    val eintrag: String? = null,
    /** false = nichts angelegt, z. B. weil eine Erlaubnis fehlt; der Text bleibt stehen. */
    val angelegt: Boolean = true,
    /** Das Modul zeigt den Rest, z. B. das Formular für einen Termin. */
    val oeffnen: Boolean = false,
)

/** Was ein Modul beim gemeinsamen „Neu“ auf Heute und an der Pinnwand anbietet. */
data class NeuArt(
    /** „Aufgabe“, „Termin“ … */
    val name: String,
    /** Wie gut der Text passt; die höchste Zahl wird vorgeschlagen, 0 nie. */
    val passt: (NeuText) -> Int,
    /** Der erste ist der Vorschlag; leer = keine Wahl. */
    val orte: List<NeuOrt> = emptyList(),
    /** Der Eintrag kann an einem Tag hängen. */
    val mitTag: Boolean = false,
    /** Der Eintrag nimmt Tag und Uhrzeit aus dem Text. */
    val mitZeit: Boolean = false,
    /** Geht nur mit einer Webadresse. */
    val nurLink: Boolean = false,
    /** Beschriftung des Knopfs. */
    val knopf: String = "Speichern",
    val anlegen: suspend (NeuText, NeuOrt?) -> NeuErgebnis,
)
