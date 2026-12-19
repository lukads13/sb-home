package at.lukas.sbhome.todo

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Regel einer wiederkehrenden Aufgabe. Am Heimserver liegt sie als JSON im Feld `wiederholung`:
 * `{"art":"woche","abstand":1,"tage":[2],"modus":"plan","monatstag":31}`.
 *
 * - `nach Plan`: Der nächste Termin folgt dem Plan, egal wann abgehakt wurde (Müll, Rechnungen).
 * - `ab Erledigen`: Der Abstand zählt ab dem Tag des Abhakens (Pflanzen gießen).
 */
data class Wiederholung(
    val art: WArt,
    val abstand: Int = 1,
    /** Nur bei Woche und Wochentags: an welchen Tagen. Leer = am Wochentag des Fälligkeitsdatums. */
    val tage: Set<DayOfWeek> = emptySet(),
    val abErledigen: Boolean = false,
    /** Nur bei Monat: gewünschter Tag im Monat, damit der 31. nach dem Februar wieder der 31. ist. */
    val monatstag: Int? = null,
) {
    enum class WArt(val json: String, val text: String, val einzahl: String, val mehrzahl: String) {
        Tag("tag", "Täglich", "Tag", "Tage"),
        Werktag("werktag", "Wochentags", "Woche", "Wochen"),
        Woche("woche", "Wöchentlich", "Woche", "Wochen"),
        Monat("monat", "Monatlich", "Monat", "Monate"),
        Jahr("jahr", "Jährlich", "Jahr", "Jahre"),
    }

    fun json(): JsonObject = JsonObject(
        buildMap {
            put("art", JsonPrimitive(art.json))
            put("abstand", JsonPrimitive(abstand))
            put("tage", JsonArray(tage.sorted().map { JsonPrimitive(it.value) }))
            put("modus", JsonPrimitive(if (abErledigen) "erledigen" else "plan"))
            monatstag?.let { put("monatstag", JsonPrimitive(it)) }
        },
    )

    companion object {
        val WERKTAGE = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)

        fun aus(o: JsonObject?): Wiederholung? {
            if (o == null) return null
            val artText = (o["art"] as? JsonPrimitive)?.contentOrNull ?: return null
            val art = WArt.entries.firstOrNull { it.json == artText } ?: return null
            val tage = (o["tage"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.intOrNull?.takeIf { n -> n in 1..7 }?.let(DayOfWeek::of) }?.toSet().orEmpty()
            return Wiederholung(
                art = art,
                abstand = ((o["abstand"] as? JsonPrimitive)?.intOrNull ?: 1).coerceIn(1, 99),
                tage = if (art == WArt.Werktag) WERKTAGE else tage,
                abErledigen = (o["modus"] as? JsonPrimitive)?.contentOrNull == "erledigen",
                monatstag = (o["monatstag"] as? JsonPrimitive)?.intOrNull?.takeIf { it in 1..31 },
            )
        }

        /** Neue Regel aus der Auswahl; Woche merkt sich den Tag des Fälligkeitsdatums, Monat den Monatstag. */
        fun vorlage(art: WArt, faellig: LocalDate): Wiederholung = when (art) {
            WArt.Werktag -> Wiederholung(art, tage = WERKTAGE)
            WArt.Woche -> Wiederholung(art, tage = setOf(faellig.dayOfWeek))
            WArt.Monat -> Wiederholung(art, monatstag = faellig.dayOfMonth)
            else -> Wiederholung(art)
        }
    }
}

object WiederholLogik {

    /** Kurzer Text, z. B. „Jeden Dienstag“, „Alle 2 Wochen am Mo, Do“, „Alle 3 Tage nach dem Abhaken“. */
    fun text(w: Wiederholung): String {
        val einheit = if (w.abstand > 1) w.art.mehrzahl else w.art.einzahl
        if (w.abErledigen) return if (w.abstand == 1) "${w.art.text} nach dem Abhaken" else "Alle ${w.abstand} $einheit nach dem Abhaken"
        return when (w.art) {
            Wiederholung.WArt.Werktag -> if (w.abstand == 1) "Wochentags" else "Alle ${w.abstand} Wochen, Mo bis Fr"
            Wiederholung.WArt.Woche -> {
                val tage = w.tage.sorted()
                when {
                    tage.isEmpty() -> if (w.abstand == 1) "Wöchentlich" else "Alle ${w.abstand} Wochen"
                    w.abstand == 1 && tage.size == 1 -> "Jeden ${TAGE_LANG[tage[0].value - 1]}"
                    w.abstand == 1 -> "Jede Woche am ${tage.joinToString(", ") { TAGE_KURZ[it.value - 1] }}"
                    else -> "Alle ${w.abstand} Wochen am ${tage.joinToString(", ") { TAGE_KURZ[it.value - 1] }}"
                }
            }
            Wiederholung.WArt.Monat -> {
                val tag = w.monatstag?.let { " am $it." }.orEmpty()
                (if (w.abstand == 1) "Monatlich" else "Alle ${w.abstand} Monate") + tag
            }
            else -> if (w.abstand == 1) w.art.text else "Alle ${w.abstand} $einheit"
        }
    }

    /**
     * Nächster Termin nach dem Abhaken am Tag `heute`.
     * Nach Plan: so lange einen Schritt weiter, bis der Termin nach heute liegt (verspätet abgehakt
     * springt also auf den nächsten Plan-Termin, nicht auf einen vergangenen).
     * Ab Erledigen: ein Schritt ab heute.
     */
    fun naechster(w: Wiederholung, faellig: LocalDate?, heute: LocalDate): LocalDate {
        if (w.abErledigen) {
            // ab Erledigen zählt nur der Abstand, nicht die Wochentage oder der Monatstag
            val ohneTage = if (w.art == Wiederholung.WArt.Woche) w.copy(tage = emptySet()) else w
            return schritt(ohneTage, heute, heute.dayOfMonth)
        }
        var d = faellig ?: heute
        val anker = w.monatstag ?: d.dayOfMonth
        var sicherheit = 0
        do {
            d = schritt(w, d, anker)
            sicherheit++
        } while (!d.isAfter(heute) && sicherheit < 5000)
        return d
    }

    /** Erster Termin, wenn eine Aufgabe ohne Datum eine Regel bekommt: heute oder der nächste passende Wochentag. */
    fun startTermin(w: Wiederholung, heute: LocalDate): LocalDate {
        val tage = if (w.art == Wiederholung.WArt.Werktag) Wiederholung.WERKTAGE else w.tage
        if (w.abErledigen || tage.isEmpty() || heute.dayOfWeek in tage) return heute
        return tage.minOf { heute.with(TemporalAdjusters.next(it)) }
    }

    /** Ein Schritt im Plan ab `von`. */
    fun schritt(w: Wiederholung, von: LocalDate, ankerTag: Int = von.dayOfMonth): LocalDate = when (w.art) {
        Wiederholung.WArt.Tag -> von.plusDays(w.abstand.toLong())
        Wiederholung.WArt.Werktag, Wiederholung.WArt.Woche -> wochenSchritt(w, von)
        Wiederholung.WArt.Monat -> {
            val m = von.plusMonths(w.abstand.toLong())
            m.withDayOfMonth(minOf(ankerTag, m.lengthOfMonth()))
        }
        Wiederholung.WArt.Jahr -> von.plusYears(w.abstand.toLong())
    }

    private fun wochenSchritt(w: Wiederholung, von: LocalDate): LocalDate {
        val tage = if (w.art == Wiederholung.WArt.Werktag) Wiederholung.WERKTAGE else w.tage
        if (tage.isEmpty()) return von.plusWeeks(w.abstand.toLong())
        // noch ein späterer Tag in derselben Woche?
        tage.sorted().firstOrNull { it > von.dayOfWeek }?.let { return von.with(TemporalAdjusters.nextOrSame(it)) }
        // sonst in der Woche, die `abstand` Wochen weiter liegt, am ersten gewählten Tag
        val montag = von.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).plusWeeks(w.abstand.toLong())
        return montag.with(TemporalAdjusters.nextOrSame(tage.min()))
    }

    /** Ergebnis des Abhakens einer wiederkehrenden Aufgabe. */
    data class Abgehakt(val kopie: Aufgabe, val naechste: Aufgabe)

    /**
     * Abhaken einer wiederkehrenden Aufgabe: Eine erledigte Kopie kommt in „Erledigt“, die Aufgabe
     * selbst bleibt offen mit dem nächsten Termin und zurückgesetzten Schritten. Haken zwei Handys
     * offline ab, schicken beide denselben neuen Termin; er wird also nur einmal weitergeschoben.
     */
    fun abhaken(
        a: Aufgabe,
        w: Wiederholung,
        kopieId: String,
        jetzt: Instant,
        heute: LocalDate,
        zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    ): Abgehakt {
        val kopie = a.copy(
            id = kopieId,
            erledigt = true,
            erledigtAm = jetzt,
            wiederholung = null,
            kopieVon = a.id,
            erinnerung = null,
        )
        val neuFaellig = naechster(w, a.faellig, heute)
        // Die Erinnerung rückt um so viele Tage mit wie der Termin (gleiche Uhrzeit, z. B. „1 Tag vorher, 9:00“).
        val tage = java.time.temporal.ChronoUnit.DAYS.between(a.faellig ?: heute, neuFaellig)
        val naechste = a.copy(
            faellig = neuFaellig,
            erinnerung = a.erinnerung?.let { e ->
                e.atZone(zone).plusDays(tage).toInstant()
            },
            schritte = a.schritte.map { it.copy(erledigt = false) },
            erledigt = false,
            erledigtAm = null,
        )
        return Abgehakt(kopie, naechste)
    }

    val TAGE_KURZ = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
    val TAGE_LANG = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")
}
