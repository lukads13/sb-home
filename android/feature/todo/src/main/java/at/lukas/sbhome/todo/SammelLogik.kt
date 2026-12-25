package at.lukas.sbhome.todo

import java.time.LocalDate

/** Tagesauswahl beim Anlegen einer Aufgabe. */
enum class Wann(val text: String) {
    Heute("Für heute"), Morgen("Morgen"), Woche("In einer Woche"), Offen("Ohne Tag");

    /** Für heute kommt sie in Mein Tag, dafür braucht es keine Frist. */
    fun faellig(heute: LocalDate): LocalDate? = when (this) {
        Heute, Offen -> null
        Morgen -> heute.plusDays(1)
        Woche -> heute.plusWeeks(1)
    }
}

/** Reine Logik für Mein Tag, Wichtig und Geplant (ohne Android, für Unit-Tests). */
object SammelLogik {

    /** Eine Aufgabe in Mein Tag mit ihrem Eintrag (zum Entfernen). */
    data class MeinTagZeile(val aufgabe: Aufgabe, val eintrag: MeinTagEintrag)

    /**
     * Mein Tag von heute: nur Einträge mit `tag == heute`, also um Mitternacht automatisch leer.
     * Reihenfolge: wie hinzugefügt. Erledigte bleiben bis Mitternacht sichtbar (durchgestrichen).
     */
    fun meinTag(eintraege: List<MeinTagEintrag>, aufgaben: List<Aufgabe>, heute: LocalDate): List<MeinTagZeile> {
        val nachId = aufgaben.associateBy { it.id }
        return eintraege.filter { it.tag == heute }
            .sortedBy { it.hinzugefuegt }
            .mapNotNull { e -> nachId[e.aufgabe]?.let { MeinTagZeile(it, e) } }
            .distinctBy { it.aufgabe.id }
    }

    fun eintragHeute(eintraege: List<MeinTagEintrag>, aufgabe: String, heute: LocalDate): MeinTagEintrag? =
        eintraege.firstOrNull { it.aufgabe == aufgabe && it.tag == heute }

    enum class Grund(val titel: String) {
        Ueberfaellig("Überfällig"),
        HeuteFaellig("Heute fällig"),
        Zugewiesen("Dir zugewiesen"),
        VonGestern("Von gestern übrig"),
    }

    data class Vorschlag(val aufgabe: Aufgabe, val grund: Grund)

    /**
     * Vorschläge für Mein Tag. Jede Aufgabe kommt nur einmal vor, beim ersten passenden Grund in
     * dieser Reihenfolge: überfällig, heute fällig, mir zugewiesen, gestern in Mein Tag und noch offen.
     * Was heute schon in Mein Tag steht, fehlt.
     */
    fun vorschlaege(eintraege: List<MeinTagEintrag>, aufgaben: List<Aufgabe>, heute: LocalDate, ichName: String?): List<Vorschlag> {
        val schonDrin = eintraege.filter { it.tag == heute }.map { it.aufgabe }.toSet()
        val gestern = eintraege.filter { it.tag == heute.minusDays(1) }.map { it.aufgabe }.toSet()
        val offen = aufgaben.filter { !it.erledigt && it.id !in schonDrin }
        fun grund(a: Aufgabe): Grund? = when {
            a.faellig != null && a.faellig.isBefore(heute) -> Grund.Ueberfaellig
            a.faellig == heute -> Grund.HeuteFaellig
            ichName != null && a.zustaendig == ichName -> Grund.Zugewiesen
            a.id in gestern -> Grund.VonGestern
            else -> null
        }
        return offen.mapNotNull { a -> grund(a)?.let { Vorschlag(a, it) } }
            .sortedWith(compareBy<Vorschlag> { it.grund.ordinal }.thenBy { it.aufgabe.faellig }.thenBy { it.aufgabe.erstelltAm })
    }

    /** Offenes ohne Tag, für „Irgendwann“ an der Pinnwand: Wichtiges zuerst, dann das Neueste. Was heute in Mein Tag steht, fehlt. */
    fun irgendwann(aufgaben: List<Aufgabe>, eintraege: List<MeinTagEintrag>, heute: LocalDate): List<Aufgabe> {
        val vorgenommen = eintraege.filter { it.tag == heute }.map { it.aufgabe }.toSet()
        return aufgaben.filter { !it.erledigt && it.faellig == null && it.id !in vorgenommen }
            .sortedWith(compareByDescending<Aufgabe> { it.wichtig }.thenByDescending { it.erstelltAm })
    }

    /** Liste, die „Neu“ vorschlägt: die gerade offene, sonst die erste eigene, sonst die erste geteilte. */
    fun vorgeschlageneListe(listen: List<Liste>, offen: String?): Liste? {
        val u = TodoLogik.uebersicht(listen)
        return listen.firstOrNull { it.id == offen } ?: u.meine.firstOrNull() ?: u.geteilt.firstOrNull()
    }

    /** Alle offenen Aufgaben mit Stern, nach Listenname und dann wie in der Liste. */
    fun wichtig(aufgaben: List<Aufgabe>, listen: List<Liste>): List<Aufgabe> {
        val name = listen.associate { it.id to it.name.lowercase() }
        return aufgaben.filter { it.wichtig && !it.erledigt && it.liste in name }
            .sortedWith(compareBy<Aufgabe> { name[it.liste] }.thenBy { it.faellig == null }.thenBy { it.faellig }.thenBy { it.erstelltAm })
    }

    enum class Zeitraum(val titel: String) { Ueberfaellig("Überfällig"), Heute("Heute"), Morgen("Morgen"), Spaeter("Später") }

    /** Alle offenen Aufgaben mit Datum, gruppiert; leere Gruppen fehlen. */
    fun geplant(aufgaben: List<Aufgabe>, heute: LocalDate): List<Pair<Zeitraum, List<Aufgabe>>> {
        val mitDatum = aufgaben.filter { !it.erledigt && it.faellig != null }
            .sortedWith(compareBy<Aufgabe> { it.faellig }.thenBy { it.erstelltAm })
        return mitDatum.groupBy { a ->
            val d = a.faellig!!
            when {
                d.isBefore(heute) -> Zeitraum.Ueberfaellig
                d == heute -> Zeitraum.Heute
                d == heute.plusDays(1) -> Zeitraum.Morgen
                else -> Zeitraum.Spaeter
            }
        }.toList().sortedBy { it.first.ordinal }
    }

    /** Text der Karte auf „Heute“, oder null, wenn es nichts zu zeigen gibt. */
    /** Eine Zeile der Heute-Karte: Aufgabe und was klein darunter steht. */
    data class HeuteZeile(val aufgabe: Aufgabe, val unter: String?)

    /**
     * Zeilen der Heute-Karte: Mein Tag von heute (mit Listenname). Ist Mein Tag leer, die Vorschläge
     * (Grund und Listenname), damit man auch dann direkt abhaken kann.
     */
    fun heuteZeilen(
        eintraege: List<MeinTagEintrag>,
        aufgaben: List<Aufgabe>,
        listen: List<Liste>,
        heute: LocalDate,
        ichName: String?,
    ): List<HeuteZeile> {
        val name = listen.associate { it.id to it.name }
        val meinTag = meinTag(eintraege, aufgaben, heute)
        if (meinTag.isNotEmpty()) return meinTag.map { HeuteZeile(it.aufgabe, name[it.aufgabe.liste]) }
        return vorschlaege(eintraege, aufgaben, heute, ichName).map { v ->
            HeuteZeile(v.aufgabe, listOfNotNull(v.grund.titel, name[v.aufgabe.liste]).joinToString(" · "))
        }
    }

    /** Überschrift der Aufgaben auf „Heute“: Titel, kleiner Stand daneben und, wenn nötig, ein Hinweis darunter. */
    data class HeuteKopf(val titel: String, val stand: String, val hinweis: String)

    fun heuteKopf(zeilen: List<MeinTagZeile>, vorschlaege: List<Vorschlag>): HeuteKopf? = when {
        zeilen.isNotEmpty() -> HeuteKopf(
            titel = "Wann es passt",
            stand = "${zeilen.count { it.aufgabe.erledigt }} von ${zeilen.size}",
            hinweis = vorschlaege.firstOrNull { it.grund == Grund.Ueberfaellig }?.let { "„${it.aufgabe.titel}“ ist überfällig" }.orEmpty(),
        )
        vorschlaege.isNotEmpty() -> HeuteKopf("Passt heute etwas davon?", "", "")
        else -> null
    }
}
