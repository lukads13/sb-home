package at.lukas.sbhome.todo

/** Suche über alle Listen (ohne Android, für Unit-Tests). */
object SuchLogik {

    /** Ein Treffer. `fund` sagt, wo der Suchtext steht, wenn nicht im Titel („Schritt: …“, „Beschreibung: …“). */
    data class Treffer(val aufgabe: Aufgabe, val fund: String? = null)

    data class Gruppe(val liste: Liste, val treffer: List<Treffer>)

    /**
     * Jedes Wort der Frage muss irgendwo in Titel, Schritten oder Beschreibung stehen (Groß- und
     * Kleinschreibung egal). Gruppiert nach Liste, in der Reihenfolge der Übersicht (eigene, dann
     * geteilte). In einer Gruppe: offene wie in der Liste, danach erledigte (nur mit `mitErledigten`).
     */
    fun suchen(aufgaben: List<Aufgabe>, listen: List<Liste>, frage: String, mitErledigten: Boolean): List<Gruppe> {
        val woerter = woerter(frage)
        if (woerter.isEmpty()) return emptyList()
        val u = TodoLogik.uebersicht(listen)
        return (u.meine + u.geteilt).mapNotNull { l ->
            val offen = TodoLogik.offen(aufgaben, l.id)
            val erledigt = if (mitErledigten) TodoLogik.erledigt(aufgaben, l.id) else emptyList()
            val treffer = (offen + erledigt).mapNotNull { treffer(it, woerter) }
            if (treffer.isEmpty()) null else Gruppe(l, treffer)
        }
    }

    fun anzahl(gruppen: List<Gruppe>): Int = gruppen.sumOf { it.treffer.size }

    /** „3 Treffer in 2 Listen“. */
    fun zusammenfassung(gruppen: List<Gruppe>): String {
        val n = anzahl(gruppen)
        val l = gruppen.size
        return "$n Treffer in $l " + if (l == 1) "Liste" else "Listen"
    }

    internal fun woerter(frage: String): List<String> =
        frage.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }

    private fun treffer(a: Aufgabe, woerter: List<String>): Treffer? {
        val titel = a.titel.lowercase()
        val schritte = a.schritte.map { it.text }
        val alles = (listOf(a.titel, a.beschreibung) + schritte).joinToString("\n").lowercase()
        if (!woerter.all { it in alles }) return null
        val fehlt = woerter.firstOrNull { it !in titel } ?: return Treffer(a)
        schritte.firstOrNull { fehlt in it.lowercase() }?.let { return Treffer(a, "Schritt: $it") }
        return Treffer(a, "Beschreibung: " + ausschnitt(a.beschreibung, fehlt))
    }

    /** Eine Zeile aus dem Text rund um das Wort, höchstens etwa 80 Zeichen. */
    internal fun ausschnitt(text: String, wort: String, laenge: Int = 80): String {
        val flach = text.replace(Regex("\\s+"), " ").trim()
        val pos = flach.lowercase().indexOf(wort)
        if (flach.length <= laenge || pos < 0) return if (flach.length <= laenge) flach else flach.take(laenge).trimEnd() + " …"
        val start = (pos - laenge / 3).coerceAtLeast(0)
        val ende = (start + laenge).coerceAtMost(flach.length)
        return (if (start > 0) "… " else "") + flach.substring(start, ende).trim() + (if (ende < flach.length) " …" else "")
    }
}
