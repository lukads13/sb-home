package at.lukas.sbhome.leseliste

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.LocalDate
import kotlin.random.Random

/** Ein Eintrag der Leseliste, so wie PocketBase ihn liefert. */
@Serializable
data class Eintrag(
    val id: String,
    val url: String,
    val titel: String = "",
    val seite: String = "",
    val art: String = "",
    val kategorie: String = "",
    val status: String = "Neu",
    val wiedervorlage: String = "",
    val gespeichert: String = "",
    /** Nur am Handy: noch nie beim Heimserver angelegt. */
    @Transient val neu: Boolean = false,
    /** Nur am Handy: Änderung wartet auf den Abgleich. */
    @Transient val offen: Boolean = false,
    /** Nur am Handy: Titel kam vom Teilen, der Heimserver soll ihn selbst holen. */
    @Transient val titelVorlaeufig: Boolean = false,
    /** Nur am Handy: Tag, an dem der Eintrag fertig wurde („2026-12-25“). Leer = nicht fertig oder unbekannt. */
    @Transient val fertigAm: String = "",
)

/** Notiz zu einem Eintrag: markierte Stellen und eigene Gedanken. */
@Serializable
data class Notiz(
    val id: String,
    val eintrag: String,
    val zitate: List<String> = emptyList(),
    val gedanke: String = "",
    @Transient val neu: Boolean = false,
    @Transient val offen: Boolean = false,
)

@Serializable
data class NotizSeite(val page: Int, val totalPages: Int, val items: List<Notiz>)

/** Ein Absatz der Leseansicht. */
@Serializable
data class Absatz(val art: String, val text: String)

/** Für die Liste: Länge des gespeicherten Artikels und wie weit gelesen (0..1). */
data class ArtikelInfo(val woerter: Int, val fortschritt: Float)

/** Ein Suchtreffer: der Eintrag, und wo er gefunden wurde, wenn nicht im Titel. */
data class Treffer(val eintrag: Eintrag, val notizAusschnitt: String? = null, val imArtikel: Boolean = false)

/** Reihenfolge der Liste, wählbar im Menü des Kopfs. */
enum class Sortierung(val text: String) {
    Standard("Standard (neueste zuerst)"),
    Aelteste("Älteste zuerst"),
    Alphabet("Alphabetisch"),
}

/** Auswahl beim Verschieben in die Wiedervorlage. */
enum class Wann(val text: String, val tage: Long) {
    Morgen("Morgen", 1),
    Woche("In 1 Woche", 7),
    Monat("In 1 Monat", 30),
}

@Serializable
data class EintragSeite(val page: Int, val totalPages: Int, val items: List<Eintrag>)

/** Alle Status. Welche ein Bereich als Reiter zeigt, sagt [Bereich.reiter]. */
enum class Status(val text: String, val erklaerung: String) {
    Neu("Neu", "Noch nicht angeschaut. Neu Geteiltes landet hier."),
    Wiedervorlage("Wiedervorlage", "Später nochmal ansehen, mit Erinnerung am gewählten Tag."),
    Angefangen("Angefangen", "Geöffnet, aber noch nicht als fertig markiert."),
    Weiterverwenden("Weiterverwenden", "Fertig, und du willst etwas daraus machen."),
    Gelesen("Gelesen", "Erledigt. Bleibt als Archiv."),
    Gesehen("Gesehen", "Fertig geschaut. Bleibt als Archiv."),
}

/** Die Bibliothek hat zwei Bereiche: Lesen (Artikel, Rezepte) und Videos. */
enum class Bereich(val text: String, val reiter: List<Status>, val fertig: Status) {
    Lesen("Lesen", listOf(Status.Neu, Status.Wiedervorlage, Status.Weiterverwenden, Status.Gelesen), Status.Gelesen),
    Videos("Videos", listOf(Status.Neu, Status.Angefangen, Status.Weiterverwenden, Status.Gesehen), Status.Gesehen),
}

object LeseLogik {
    val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    val KATEGORIEN = listOf(
        "Arbeit & Karriere",
        "Kochen & Brot",
        "Freizeit & Kultur",
        "Fitness & Gesundheit",
        "Wissen & Lernen",
        "Technik & Basteln",
        "Haus & Küche",
        "Reisen & Draußen",
    )

    fun seiteLesen(text: String): EintragSeite = json.decodeFromString(text)

    fun notizSeiteLesen(text: String): NotizSeite = json.decodeFromString(text)

    /** PocketBase-Ids: 15 Zeichen aus a-z und 0-9. So kann das Handy offline anlegen. */
    fun neueId(zufall: Random = Random.Default): String {
        val zeichen = "abcdefghijklmnopqrstuvwxyz0123456789"
        return (1..15).map { zeichen[zufall.nextInt(zeichen.length)] }.joinToString("")
    }

    fun pbDatum(tag: LocalDate): String = "$tag 00:00:00.000Z"

    fun wiedervorlageAm(heute: LocalDate, wann: Wann): LocalDate = heute.plusDays(wann.tage)

    /** Einträge in der Wiedervorlage, deren Tag heute oder früher ist. */
    fun faellig(liste: List<Eintrag>, heute: LocalDate): List<Eintrag> =
        liste.filter {
            bereichVon(it) == Bereich.Lesen && it.status == Status.Wiedervorlage.text &&
                it.wiedervorlage.length >= 10 &&
                it.wiedervorlage.take(10) <= heute.toString()
        }

    /**
     * Felder für die Warteschlange. Beim Anlegen kommen Adresse, Besitzer und Speicherdatum dazu.
     * Ein vorläufiger Titel geht leer hinaus, dann holt der Heimserver den echten selbst.
     */
    fun eintragFelder(e: Eintrag, besitzer: String): JsonObject = buildJsonObject {
        put("titel", if (e.titelVorlaeufig) "" else e.titel)
        put("art", e.art.ifBlank { "Artikel" })
        if (e.kategorie.isNotBlank()) put("kategorie", e.kategorie)
        put("status", e.status)
        put("wiedervorlage", e.wiedervorlage)
        if (e.neu) {
            put("url", e.url)
            put("besitzer", besitzer)
            put("gespeichert", e.gespeichert)
        }
    }

    fun notizFelder(n: Notiz, besitzer: String): JsonObject = buildJsonObject {
        put("zitate", JsonArray(n.zitate.map { JsonPrimitive(it) }))
        put("gedanke", n.gedanke)
        if (n.neu) {
            put("eintrag", n.eintrag)
            put("besitzer", besitzer)
        }
    }

    /** Erste Web-Adresse in einem geteilten Text. */
    fun urlAusText(text: String): String? =
        Regex("""https?://[^\s<>"]+""").find(text)?.value?.trimEnd('.', ',', ')', ';')

    fun seiteAusUrl(url: String): String =
        Regex("""^https?://(?:www\.)?([^/:?#]+)""").find(url)?.groupValues?.get(1) ?: ""

    /** Erkennt Videos an der Adresse: YouTube, Vimeo, TED-Talks, Instagram-Reels, TikTok. */
    fun istVideo(url: String): Boolean {
        val seite = seiteAusUrl(url)
        val pfad = url.substringAfter("://").substringAfter('/', "").lowercase()
        return seite.endsWith("youtube.com") || seite == "youtu.be" || seite.endsWith("vimeo.com") ||
            seite.endsWith("tiktok.com") ||
            (seite.endsWith("ted.com") && pfad.startsWith("talks/")) ||
            (seite.endsWith("instagram.com") && (pfad.startsWith("reel/") || pfad.startsWith("reels/")))
    }

    fun bereichVon(e: Eintrag): Bereich = if (e.art == "Video") Bereich.Videos else Bereich.Lesen

    /**
     * Status, unter dem ein Eintrag in seinem Bereich steht. Alte Videos mit „Gelesen“ oder
     * „Wiedervorlage“ (vor dem Umzug) zeigt die App als „Gesehen“ bzw. „Neu“, Artikel umgekehrt.
     */
    fun anzeigeStatus(e: Eintrag): String = umgerechnet(e.status, bereichVon(e))

    fun umgerechnet(status: String, ziel: Bereich): String = when (ziel) {
        Bereich.Videos -> when (status) {
            Status.Gelesen.text -> Status.Gesehen.text
            Status.Wiedervorlage.text -> Status.Neu.text
            else -> status
        }
        Bereich.Lesen -> when (status) {
            Status.Gesehen.text -> Status.Gelesen.text
            Status.Angefangen.text -> Status.Neu.text
            else -> status
        }
    }

    /** Eintrag in den anderen Bereich verschieben: Art und Status passen sich an. */
    fun verschieben(e: Eintrag, ziel: Bereich): Eintrag {
        if (bereichVon(e) == ziel) return e
        val art = if (ziel == Bereich.Videos) "Video" else "Artikel"
        val status = umgerechnet(e.status, ziel)
        return e.copy(art = art, status = status, wiedervorlage = if (status == Status.Wiedervorlage.text) e.wiedervorlage else "")
    }

    private val fertig = setOf(Status.Gelesen.text, Status.Gesehen.text, Status.Weiterverwenden.text)

    /**
     * Setzt den Tag, an dem ein Eintrag fertig wurde. [alt] ist der bisherige Stand am Handy. Ein bekannter Tag
     * bleibt, auch beim Wechsel zwischen „Gelesen“ und „Weiterverwenden“. Kommt ein Eintrag schon fertig vom
     * Heimserver, ist der Tag unbekannt und bleibt leer, statt einen falschen zu behaupten.
     */
    fun mitFertigTag(neu: Eintrag, alt: Eintrag?, heute: LocalDate): Eintrag = when {
        neu.status !in fertig -> neu.copy(fertigAm = "")
        alt != null && alt.status in fertig -> neu.copy(fertigAm = alt.fertigAm)
        neu.fertigAm.isNotEmpty() -> neu
        alt == null -> neu
        else -> neu.copy(fertigAm = heute.toString())
    }

    /** Was angefangen und noch nicht fertig ist, mit dem Stand (0..1), zuletzt Gespeichertes zuerst. */
    fun angefangenes(eintraege: List<Eintrag>, infos: Map<String, ArtikelInfo>, videos: Map<String, VideoStand>): List<Pair<Eintrag, Float>> = eintraege
        .filter { it.status !in fertig }
        .map { it to ((if (bereichVon(it) == Bereich.Videos) videos[it.id]?.anteil else infos[it.id]?.fortschritt) ?: 0f) }
        .filter { it.second in 0.02f..0.97f }
        .sortedByDescending { it.first.gespeichert }

    fun angefangen(eintraege: List<Eintrag>, infos: Map<String, ArtikelInfo>, videos: Map<String, VideoStand>): Eintrag? =
        angefangenes(eintraege, infos, videos).firstOrNull()?.first

    /** Öffnen eines Videos: aus „Neu“ wird „Angefangen“, sonst bleibt alles. */
    fun beimOeffnen(e: Eintrag): Eintrag =
        if (bereichVon(e) == Bereich.Videos && anzeigeStatus(e) == Status.Neu.text) e.copy(status = Status.Angefangen.text) else e

    private val stichworte = listOf(
        "Kochen & Brot" to listOf("rezept", "chefkoch", "brot", "backen", "sauerteig", "kochen", "essen", "kuche", "küche", "pasta"),
        "Fitness & Gesundheit" to listOf("fitness", "training", "laufen", "gesund", "yoga", "workout", "ernährung"),
        "Reisen & Draußen" to listOf("reise", "wandern", "urlaub", "hotel", "camping", "berg", "travel", "hike"),
        "Technik & Basteln" to listOf("github", "raspberry", "arduino", "android", "kotlin", "linux", "diy", "3d", "code"),
        "Arbeit & Karriere" to listOf("karriere", "job", "bewerbung", "linkedin", "leadership", "management", "business"),
        "Haus & Küche" to listOf("garten", "haus", "wohnung", "möbel", "putzen", "ikea", "renovier"),
        "Freizeit & Kultur" to listOf("film", "musik", "buch", "theater", "serie", "spiel", "konzert"),
        "Wissen & Lernen" to listOf("wikipedia", "lernen", "wissen", "kurs", "studie", "science"),
    )

    /** Kategorie-Vorschlag aus Adresse und Titel, oder null wenn nichts passt. */
    fun kategorieVorschlag(url: String, titel: String): String? {
        val text = (url + " " + titel).lowercase()
        return stichworte.firstOrNull { (_, worte) -> worte.any { it in text } }?.first
    }

    /** Notiz als Markdown zum Teilen oder Weiterverwenden. */
    fun alsMarkdown(e: Eintrag, n: Notiz): String = buildString {
        append("## ").append(anzeigeTitel(e)).append("\n\n")
        append(e.url).append("\n")
        if (n.zitate.isNotEmpty()) {
            append("\n")
            n.zitate.forEach { append("> ").append(it.replace("\n", " ")).append("\n\n") }
        }
        if (n.gedanke.isNotBlank()) {
            // Bei Videos werden Zeiten wie 12:34 zu Links an die Stelle.
            val gedanke = if (bereichVon(e) == Bereich.Videos) VideoLogik.zeitenVerlinken(n.gedanke.trim(), e.url) else n.gedanke.trim()
            append(if (n.zitate.isEmpty()) "\n" else "").append(gedanke).append("\n")
        }
    }

    /** Einträge eines Reiters, optional nur einer Kategorie, neueste zuerst. */
    fun filtern(
        liste: List<Eintrag>,
        status: Status,
        kategorie: String?,
        sortierung: Sortierung = Sortierung.Standard,
        bereich: Bereich = Bereich.Lesen,
    ): List<Eintrag> =
        sortieren(
            liste.filter { bereichVon(it) == bereich && anzeigeStatus(it) == status.text && (kategorie == null || it.kategorie == kategorie) },
            sortierung,
        )

    /**
     * Sucht in allen Reitern. Jedes Wort der Suche muss in Titel, Quelle, Adresse, Kategorie oder
     * der Notiz vorkommen; [artikelTreffer] sind Einträge, deren gespeicherter Artikel die Suche enthält.
     */
    fun suchen(
        liste: List<Eintrag>,
        notizen: Map<String, Notiz>,
        artikelTreffer: Set<String>,
        frage: String,
        sortierung: Sortierung = Sortierung.Standard,
        bereich: Bereich? = null,
    ): List<Treffer> {
        val woerter = frage.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (woerter.isEmpty()) return emptyList()
        val treffer = liste.filter { bereich == null || bereichVon(it) == bereich }.mapNotNull { e ->
            val n = notizen[e.id]
            val notizText = n?.let { (it.zitate + it.gedanke).joinToString(" ") }.orEmpty()
            val eigen = listOf(e.titel, e.seite, e.url, e.kategorie).joinToString(" ").lowercase()
            val alles = eigen + " " + notizText.lowercase()
            when {
                woerter.all { it in alles } -> {
                    val nurNotiz = woerter.any { it !in eigen }
                    Treffer(e, notizAusschnitt = if (nurNotiz) ausschnitt(notizText, woerter.first { it !in eigen }) else null)
                }
                e.id in artikelTreffer -> Treffer(e, imArtikel = true)
                else -> null
            }
        }
        val reihenfolge = sortieren(treffer.map { it.eintrag }, sortierung).withIndex().associate { it.value.id to it.index }
        return treffer.sortedBy { reihenfolge[it.eintrag.id] }
    }

    /** Ein kurzes Stück Text rund um das gesuchte Wort, für die Trefferliste. */
    fun ausschnitt(text: String, wort: String, umfeld: Int = 50): String {
        val i = text.lowercase().indexOf(wort.lowercase())
        if (i < 0) return text.take(umfeld * 2)
        val von = (i - umfeld).coerceAtLeast(0)
        val bis = (i + wort.length + umfeld).coerceAtMost(text.length)
        return (if (von > 0) "…" else "") + text.substring(von, bis).trim() + (if (bis < text.length) "…" else "")
    }

    /** Standard und „Neueste zuerst“ nach Hinzufügedatum; bei gleichem Datum bleibt die Reihenfolge stabil. */
    fun sortieren(liste: List<Eintrag>, sortierung: Sortierung): List<Eintrag> = when (sortierung) {
        Sortierung.Standard -> liste.sortedByDescending { it.gespeichert }
        Sortierung.Aelteste -> liste.sortedBy { it.gespeichert }
        Sortierung.Alphabet -> liste.sortedWith(compareBy(java.text.Collator.getInstance(java.util.Locale.GERMAN)) { anzeigeTitel(it).trim() })
    }

    /** Wie viele Einträge je Reiter des Bereichs, mit Kategorie-Filter. */
    fun anzahlJeStatus(liste: List<Eintrag>, kategorie: String?, bereich: Bereich = Bereich.Lesen): Map<Status, Int> =
        bereich.reiter.associateWith { s ->
            liste.count { bereichVon(it) == bereich && anzeigeStatus(it) == s.text && (kategorie == null || it.kategorie == kategorie) }
        }

    fun anzeigeTitel(e: Eintrag): String = e.titel.ifBlank { e.seite.ifBlank { e.url } }

    /** "2020-03-27 00:00:00.000Z" -> "27.03.2020", sonst leer. */
    fun datumText(wert: String): String {
        val teile = wert.take(10).split("-")
        if (teile.size != 3 || teile.any { it.isEmpty() }) return ""
        return "${teile[2]}.${teile[1]}.${teile[0]}"
    }

    /** Untere Zeile eines Eintrags: Seite und Speicherdatum. */
    fun unterzeile(e: Eintrag): String {
        val datum = datumText(e.gespeichert)
        return listOf(e.seite, if (datum.isEmpty()) "" else "gespeichert $datum")
            .filter { it.isNotEmpty() }
            .joinToString(", ")
    }

    // ---------- Kategorien selbst pflegen ----------
    // Die Liste liegt nur am Handy (Merkzettel). Eine Kategorie gibt es, solange sie in dieser Liste
    // steht oder ein Eintrag sie benutzt. Darum braucht der Heimserver keine eigene Sammlung.

    /** Kategorien zum Anzeigen: gespeicherte Reihenfolge, dahinter alle, die Einträge sonst noch benutzen. */
    fun kategorien(gespeichert: List<String>?, liste: List<Eintrag>): List<String> {
        val basis = gespeichert ?: KATEGORIEN
        val benutzt = liste.map { it.kategorie.trim() }.filter { it.isNotEmpty() && it !in basis }.distinct()
        return basis + benutzt.sortedWith(compareBy(java.text.Collator.getInstance(java.util.Locale.GERMAN)) { it })
    }

    fun anzahlJeKategorie(liste: List<Eintrag>): Map<String, Int> = liste.groupingBy { it.kategorie.trim() }.eachCount()

    /** Fehlertext für einen neuen Namen, oder null wenn er passt. [alt] ist beim Umbenennen der bisherige Name. */
    fun kategorieFehler(name: String, vorhanden: List<String>, alt: String? = null): String? {
        val n = name.trim()
        return when {
            n.isEmpty() -> "Bitte einen Namen eingeben."
            n.length > 40 -> "Höchstens 40 Zeichen."
            n == alt -> null
            vorhanden.any { it.equals(n, ignoreCase = true) && it != alt } -> "„$n“ gibt es schon."
            else -> null
        }
    }

    fun kategorieUmbenennen(liste: List<String>, alt: String, neu: String): List<String> =
        if (alt in liste) liste.map { if (it == alt) neu else it } else liste + neu

    /**
     * Merkt sich Umbenennungen, damit der Vorschlag beim Teilen dem neuen Namen folgt.
     * Wer zurück auf einen alten Namen umbenennt, löscht dessen Weiterleitung.
     */
    fun umbenennungMerken(bisher: Map<String, String>, alt: String, neu: String): Map<String, String> =
        (bisher.mapValues { (_, ziel) -> if (ziel == alt) neu else ziel } + (alt to neu))
            .filter { (von, nach) -> von != nach && von != neu }

    /** Vorschlag beim Teilen über Umbenennungen zum heutigen Namen; null, wenn es ihn nicht mehr gibt. */
    fun vorschlagFolgen(vorschlag: String?, umbenannt: Map<String, String>, vorhanden: List<String>): String? {
        var k = vorschlag ?: return null
        repeat(20) { k = umbenannt[k] ?: return k.takeIf { it in vorhanden } }
        return k.takeIf { it in vorhanden }
    }

    fun listeText(liste: List<String>): String = json.encodeToString(liste)

    fun listeLesen(text: String?): List<String>? = text?.let { runCatching { json.decodeFromString<List<String>>(it) }.getOrNull() }

    fun umbenanntText(m: Map<String, String>): String = json.encodeToString(m)

    fun umbenanntLesen(text: String?): Map<String, String> =
        text?.let { runCatching { json.decodeFromString<Map<String, String>>(it) }.getOrNull() } ?: emptyMap()

    /**
     * Neues Zitat zur Notiz: Leerraum zusammenfassen; steckt es schon in einem Zitat, bleibt alles;
     * umfasst es bestehende Zitate, ersetzt es diese.
     */
    fun zitatDazu(zitate: List<String>, text: String): List<String> {
        val neu = text.replace(Regex("\\s+"), " ").trim()
        if (neu.isEmpty() || zitate.any { neu in it }) return zitate
        return zitate.filterNot { it in neu } + neu
    }

    // ---------- Lesedauer und Fortschritt ----------

    const val WOERTER_PRO_MINUTE = 200

    fun woerter(absaetze: List<Absatz>): Int =
        absaetze.sumOf { a -> a.text.split(Regex("\\s+")).count { it.isNotBlank() } }

    /** „8 Min.“, mindestens 1 Minute; null ohne gespeicherten Text. */
    fun lesedauer(woerter: Int): String? =
        if (woerter <= 0) null else "${maxOf(1, (woerter + WOERTER_PRO_MINUTE / 2) / WOERTER_PRO_MINUTE)} Min."

    /** „40 %“ nur, wenn angefangen und noch nicht am Ende. */
    fun fortschrittText(anteil: Float): String? {
        val p = (anteil * 100).toInt()
        return if (p in 1..95) "$p %" else if (p > 95) "zu Ende gelesen" else null
    }

    /** Zeile unter dem Titel: Lesedauer und Fortschritt, z. B. „8 Min., 40 %“. */
    fun leseHinweis(info: ArtikelInfo?): String? {
        if (info == null) return null
        return listOfNotNull(lesedauer(info.woerter), fortschrittText(info.fortschritt)).joinToString(", ").ifEmpty { null }
    }

    /** Kopf der Leseansicht, z. B. „noch 4 Min.“. */
    fun restText(woerter: Int, anteil: Float): String =
        if (anteil >= 0.98f) "Fertig" else "noch ${maxOf(1, ((woerter * (1 - anteil)).toInt() + WOERTER_PRO_MINUTE / 2) / WOERTER_PRO_MINUTE)} Min."

    // ---------- Mehrfachauswahl ----------

    /** Tippen auf einen Eintrag in der Auswahl: an oder ab. */
    fun umschalten(auswahl: Set<String>, id: String): Set<String> = if (id in auswahl) auswahl - id else auswahl + id

    /** „Alle“: sind schon alle sichtbaren gewählt, wird die Auswahl leer („Keine“), sonst alle. */
    fun alleOderKeine(sichtbar: List<String>, auswahl: Set<String>): Set<String> =
        if (sichtbar.isNotEmpty() && auswahl.containsAll(sichtbar)) emptySet() else sichtbar.toSet()

    /** Nur Ids, die es noch gibt (nach Abgleich oder Löschen). */
    fun auswahlBereinigen(auswahl: Set<String>, liste: List<Eintrag>): Set<String> {
        val da = liste.mapTo(HashSet()) { it.id }
        return auswahl.filterTo(LinkedHashSet()) { it in da }
    }

    fun anzahlText(n: Int): String = if (n == 1) "1 Eintrag" else "$n Einträge"

    /** Liste mit geändertem Status eines Eintrags, für die sofortige Anzeige. */
    fun mitStatus(liste: List<Eintrag>, id: String, status: Status): List<Eintrag> =
        liste.map { if (it.id == id) it.copy(status = status.text) else it }

    /** Absätze für den Speicher am Handy. */
    fun absaetzeText(absaetze: List<Absatz>): String = json.encodeToString(absaetze)

    fun absaetzeLesen(text: String): List<Absatz> = json.decodeFromString(text)

    fun zitateText(zitate: List<String>): String = json.encodeToString(zitate)

    fun zitateLesen(text: String): List<String> = if (text.isBlank()) emptyList() else json.decodeFromString(text)
}
