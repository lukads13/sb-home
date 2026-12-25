package at.lukas.sbhome.kalender

/** Ein Kalender am Handy, z. B. ein Google-Kalender. `farbe` als ARGB. */
data class KalenderInfo(
    val id: Long,
    val name: String,
    val konto: String,
    val farbe: Int,
    val schreibbar: Boolean,
)

/** Alles, was die Detailseite zu einem Vorkommen eines Termins zeigt. */
data class TerminDetails(
    val termin: Termin,
    val beschreibung: String,
    val wiederkehrend: Boolean,
    val erinnerungen: List<Int>,
    val schreibbar: Boolean,
    /** Kennung bei Google, auf allen Handys gleich; null, solange der Termin noch nicht synchronisiert ist. */
    val syncId: String? = null,
)

/** Was im Modul dauerhaft eingestellt ist. `aus` = ausgeblendete Kalender, `standard` = Kalender für neue Termine. */
data class KalenderEinstellungen(
    val aus: Set<Long> = emptySet(),
    val start: Ansicht = Ansicht.Woche,
    val standard: Long? = null,
    val wochenbeginn: java.time.DayOfWeek = java.time.DayOfWeek.MONDAY,
    /** To-dos anderer Module im Kalender zeigen (Menü „To-dos anzeigen“). */
    val todos: Boolean = true,
)
