package at.lukas.sbhome.ui

/** Eine eben abgehakte Zeile, die noch kurz an ihrer Stelle stehen bleibt (mit „Rückgängig“). */
data class Kuerzlich<T>(val position: Int, val zeile: T)

object HeuteZeilenLogik {
    /** Ab so vielen Zeilen wird die Liste einer Karte scrollbar. */
    const val SICHTBAR = 5

    /** So lange bleibt eine abgehakte Zeile stehen. */
    const val STEHEN_MS = 4_000L

    /**
     * Die Zeilen des Moduls plus eben abgehakte, die das Modul schon entfernt hat, an ihrer alten Stelle.
     * Hat das Modul die Zeile noch (z. B. durchgestrichen), gilt seine.
     */
    fun <T> mitKuerzlich(zeilen: List<T>, kuerzlich: List<Kuerzlich<T>>, id: (T) -> String): List<T> {
        val da = zeilen.map(id).toSet()
        val ergebnis = zeilen.toMutableList()
        kuerzlich
            .filter { id(it.zeile) !in da }
            .sortedBy { it.position }
            .forEach { ergebnis.add(it.position.coerceIn(0, ergebnis.size), it.zeile) }
        return ergebnis
    }
}
