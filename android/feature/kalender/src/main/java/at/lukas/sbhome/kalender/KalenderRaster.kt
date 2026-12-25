package at.lukas.sbhome.kalender

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.IsoFields
import java.time.temporal.TemporalAdjusters

/** Die Ansichten im Modul, in der Reihenfolge des Umschalters. */
enum class Ansicht(val text: String) {
    Tag("Tag"),
    Woche("Woche"),
    ZweiWochen("2 Wochen"),
    Monat("Monat"),
}

/** Ein Termin mit seinem Platz in einer Tagesspalte: senkrecht `von` bis `bis` (0..1 des Tages), waagrecht Spalte `spalte` von `spalten`. */
data class Platziert(
    val termin: Termin,
    val von: Float,
    val bis: Float,
    val spalte: Int,
    val spalten: Int,
)

/** Reine Kalender-Rechnerei für die Ansichten, ohne Android. */
object KalenderRaster {
    private val monate = listOf(
        "Jänner", "Februar", "März", "April", "Mai", "Juni",
        "Juli", "August", "September", "Oktober", "November", "Dezember",
    )
    private val monateKurz = listOf("Jän", "Feb", "März", "Apr", "Mai", "Juni", "Juli", "Aug", "Sep", "Okt", "Nov", "Dez")
    private val wochentage = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")
    private val wochentageKurz = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")

    fun monat(d: LocalDate): String = monate[d.monthValue - 1]
    fun wochentag(d: LocalDate): String = wochentage[d.dayOfWeek.value - 1]
    fun wochentagKurz(d: LocalDate): String = wochentageKurz[d.dayOfWeek.value - 1]

    /** Kalenderwoche nach ISO (Montag bis Sonntag), wie in Österreich und Deutschland üblich. */
    fun kw(d: LocalDate): Int = d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)

    fun wochenStart(d: LocalDate, beginn: DayOfWeek = DayOfWeek.MONDAY): LocalDate =
        d.with(TemporalAdjusters.previousOrSame(beginn))

    /** Alle Tage des Monatsrasters: volle Wochen vom ersten bis zum letzten Tag des Monats (35 oder 42 Tage, selten 28). */
    fun monatsTage(d: LocalDate, beginn: DayOfWeek = DayOfWeek.MONDAY): List<LocalDate> {
        val erster = d.withDayOfMonth(1)
        val start = wochenStart(erster, beginn)
        val letzter = d.with(TemporalAdjusters.lastDayOfMonth())
        val ende = wochenStart(letzter, beginn).plusDays(7)
        return generateSequence(start) { it.plusDays(1) }.takeWhile { it.isBefore(ende) }.toList()
    }

    /** Die Tage, die eine Ansicht rund um `d` zeigt. */
    fun tage(ansicht: Ansicht, d: LocalDate, beginn: DayOfWeek = DayOfWeek.MONDAY): List<LocalDate> = when (ansicht) {
        Ansicht.Tag -> listOf(d)
        Ansicht.Woche -> (0L until 7L).map { wochenStart(d, beginn).plusDays(it) }
        Ansicht.ZweiWochen -> (0L until 14L).map { wochenStart(d, beginn).plusDays(it) }
        Ansicht.Monat -> monatsTage(d, beginn)
    }

    /** Einen Zeitraum vor (`schritt` = 1) oder zurück (-1). Im Monat bleibt der Tag, soweit es ihn gibt. */
    fun weiter(ansicht: Ansicht, d: LocalDate, schritt: Int): LocalDate = when (ansicht) {
        Ansicht.Tag -> d.plusDays(schritt.toLong())
        Ansicht.Woche -> d.plusWeeks(schritt.toLong())
        Ansicht.ZweiWochen -> d.plusWeeks(2L * schritt)
        Ansicht.Monat -> d.plusMonths(schritt.toLong())
    }

    /** Text zwischen den Pfeilen, z. B. „KW 51 · 14. bis 20. Dez“. */
    fun titel(ansicht: Ansicht, d: LocalDate, beginn: DayOfWeek = DayOfWeek.MONDAY): String {
        val t = tage(ansicht, d, beginn)
        return when (ansicht) {
            Ansicht.Tag -> "${wochentag(d)}, ${d.dayOfMonth}. ${monat(d)}"
            Ansicht.Woche -> "KW ${kw(t.first())} · ${spanne(t.first(), t.last())}"
            Ansicht.ZweiWochen -> spanne(t.first(), t.last())
            Ansicht.Monat -> "${monat(d)} ${d.year}"
        }
    }

    /** „14. bis 20. Dez“ oder über den Monatswechsel „28. Dez bis 3. Jän“. */
    fun spanne(von: LocalDate, bis: LocalDate): String =
        if (von.month == bis.month) "${von.dayOfMonth}. bis ${bis.dayOfMonth}. ${monateKurz[bis.monthValue - 1]}"
        else "${von.dayOfMonth}. ${monateKurz[von.monthValue - 1]} bis ${bis.dayOfMonth}. ${monateKurz[bis.monthValue - 1]}"

    /** Liegt der Termin (auch teilweise) an diesem Tag? Ein Termin bis genau Mitternacht zählt nicht zum Folgetag. */
    fun amTag(t: Termin, tag: LocalDate, zone: ZoneId = t.beginn.zone): Boolean {
        val start = tag.atStartOfDay(zone)
        val ende = tag.plusDays(1).atStartOfDay(zone)
        if (t.ende == t.beginn) return !t.beginn.isBefore(start) && t.beginn.isBefore(ende)
        return t.beginn.isBefore(ende) && t.ende.isAfter(start)
    }

    fun termineAm(termine: List<Termin>, tag: LocalDate): List<Termin> =
        termine.filter { amTag(it, tag) }.sortedWith(compareByDescending<Termin> { it.ganztags }.thenBy { it.beginn })

    /** Anteil 0..1 des Tages für einen Zeitpunkt; andere Tage liegen am Rand. */
    fun anteilImTag(tag: LocalDate, z: ZonedDateTime): Float {
        val start = tag.atStartOfDay(z.zone)
        val minuten = Duration.between(start, z).toMinutes().toFloat()
        return (minuten / (24 * 60)).coerceIn(0f, 1f)
    }

    /**
     * Ordnet die Termine eines Tages (ohne ganztägige) in Spalten, damit sich überschneidende nebeneinander stehen.
     * Termine, die sich nicht überschneiden, bekommen die volle Breite. Sehr kurze Termine werden für die Anzeige
     * auf mindestens `minDauer` des Tages gestreckt (Standard 20 Minuten), auch beim Erkennen von Überschneidungen.
     */
    fun platzieren(termine: List<Termin>, tag: LocalDate, minDauer: Float = 20f / (24 * 60)): List<Platziert> {
        val zeitlich = termine.filter { !it.ganztags && amTag(it, tag) }
            .map { t ->
                val von = anteilImTag(tag, t.beginn)
                val bis = maxOf(anteilImTag(tag, t.ende), minOf(1f, von + minDauer))
                Triple(t, von, bis)
            }
            .sortedWith(compareBy<Triple<Termin, Float, Float>> { it.second }.thenByDescending { it.third })
        val ergebnis = mutableListOf<Platziert>()
        var gruppe = mutableListOf<Triple<Termin, Float, Float>>()
        var gruppeEnde = -1f
        fun abschliessen() {
            if (gruppe.isEmpty()) return
            val spaltenEnde = mutableListOf<Float>()
            val spalteVon = gruppe.map { (_, von, bis) ->
                val frei = spaltenEnde.indexOfFirst { it <= von }
                if (frei >= 0) { spaltenEnde[frei] = bis; frei } else { spaltenEnde += bis; spaltenEnde.lastIndex }
            }
            gruppe.forEachIndexed { i, (t, von, bis) -> ergebnis += Platziert(t, von, bis, spalteVon[i], spaltenEnde.size) }
            gruppe = mutableListOf()
        }
        for (e in zeitlich) {
            if (e.second >= gruppeEnde) { abschliessen(); gruppeEnde = e.third } else gruppeEnde = maxOf(gruppeEnde, e.third)
            gruppe += e
        }
        abschliessen()
        return ergebnis
    }

    /** Belegte Stunden eines Tages ohne ganztägige Termine, Überschneidungen nur einmal gezählt. */
    fun belegteStunden(termine: List<Termin>, tag: LocalDate): Float {
        val stuecke = termine.filter { !it.ganztags && amTag(it, tag) }
            .map { anteilImTag(tag, it.beginn) to anteilImTag(tag, it.ende) }
            .sortedBy { it.first }
        var summe = 0f
        var bisher = 0f
        for ((von, bis) in stuecke) {
            val a = maxOf(von, bisher)
            if (bis > a) { summe += bis - a; bisher = bis }
        }
        return summe * 24
    }

    /** Uhrzeit kurz, z. B. „08:00“. */
    fun uhrzeit(z: ZonedDateTime): String = "%02d:%02d".format(z.hour, z.minute)

    /** „18:00 bis 19:30“, über Mitternacht mit Tag, ganztägig „ganztags“. */
    fun zeitspanne(t: Termin): String = when {
        t.ganztags -> {
            val letzter = t.ende.toLocalDate().minusDays(1)
            if (!letzter.isAfter(t.beginn.toLocalDate())) "ganztags"
            else "ganztags bis ${wochentagKurz(letzter)} ${letzter.dayOfMonth}. ${monateKurz[letzter.monthValue - 1]}"
        }
        t.beginn.toLocalDate() == t.ende.toLocalDate() -> "${uhrzeit(t.beginn)} bis ${uhrzeit(t.ende)}"
        else -> "${uhrzeit(t.beginn)} bis ${wochentagKurz(t.ende.toLocalDate())} ${uhrzeit(t.ende)}"
    }

    /** Langes Datum, z. B. „Donnerstag, 17. Dezember“. */
    fun datumLang(d: LocalDate): String = "${wochentag(d)}, ${d.dayOfMonth}. ${monat(d)}"

    /** „30 Minuten vorher“, „1 Stunde vorher“, „2 Tage vorher“, „Zum Beginn“. */
    fun erinnerungText(minuten: Int): String = when {
        minuten <= 0 -> "Zum Beginn"
        minuten % (24 * 60) == 0 -> (minuten / (24 * 60)).let { if (it == 1) "1 Tag vorher" else "$it Tage vorher" }
        minuten % 60 == 0 -> (minuten / 60).let { if (it == 1) "1 Stunde vorher" else "$it Stunden vorher" }
        minuten == 1 -> "1 Minute vorher"
        else -> "$minuten Minuten vorher"
    }

    /** Kurzinfo für die Wochen-Schnellansicht: „4. Advent · 2 Termine, 3,5 h belegt“ oder „frei“. */
    /** „1 To-do“, „3 To-dos“ oder null, wenn keine offen sind. */
    fun todoText(offen: Int): String? = when (offen) {
        0 -> null
        1 -> "1 To-do"
        else -> "$offen To-dos"
    }

    fun tagInfo(termine: List<Termin>, tag: LocalDate): String {
        val am = termineAm(termine, tag)
        val ganz = am.filter { it.ganztags }.map { it.titel }
        val zeit = am.filter { !it.ganztags }
        val teile = ganz.toMutableList()
        if (zeit.isEmpty()) teile += "frei"
        else {
            val h = Math.round(belegteStunden(termine, tag) * 10) / 10f
            val stunden = if (h % 1f == 0f) "${h.toInt()}" else "%.1f".format(java.util.Locale.GERMAN, h)
            teile += "${zeit.size} ${if (zeit.size == 1) "Termin" else "Termine"}, $stunden h belegt"
        }
        return teile.joinToString(" · ")
    }

    /**
     * Der heutige Tag für „Heute“: ganztägige Termine, die vorbei sind und was noch kommt oder gerade läuft.
     * Zwischen den letzten beiden steht die Sonne mit der Uhrzeit.
     */
    data class Tagesblatt(val ganztags: List<Termin>, val vorbei: List<Termin>, val kommt: List<Termin>)

    fun tagesblatt(termine: List<Termin>, jetzt: ZonedDateTime): Tagesblatt {
        val (ganz, mitZeit) = termineAm(termine, jetzt.toLocalDate()).partition { it.ganztags }
        val (vorbei, kommt) = mitZeit.partition { !it.ende.isAfter(jetzt) }
        return Tagesblatt(ganz, vorbei, kommt)
    }

    /**
     * Was als Nächstes kommt: geht von jetzt aus. Vom heutigen Tag nur, was noch nicht vorbei ist
     * (ganztägige bleiben), dazu alle Termine von morgen. Ergebnis: heute und morgen, je mit Liste.
     */
    fun alsNaechstesAb(termine: List<Termin>, jetzt: ZonedDateTime): List<Pair<LocalDate, List<Termin>>> {
        val heute = jetzt.toLocalDate()
        val offen = termineAm(termine, heute).filter { it.ganztags || it.ende.isAfter(jetzt) }
        val morgen = heute.plusDays(1)
        return listOf(heute to offen, morgen to termineAm(termine, morgen))
    }
}
