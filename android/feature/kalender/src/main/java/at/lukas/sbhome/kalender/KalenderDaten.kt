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
)
