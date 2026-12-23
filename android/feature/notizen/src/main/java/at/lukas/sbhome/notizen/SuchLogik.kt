package at.lukas.sbhome.notizen

import java.time.Instant

/** Suche über alle Notizen, auch archivierte, und Regeln für Labels (ohne Android, für Unit-Tests). */
object SuchLogik {

    /** [fund] ist die erste passende Zeile, wenn der Suchtext nicht schon im Titel steht. */
    data class Treffer(val notiz: Notiz, val fund: String?)

    data class Ergebnis(val aktuell: List<Treffer>, val archiv: List<Treffer>) {
        val anzahl get() = aktuell.size + archiv.size
    }

    /** Jedes Wort muss in Titel, Text, Quelle oder einem Label stehen. Der Papierkorb bleibt außen vor. */
    fun suchen(alle: List<Notiz>, labels: List<Label>, frage: String, jetzt: Instant): Ergebnis {
        val woerter = woerter(frage)
        if (woerter.isEmpty()) return Ergebnis(emptyList(), emptyList())
        val namen = labels.associate { it.id to it.name }
        val treffer = alle.filter { NotizLogik.ort(it, jetzt) != Ort.Papierkorb }
            .mapNotNull { treffer(it, namen, woerter) }
            // Im Titel gefunden zählt mehr als im Text, danach das zuletzt Geänderte
            .sortedWith(compareBy<Treffer> { it.fund != null }.thenByDescending { it.notiz.geaendertAm }.thenBy { it.notiz.id })
        val (archiv, aktuell) = treffer.partition { NotizLogik.ort(it.notiz, jetzt) == Ort.Archiv }
        return Ergebnis(aktuell, archiv)
    }

    fun woerter(frage: String): List<String> = frage.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }

    private fun treffer(n: Notiz, namen: Map<String, String>, woerter: List<String>): Treffer? {
        val zeilen = NotizLogik.zeilen(n.text)
        val titel = NotizLogik.anzeigeTitel(n).lowercase()
        val label = n.labels.mapNotNull(namen::get)
        val alles = (listOf(titel, n.quelleTitel, n.quelleUrl) + label + zeilen).joinToString("\n").lowercase()
        if (!woerter.all { it in alles }) return null
        val fehlt = woerter.firstOrNull { it !in titel } ?: return Treffer(n, null)
        val zeile = zeilen.firstOrNull { fehlt in it.lowercase() }
        return Treffer(
            n,
            when {
                zeile != null -> ausschnitt(zeile, fehlt)
                label.any { fehlt in it.lowercase() } -> "Label: " + label.first { fehlt in it.lowercase() }
                else -> "Quelle: " + n.quelleTitel.ifEmpty { n.quelleUrl }
            },
        )
    }

    /** Höchstens etwa 100 Zeichen rund um das Wort. */
    internal fun ausschnitt(zeile: String, wort: String, laenge: Int = 100): String {
        if (zeile.length <= laenge) return zeile
        val start = (zeile.lowercase().indexOf(wort) - laenge / 3).coerceIn(0, zeile.length - laenge)
        val ende = start + laenge
        return (if (start > 0) "… " else "") + zeile.substring(start, ende).trim() + (if (ende < zeile.length) " …" else "")
    }

    // --- Labels ---

    fun sortiert(labels: List<Label>): List<Label> = labels.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, Label::name))

    /** Gibt es den Namen schon, wird dieses Label genommen statt ein zweites angelegt. */
    fun mitName(labels: List<Label>, name: String): Label? = labels.firstOrNull { it.name.trim().equals(name.trim(), ignoreCase = true) }

    fun umschalten(n: Notiz, label: String): Notiz = n.copy(labels = if (label in n.labels) n.labels - label else n.labels + label)

    /** Labels, die in dieser Liste vorkommen, für die Filterleiste. */
    fun benutzt(labels: List<Label>, notizen: List<Notiz>): List<Label> {
        val ids = notizen.flatMap { it.labels }.toSet()
        return sortiert(labels.filter { it.id in ids })
    }
}
