package at.lukas.sbhome.notizen

import at.lukas.sbhome.core.daten.Profil
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Wo eine Notiz gerade liegt. */
enum class Ort { Uebersicht, Archiv, Papierkorb }

/** Regeln der Notizen (ohne Android, für Unit-Tests). */
object NotizLogik {
    const val MERKER_TAGE = 7L
    const val PAPIERKORB_TAGE = 30L

    fun ort(n: Notiz, jetzt: Instant): Ort = when {
        n.geloeschtAm != null -> Ort.Papierkorb
        n.archiviertAm != null -> Ort.Archiv
        // Ein abgelaufener Merker liegt ohne weitere Änderung im Archiv, auch wenn das Handy aus war.
        n.merkerBis != null && !n.merkerBis.isAfter(jetzt) -> Ort.Archiv
        else -> Ort.Uebersicht
    }

    fun istEigene(n: Notiz, ich: String?): Boolean = n.besitzer.isEmpty() || n.besitzer == ich

    fun istEigenes(l: Label, ich: String?): Boolean = l.besitzer.isEmpty() || l.besitzer == ich

    /** Laufende Merker zuerst (der älteste oben), dann Angeheftetes, dann das zuletzt Geänderte. */
    fun uebersicht(alle: List<Notiz>, nachschlagen: Boolean, jetzt: Instant): List<Notiz> =
        alle.filter { ort(it, jetzt) == Ort.Uebersicht && it.nachschlagen == nachschlagen }
            .sortedWith(
                compareBy<Notiz> { it.merkerBis == null }
                    .thenBy { it.merkerBis }
                    .thenBy { !it.angeheftet }
                    .thenByDescending { it.geaendertAm }
                    .thenBy { it.id },
            )

    /** Was ich teile und was mit mir geteilt ist, Nachschlagen inbegriffen; Reihenfolge wie in der Übersicht. */
    fun geteilt(alle: List<Notiz>, jetzt: Instant): List<Notiz> = (uebersicht(alle, false, jetzt) + uebersicht(alle, true, jetzt)).filter { it.geteilt }

    /** Die zuletzt geschriebene Notiz, für den Stand im Kopf. */
    fun zuletzt(alle: List<Notiz>, jetzt: Instant): Notiz? = alle.filter { ort(it, jetzt) == Ort.Uebersicht }.maxByOrNull { it.geaendertAm }

    fun archiv(alle: List<Notiz>, jetzt: Instant): List<Notiz> =
        alle.filter { ort(it, jetzt) == Ort.Archiv }.sortedByDescending { it.archiviertAm ?: it.merkerBis }

    /** Nur eigene: Was die andere Person gelöscht hat, liegt in ihrem Papierkorb. */
    fun papierkorb(alle: List<Notiz>, ich: String?, jetzt: Instant): List<Notiz> =
        alle.filter { ort(it, jetzt) == Ort.Papierkorb && istEigene(it, ich) }.sortedByDescending { it.geloeschtAm }

    // --- Änderungen ---

    fun archivieren(n: Notiz, jetzt: Instant): Notiz = n.copy(archiviertAm = jetzt)

    /** Aus dem Archiv zurück. Ein Merker wird dabei zur gewöhnlichen Notiz, sonst wäre er gleich wieder weg. */
    fun hervorholen(n: Notiz): Notiz = n.copy(archiviertAm = null, merkerBis = null)

    fun loeschen(n: Notiz, jetzt: Instant): Notiz = n.copy(geloeschtAm = jetzt)

    fun wiederherstellen(n: Notiz): Notiz = n.copy(geloeschtAm = null)

    /** Angeheftetes und Nachgeschlagenes soll bleiben, darum endet dabei ein Merker. */
    fun anheften(n: Notiz, an: Boolean): Notiz = n.copy(angeheftet = an, merkerBis = if (an) null else n.merkerBis)

    fun nachschlagen(n: Notiz, an: Boolean): Notiz = n.copy(nachschlagen = an, merkerBis = if (an) null else n.merkerBis)

    fun merker(n: Notiz, an: Boolean, jetzt: Instant): Notiz =
        if (an) n.copy(merkerBis = jetzt.plus(MERKER_TAGE, ChronoUnit.DAYS), angeheftet = false, nachschlagen = false)
        else n.copy(merkerBis = null)

    // --- Vom Heimserver abgelehnte Änderungen ---

    /** Lohnt es sich, eine am Heimserver verschwundene Notiz als eigene zu behalten? */
    fun aufheben(n: Notiz, textGeaendert: Boolean): Boolean = textGeaendert && n.geloeschtAm == null && (n.titel + n.text).isNotBlank()

    /** Eine private Kopie des eigenen Stands, benannt wie die Kopien, die der Heimserver anlegt. */
    fun andereFassung(n: Notiz, id: String): Notiz = n.copy(
        id = id,
        titel = anzeigeTitel(n).take(280) + " (andere Fassung)",
        geteilt = false,
        angeheftet = false,
        fassung = 0,
    )

    // --- Anzeige ---

    /** Die andere Person im Haushalt. */
    fun partner(ich: Profil?): String = Profil.entries.firstOrNull { it != ich }?.anzeige ?: "dem Haushalt"

    /** „Geteilt mit …“ bei eigenen, „Von …“ bei fremden Notizen, null bei privaten. */
    fun teilText(n: Notiz, ich: String?, profil: Profil?): String? = when {
        !istEigene(n, ich) -> "Von ${partner(profil)}"
        n.geteilt -> "Geteilt mit ${partner(profil)}"
        else -> null
    }

    /** „noch 3 Tage“, am letzten Tag „noch heute“. */
    fun merkerText(bis: Instant, jetzt: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        when (val tage = ChronoUnit.DAYS.between(jetzt.atZone(zone).toLocalDate(), bis.atZone(zone).toLocalDate())) {
            in Long.MIN_VALUE..0L -> "noch heute"
            1L -> "noch bis morgen"
            else -> "noch $tage Tage"
        }

    /** Wann der Papierkorb die Notiz endgültig löscht. */
    fun papierkorbText(geloescht: Instant, jetzt: Instant): String {
        val rest = PAPIERKORB_TAGE - Duration.between(geloescht, jetzt).toDays()
        return if (rest <= 1) "verschwindet morgen" else "verschwindet in $rest Tagen"
    }

    fun datumText(zeit: Instant, jetzt: Instant, zone: ZoneId = ZoneId.systemDefault()): String {
        val tag = zeit.atZone(zone).toLocalDate()
        val heute = jetzt.atZone(zone).toLocalDate()
        return when {
            zeit == Instant.EPOCH -> ""
            tag == heute -> zeit.atZone(zone).format(UHR)
            tag == heute.minusDays(1) -> "gestern"
            tag.year == heute.year -> tag.format(TAG)
            else -> tag.format(TAG_JAHR)
        }
    }

    /** Titel, sonst die erste Zeile des Texts. */
    fun anzeigeTitel(n: Notiz): String =
        n.titel.trim().ifEmpty { zeilen(n.text).firstOrNull() ?: "Leere Notiz" }

    /** Der Anfang des Texts in einer Zeile, ohne das, was schon als Titel dasteht. */
    fun vorschau(n: Notiz, laenge: Int = 160): String {
        val z = zeilen(n.text)
        val rest = if (n.titel.isBlank()) z.drop(1) else z
        val text = rest.joinToString(" · ")
        return if (text.length <= laenge) text else text.take(laenge).trimEnd() + " …"
    }

    /** „2 von 5“ abgehakt, null ohne Haken. */
    fun hakenStand(text: String): String? {
        val haken = HAKEN.findAll(text).toList()
        if (haken.isEmpty()) return null
        return "${haken.count { it.groupValues[1].isNotBlank() }} von ${haken.size}"
    }

    /** Markdown als einfache Zeilen, zum Anzeigen und Suchen. Keine vollständige Umwandlung, nur lesbar. */
    fun zeilen(markdown: String): List<String> = markdown.lineSequence().mapNotNull(::zeile).toList()

    private fun zeile(roh: String): String? {
        var z = roh.trim()
        if (TABELLEN_LINIE.matches(z)) return null
        if (z.length > 1 && z.startsWith("|") && z.endsWith("|")) {
            z = z.trim('|').split("|").map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", ")
        }
        z = z.replace(ZEILENANFANG, "").replace(LINK, "$1").replace(HTML, "").replace("&nbsp;", " ")
        // Dreimal, weil Auszeichnungen ineinander stecken können
        repeat(3) { z = z.replace(AUSZEICHNUNG, "$2") }
        z = z.replace(MASKIERT, "$1")
            .replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&").trim()
        return z.ifEmpty { null }
    }

    private val HAKEN = Regex("^\\s*(?:>\\s*)*[-*+] \\[([ xX])] ", RegexOption.MULTILINE)
    private val TABELLEN_LINIE = Regex("\\|?(?:\\s*:?-{3,}:?\\s*\\|)+\\s*(?::?-{3,}:?)?\\s*|-{3,}|\\*{3,}|```\\w*")
    private val ZEILENANFANG = Regex("^(?:>\\s*)*(?:#{1,6}\\s+|(?:[-*+]|\\d+[.)])\\s+(?:\\[[ xX]]\\s+)?|\\[[ xX]]\\s+)?")
    private val LINK = Regex("!?\\[([^\\]]*)]\\([^)\\s]*(?:\\s+\"[^\"]*\")?\\)")
    private val HTML = Regex("</?(?:u|br|b|i|em|strong|s|p)\\s*/?>", RegexOption.IGNORE_CASE)
    // **fett**, *kursiv*, ~~durch~~, ++unterstrichen++ und `Code`, nur paarweise und nicht nach einem \
    private val AUSZEICHNUNG = Regex("(?<![\\\\\\w])(\\*{1,3}|~~|\\+\\+|`)(?=\\S)(.+?)(?<=\\S)(?<!\\\\)\\1")
    private val MASKIERT = Regex("\\\\([\\\\`*_{}\\[\\]()#+\\-.!~|>&<])")
    private val UHR = DateTimeFormatter.ofPattern("HH:mm", Locale.GERMAN)
    private val TAG = DateTimeFormatter.ofPattern("d. MMM", Locale.GERMAN)
    private val TAG_JAHR = DateTimeFormatter.ofPattern("d. MMM yyyy", Locale.GERMAN)
}
