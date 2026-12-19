package at.lukas.sbhome.todo

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Reine Logik für Erinnerungen (ohne Android, für Unit-Tests). */
object ErinnerLogik {
    val MORGENS: LocalTime = LocalTime.of(9, 0)
    private val ABENDS: LocalTime = LocalTime.of(18, 0)
    private val SPAETESTENS: LocalTime = LocalTime.of(23, 0)

    /** Eine Wahl im Blatt „Erinnern“. `zeit` null = „Datum und Uhrzeit wählen“. */
    data class Option(val text: String, val zeit: LocalDateTime?, val geht: Boolean = true, val hinweis: String = "")

    /**
     * Die Auswahl wie im Mockup: später heute (18 Uhr, abends eine Stunde später zur vollen Stunde),
     * morgen 9 Uhr, 1 Tag oder 1 Woche vor dem Fälligkeitstag um 9 Uhr, eigenes Datum und Uhrzeit.
     */
    fun optionen(jetzt: LocalDateTime, faellig: LocalDate?): List<Option> {
        val heute = jetzt.toLocalDate()
        val spaeter = spaeterHeute(jetzt)
        fun vorher(tage: Long, text: String): Option {
            if (faellig == null) return Option(text, null, geht = false, hinweis = "erst mit Fälligkeitsdatum")
            val t = faellig.minusDays(tage).atTime(MORGENS)
            return if (t.isAfter(jetzt)) Option(text, t, hinweis = text(t, heute)) else Option(text, t, geht = false, hinweis = "schon vorbei")
        }
        return listOf(
            if (spaeter != null) Option("Später heute", spaeter, hinweis = text(spaeter, heute)) else Option("Später heute", null, geht = false, hinweis = "zu spät für heute"),
            heute.plusDays(1).atTime(MORGENS).let { Option("Morgen", it, hinweis = text(it, heute)) },
            vorher(1, "1 Tag vorher"),
            vorher(7, "1 Woche vorher"),
            Option("Datum und Uhrzeit wählen", null),
        )
    }

    /** 18 Uhr, oder ab 17 Uhr die übernächste volle Stunde; nach 22 Uhr gibt es kein „später heute“ mehr. */
    fun spaeterHeute(jetzt: LocalDateTime): LocalDateTime? {
        val achtzehn = jetzt.toLocalDate().atTime(ABENDS)
        if (jetzt.isBefore(achtzehn.minusHours(1))) return achtzehn
        val t = jetzt.truncatedTo(ChronoUnit.HOURS).plusHours(2)
        return if (t.toLocalDate() == jetzt.toLocalDate() && !t.toLocalTime().isAfter(SPAETESTENS)) t else null
    }

    /** „Heute, 18:00“, „Morgen, 9:00“, „Mo., 21.12., 9:00“. */
    fun text(t: LocalDateTime, heute: LocalDate): String {
        val uhr = "%d:%02d".format(t.hour, t.minute)
        return when (t.toLocalDate()) {
            heute -> "Heute, $uhr"
            heute.plusDays(1) -> "Morgen, $uhr"
            else -> "${TodoLogik.datumKurz(t.toLocalDate())}, $uhr"
        }
    }

    /**
     * Erinnert dieses Handy an die Aufgabe? Eigene Liste: ja. Geteilte Liste: bei beiden, außer jemand
     * ist zuständig, dann nur bei dieser Person (entschieden von Lukas am 18.12.2026).
     */
    fun fuerMich(a: Aufgabe, liste: Liste?, ichName: String?): Boolean {
        if (liste == null) return false
        if (!liste.geteilt) return true
        return a.zustaendig == null || a.zustaendig == ichName
    }

    /** Welche Erinnerungen dieses Handy planen muss: offene Aufgaben mit Erinnerung in der Zukunft, die mich betreffen. */
    fun zuPlanen(aufgaben: List<Aufgabe>, listen: List<Liste>, ichName: String?, jetzt: Instant): Map<String, Instant> {
        val nachId = listen.associateBy { it.id }
        return aufgaben.filter { a ->
            val e = a.erinnerung
            !a.erledigt && e != null && e.isAfter(jetzt) && fuerMich(a, nachId[a.liste], ichName)
        }.associate { it.id to it.erinnerung!! }
    }

    /** Was sich gegenüber dem bisher Geplanten ändert. */
    data class Plan(val neu: Map<String, Instant>, val weg: Set<String>)

    fun abgleichen(bisher: Map<String, Instant>, soll: Map<String, Instant>): Plan =
        Plan(neu = soll.filter { (id, t) -> bisher[id] != t }, weg = bisher.keys - soll.keys)

    fun zuInstant(t: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): Instant = t.atZone(zone).toInstant()
}
