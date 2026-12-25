package at.lukas.sbhome.leseliste.ui

import kotlinx.coroutines.flow.first
import at.lukas.sbhome.core.daten.HeimserverAbgleich
import at.lukas.sbhome.core.daten.AnmeldeStand
import at.lukas.sbhome.core.daten.HeimserverSitzung
import at.lukas.sbhome.core.daten.Warteschlange
import at.lukas.sbhome.core.daten.Profil
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import at.lukas.sbhome.leseliste.Artikel
import at.lukas.sbhome.leseliste.Bereich
import at.lukas.sbhome.leseliste.ArtikelInfo
import at.lukas.sbhome.leseliste.ArtikelAufbereitung
import at.lukas.sbhome.leseliste.ArtikelLeser
import at.lukas.sbhome.leseliste.Eintrag
import at.lukas.sbhome.leseliste.EINTRAEGE
import at.lukas.sbhome.leseliste.LeseAbgleich
import at.lukas.sbhome.leseliste.NOTIZEN
import at.lukas.sbhome.leseliste.LeseLogik
import at.lukas.sbhome.leseliste.LesePlaner
import at.lukas.sbhome.leseliste.LeseSpeicher
import at.lukas.sbhome.leseliste.Notiz
import at.lukas.sbhome.leseliste.Sortierung
import at.lukas.sbhome.leseliste.Status
import at.lukas.sbhome.leseliste.Wann
import at.lukas.sbhome.leseliste.VideoLogik
import at.lukas.sbhome.leseliste.VideoQuelle
import at.lukas.sbhome.leseliste.VideoStand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Wie der Abgleich mit dem Heimserver gerade steht. */
sealed interface Abgleich {
    data object Ruhe : Abgleich
    data object Laeuft : Abgleich
    /** Pi nicht erreichbar; alles bleibt am Handy und wird später abgeglichen. */
    data object Offline : Abgleich
}

sealed interface ArtikelZustand {
    data object Laedt : ArtikelZustand
    data class Da(val artikel: Artikel, val start: Float = 0f) : ArtikelZustand
    data object Fehler : ArtikelZustand
}

enum class LeseAnsichtArt { Liste, Notizen }

data class LeseZustand(
    val profil: Profil? = null,
    val kontoGeprueft: Boolean = false,
    val eintraege: List<Eintrag> = emptyList(),
    val notizen: Map<String, Notiz> = emptyMap(),
    val abgleich: Abgleich = Abgleich.Ruhe,
    val wartend: Int = 0,
    /** Lesen oder Videos, gemerkt am Handy. */
    val bereich: Bereich = Bereich.Lesen,
    val status: Status = Status.Neu,
    val kategorie: String? = null,
    val sortierung: Sortierung = Sortierung.Standard,
    /** null = Suche zu, sonst der Suchtext. */
    val suche: String? = null,
    val artikelTreffer: Set<String> = emptySet(),
    /** null = keine Mehrfachauswahl, sonst die gewählten Ids. */
    val auswahl: Set<String>? = null,
    val rueckgaengig: Rueckgaengig? = null,
    /** Alle Kategorien: selbst gepflegte Liste plus die, die Einträge benutzen. */
    val kategorien: List<String> = LeseLogik.KATEGORIEN,
    /** Kurze Rückmeldung auf der Seite „Kategorien“. */
    val kategorieMeldung: String? = null,
    /** Lesedauer und Fortschritt je Eintrag mit gespeichertem Artikel. */
    val artikelInfos: Map<String, ArtikelInfo> = emptyMap(),
    val ansicht: LeseAnsichtArt = LeseAnsichtArt.Liste,
    val offenerEintrag: String? = null,
    val artikel: ArtikelZustand = ArtikelZustand.Laedt,
    val dunkel: Boolean = false,
    val schriftgroesse: Int = 18,
    /** Video, das gerade außerhalb geöffnet wurde: Zurück in der App kommt die Frage „Fertig geschaut?“. */
    val fertigFrage: String? = null,
    /** Notiz zu einem Video offen: nach „Fertig geschaut“ oder über das Menü. */
    val videoNotiz: String? = null,
    /** Wo jedes Video steht (nur am Handy). */
    val videoStaende: Map<String, VideoStand> = emptyMap(),
    /** Video im Player der App, mit Startstelle in Sekunden. */
    val offenesVideo: String? = null,
    val videoStart: Double = 0.0,
)

/** Hinweis nach einer Sammeländerung, mit dem alten Stand zum Zurücknehmen. */
data class Rueckgaengig(val text: String, val vorher: List<Eintrag>)

private const val SORTIERUNG = "lese_sortierung"
private const val BEREICH = "lese_bereich"
private const val PROFIL = "lese_profil"
const val KATEGORIEN_LISTE = "lese_kategorien"
const val KATEGORIEN_UMBENANNT = "lese_kategorien_umbenannt"

class LeselisteViewModel(app: Application) : AndroidViewModel(app) {
    private val speicher = LeseSpeicher.von(app)
    private val leser = ArtikelLeser()

    private var bereichGewaehlt = false

    private val _zustand = MutableStateFlow(LeseZustand())
    val zustand: StateFlow<LeseZustand> = _zustand

    init {
        viewModelScope.launch {
            val dunkel = speicher.meta("lese_dunkel") == "1"
            val groesse = speicher.meta("lese_groesse")?.toIntOrNull() ?: 18
            val sortierung = Sortierung.entries.firstOrNull { it.name == speicher.meta(SORTIERUNG) } ?: Sortierung.Standard
            val gemerkt = Bereich.entries.firstOrNull { it.name == speicher.meta(BEREICH) } ?: Bereich.Lesen
            _zustand.update {
                // Hat ein Ziel von außen (Heute-Karte) den Bereich schon gewählt, gilt das.
                val bereich = if (bereichGewaehlt) it.bereich else gemerkt
                it.copy(
                    dunkel = dunkel, schriftgroesse = groesse, sortierung = sortierung,
                    bereich = bereich, status = if (it.status in bereich.reiter) it.status else Status.Neu,
                )
            }
            // Angemeldet wird einmal für alle Module in der Hülle. Die Bibliothek folgt diesem Stand.
            HeimserverSitzung.stand(getApplication()).collect { stand ->
                val profil = when (stand) {
                    is AnmeldeStand.Angemeldet -> stand.profil
                    is AnmeldeStand.PasswortFalsch -> stand.profil
                    AnmeldeStand.Abgemeldet -> null
                }
                val vorher = _zustand.value.profil
                _zustand.update { it.copy(profil = profil, kontoGeprueft = true) }
                if (profil != null && profil != vorher) angemeldetAls(profil)
            }
        }
        viewModelScope.launch { speicher.stand.collect { neuLesen() } }
    }

    /**
     * Erinnerung planen und abgleichen, sobald das Handy angemeldet ist. Hat das Handy das Profil
     * gewechselt, gehört die Kopie am Handy der anderen Person: Sie wird geleert und neu geholt.
     */
    private suspend fun angemeldetAls(profil: Profil) {
        val bisher = speicher.meta(PROFIL)
        if (bisher != null && bisher != profil.name) {
            Warteschlange.von(getApplication()).leeren(listOf(EINTRAEGE, NOTIZEN))
            speicher.leeren()
        }
        speicher.metaSetzen(PROFIL, profil.name)
        LesePlaner.einrichten(getApplication())
        abgleichen()
    }

    private suspend fun neuLesen() {
        val eintraege = speicher.eintraege()
        val notizen = speicher.notizen()
        val wartend = eintraege.count { it.offen || it.neu } + notizen.count { it.offen || it.neu }
        val kategorien = LeseLogik.kategorien(LeseLogik.listeLesen(speicher.meta(KATEGORIEN_LISTE)), eintraege)
        val infos = speicher.artikelInfos()
        val videos = speicher.videoStaende()
        _zustand.update { z ->
            z.copy(
                eintraege = eintraege, notizen = notizen.associateBy { it.eintrag }, wartend = wartend, kategorien = kategorien, artikelInfos = infos,
                videoStaende = videos,
                auswahl = z.auswahl?.let { LeseLogik.auswahlBereinigen(it, eintraege) },
            )
        }
    }

    /** Jetzt abgleichen. Klappt es nicht, plant WorkManager einen neuen Versuch. */
    fun abgleichen() {
        if (_zustand.value.abgleich == Abgleich.Laeuft) return
        viewModelScope.launch {
            _zustand.update { it.copy(abgleich = Abgleich.Laeuft) }
            val ok = HeimserverAbgleich.abgleichen(getApplication())
            if (!ok) HeimserverAbgleich.bald(getApplication())
            _zustand.update { it.copy(abgleich = if (ok) Abgleich.Ruhe else Abgleich.Offline) }
        }
    }

    private fun gespeichertUndBald(e: Eintrag) {
        viewModelScope.launch {
            LeseAbgleich.eintragAendern(getApplication(), e)
        }
    }

    fun reiter(status: Status) = _zustand.update { it.copy(status = status, auswahl = null) }

    /** Lesen oder Videos zeigen. Reiter, Kategorie und Auswahl beginnen neu. */
    fun bereich(b: Bereich) {
        bereichGewaehlt = true
        if (b == _zustand.value.bereich) return
        _zustand.update { it.copy(bereich = b, status = Status.Neu, kategorie = null, auswahl = null) }
        viewModelScope.launch { speicher.metaSetzen(BEREICH, b.name) }
    }

    /** Reiter unter dem Kopf: Lesen, Videos oder die Notizen zu beiden. */
    fun blatt(b: Bereich?) {
        ansicht(if (b == null) LeseAnsichtArt.Notizen else LeseAnsichtArt.Liste)
        if (b != null) bereich(b)
    }

    /**
     * „Neu“ in der Bibliothek: ein Link von Hand. Danach zeigt die Liste, wo er liegt. Gibt es ihn schon,
     * springt sie zu diesem Eintrag, statt ihn doppelt anzulegen.
     */
    fun linkAufnehmen(url: String) {
        viewModelScope.launch {
            val e = linkSpeichern(url)
            blatt(LeseLogik.bereichVon(e))
            _zustand.update { it.copy(kategorie = null, status = it.bereich.reiter.firstOrNull { s -> s.text == LeseLogik.anzeigeStatus(e) } ?: Status.Neu) }
        }
    }

    /** Nimmt einen Link auf; gibt es ihn schon, kommt der vorhandene Eintrag. */
    suspend fun linkSpeichern(url: String): Eintrag = speicher.eintragNachUrl(url) ?: LeseAbgleich.linkAufnehmen(getApplication(), url, "")

    /** Ziel von außen, etwa die Heute-Karte: Wiedervorlage gibt es nur unter Lesen. */
    fun zeigeWiedervorlage() {
        blatt(Bereich.Lesen)
        reiter(Status.Wiedervorlage)
    }

    /** Ziel von außen: ein bestimmter Eintrag, sobald die Liste geladen ist. */
    fun zeigeEintrag(id: String) {
        viewModelScope.launch {
            val e = speicher.eintrag(id) ?: return@launch
            zustand.first { z -> z.eintraege.any { it.id == id } }
            videoSchliessen()
            when {
                LeseLogik.bereichVon(e) == Bereich.Lesen -> lesen(e)
                VideoLogik.quelle(e.url) != VideoQuelle.Extern -> { lesenSchliessen(); videoAnsehen(e) }
                // Diese Videos laufen nur in ihrer eigenen App: die Liste zeigen, in der es steht.
                else -> { lesenSchliessen(); blatt(Bereich.Videos) }
            }
        }
    }

    fun kategorie(kategorie: String?) = _zustand.update { it.copy(kategorie = kategorie, auswahl = null) }

    /** Die Suche mit einem Text aus der gemeinsamen Suche. */
    fun sucheOeffnen(text: String) {
        videoSchliessen()
        lesenSchliessen()
        suchen(text)
    }

    suspend fun artikelMit(frage: String): Set<String> = speicher.artikelSuchen(frage)

    fun sucheSchliessen() = _zustand.update { it.copy(suche = null, artikelTreffer = emptySet()) }

    fun suchen(text: String) {
        _zustand.update { it.copy(suche = text) }
        viewModelScope.launch {
            val ids = if (text.trim().length >= 3) speicher.artikelSuchen(text) else emptySet()
            if (_zustand.value.suche == text) _zustand.update { it.copy(artikelTreffer = ids) }
        }
    }

    fun sortierung(s: Sortierung) {
        _zustand.update { it.copy(sortierung = s) }
        viewModelScope.launch { speicher.metaSetzen(SORTIERUNG, s.name) }
    }

    fun ansicht(a: LeseAnsichtArt) = _zustand.update { it.copy(ansicht = a) }

    fun statusAendern(e: Eintrag, neu: Status, wann: Wann? = null) {
        val tag = if (neu == Status.Wiedervorlage) LeseLogik.pbDatum(LeseLogik.wiedervorlageAm(LocalDate.now(), wann ?: Wann.Woche)) else ""
        gespeichertUndBald(e.copy(status = neu.text, wiedervorlage = tag))
    }

    fun kategorieAendern(e: Eintrag, kategorie: String) = gespeichertUndBald(e.copy(kategorie = kategorie))

    /** In den anderen Bereich (Lesen ↔ Videos). */
    fun verschieben(e: Eintrag, ziel: Bereich) = gespeichertUndBald(LeseLogik.verschieben(e, ziel))

    // ---------- Videos ----------

    /** Video außerhalb öffnen: Es gilt als angefangen, und zurück in der App kommt die Frage „Fertig geschaut?“. */
    fun videoGeoeffnet(e: Eintrag) {
        val neu = LeseLogik.beimOeffnen(e)
        if (neu != e) gespeichertUndBald(neu)
        if (LeseLogik.anzeigeStatus(neu) != Status.Gesehen.text) _zustand.update { it.copy(fertigFrage = e.id) }
    }

    /** Video im Player der App: angefangen, Start bei [ab], sonst an der gemerkten Stelle oder der Zeit aus der Adresse. */
    fun videoAnsehen(e: Eintrag, ab: Double? = null) {
        val neu = LeseLogik.beimOeffnen(e)
        if (neu != e) gespeichertUndBald(neu)
        viewModelScope.launch {
            val start = ab ?: VideoLogik.startBei(e.url, speicher.videoStand(e.id))
            _zustand.update { it.copy(offenesVideo = e.id, videoStart = start, fertigFrage = null) }
        }
    }

    fun videoStandMerken(eintrag: String, stand: VideoStand) {
        viewModelScope.launch { speicher.videoStandSetzen(eintrag, stand) }
    }

    fun videoSchliessen() {
        _zustand.update { it.copy(offenesVideo = null) }
        speicher.neuAnzeigen() // Stelle in der Liste zeigen
    }

    fun fertigFrageWeg() = _zustand.update { it.copy(fertigFrage = null) }

    /** „Fertig geschaut“: nach „Gesehen“ und eine Notiz anbieten. */
    fun fertigGeschaut(e: Eintrag) {
        _zustand.update { it.copy(fertigFrage = null, videoNotiz = e.id) }
        gespeichertUndBald(e.copy(status = Status.Gesehen.text, wiedervorlage = ""))
    }

    fun videoNotiz(id: String?) = _zustand.update { it.copy(videoNotiz = id) }

    fun loeschen(e: Eintrag) {
        if (_zustand.value.offenerEintrag == e.id) lesenSchliessen()
        viewModelScope.launch { LeseAbgleich.eintragLoeschen(getApplication(), e) }
    }

    // ---------- Mehrfachauswahl ----------

    fun auswahlStarten(id: String? = null) = _zustand.update { it.copy(auswahl = setOfNotNull(id), rueckgaengig = null) }

    fun auswahlEnde() = _zustand.update { it.copy(auswahl = null) }

    fun auswahlUmschalten(id: String) = _zustand.update { z -> z.copy(auswahl = z.auswahl?.let { LeseLogik.umschalten(it, id) }) }

    fun auswahlAlle(sichtbar: List<String>) = _zustand.update { z -> z.copy(auswahl = LeseLogik.alleOderKeine(sichtbar, z.auswahl.orEmpty())) }

    private fun gewaehlt(): List<Eintrag> {
        val ids = _zustand.value.auswahl.orEmpty()
        return _zustand.value.eintraege.filter { it.id in ids }
    }

    /** Ändert alle gewählten Einträge, beendet die Auswahl und bietet „Rückgängig“ an. */
    private fun sammelAendern(text: String, aendern: (Eintrag) -> Eintrag) {
        val vorher = gewaehlt()
        if (vorher.isEmpty()) return
        _zustand.update { it.copy(auswahl = null, rueckgaengig = Rueckgaengig(text, vorher)) }
        viewModelScope.launch { vorher.forEach { LeseAbgleich.eintragAendern(getApplication(), aendern(it)) } }
    }

    fun auswahlStatus(neu: Status, wann: Wann? = null) {
        if (neu !in _zustand.value.bereich.reiter) return
        val tag = if (neu == Status.Wiedervorlage) LeseLogik.pbDatum(LeseLogik.wiedervorlageAm(LocalDate.now(), wann ?: Wann.Woche)) else ""
        val n = gewaehlt().size
        sammelAendern("${LeseLogik.anzahlText(n)} nach „${neu.text}“ verschoben.") { it.copy(status = neu.text, wiedervorlage = tag) }
    }

    fun auswahlKategorie(kategorie: String) {
        val n = gewaehlt().size
        sammelAendern("${LeseLogik.anzahlText(n)} in „$kategorie“.") { it.copy(kategorie = kategorie) }
    }

    fun auswahlLoeschen() {
        val weg = gewaehlt()
        _zustand.update { it.copy(auswahl = null) }
        viewModelScope.launch { weg.forEach { LeseAbgleich.eintragLoeschen(getApplication(), it) } }
    }

    /** Setzt Status, Wiedervorlage und Kategorie wieder auf den Stand vor der Sammeländerung. */
    fun rueckgaengig() {
        val r = _zustand.value.rueckgaengig ?: return
        _zustand.update { it.copy(rueckgaengig = null) }
        val jetzt = _zustand.value.eintraege.associateBy { it.id }
        viewModelScope.launch {
            r.vorher.forEach { alt ->
                val e = jetzt[alt.id] ?: return@forEach
                LeseAbgleich.eintragAendern(getApplication(), e.copy(status = alt.status, wiedervorlage = alt.wiedervorlage, kategorie = alt.kategorie, fertigAm = alt.fertigAm))
            }
        }
    }

    fun hinweisWeg() = _zustand.update { it.copy(rueckgaengig = null) }

    // ---------- Kategorien selbst pflegen ----------

    fun kategorieFehler(name: String, alt: String? = null) = LeseLogik.kategorieFehler(name, _zustand.value.kategorien, alt)

    fun kategorieAnlegen(name: String) {
        val n = name.trim()
        if (kategorieFehler(n) != null) return
        viewModelScope.launch {
            speicher.metaSetzen(KATEGORIEN_LISTE, LeseLogik.listeText(_zustand.value.kategorien + n))
            _zustand.update { it.copy(kategorieMeldung = "„$n“ angelegt.") }
        }
    }

    /** Benennt die Kategorie um und ändert alle ihre Einträge mit, auch am Heimserver. */
    fun kategorieUmbenennen(alt: String, neu: String) {
        val n = neu.trim()
        if (n == alt || kategorieFehler(n, alt) != null) return
        val z = _zustand.value
        val betroffen = z.eintraege.filter { it.kategorie.trim() == alt }
        _zustand.update { it.copy(kategorie = if (it.kategorie == alt) n else it.kategorie, kategorieMeldung = "„$alt“ heißt jetzt „$n“.") }
        viewModelScope.launch {
            speicher.metaSetzen(KATEGORIEN_LISTE, LeseLogik.listeText(LeseLogik.kategorieUmbenennen(z.kategorien, alt, n)))
            val umbenannt = LeseLogik.umbenanntLesen(speicher.meta(KATEGORIEN_UMBENANNT))
            speicher.metaSetzen(KATEGORIEN_UMBENANNT, LeseLogik.umbenanntText(LeseLogik.umbenennungMerken(umbenannt, alt, n)))
            betroffen.forEach { LeseAbgleich.eintragAendern(getApplication(), it.copy(kategorie = n)) }
        }
    }

    /** Löscht nur, wenn kein Eintrag die Kategorie benutzt. */
    fun kategorieLoeschen(name: String) {
        val z = _zustand.value
        if (z.eintraege.any { it.kategorie.trim() == name }) return
        _zustand.update { it.copy(kategorie = if (it.kategorie == name) null else it.kategorie, kategorieMeldung = "„$name“ gelöscht.") }
        viewModelScope.launch { speicher.metaSetzen(KATEGORIEN_LISTE, LeseLogik.listeText(z.kategorien - name)) }
    }

    fun kategorieMeldungWeg() = _zustand.update { it.copy(kategorieMeldung = null) }

    // ---------- Leseansicht ----------

    fun lesen(e: Eintrag) {
        _zustand.update { it.copy(offenerEintrag = e.id, artikel = ArtikelZustand.Laedt) }
        viewModelScope.launch {
            val gespeichert = speicher.artikel(e.id)
            if (gespeichert != null && gespeichert.html.isNotEmpty()) {
                _zustand.update { it.copy(artikel = ArtikelZustand.Da(gespeichert, speicher.fortschritt(e.id))) }
                return@launch
            }
            // Ältere Artikel (nur Absätze) einmal neu holen; klappt das nicht, die alte Fassung zeigen.
            val alt = gespeichert?.let { it.copy(html = ArtikelAufbereitung.ausAbsaetzen(it.absaetze)) }
            runCatching { leser.holen(e.url) }
                .onSuccess { a ->
                    speicher.artikelSpeichern(e.id, a)
                    if (_zustand.value.offenerEintrag == e.id) _zustand.update { it.copy(artikel = ArtikelZustand.Da(a)) }
                }
                .onFailure {
                    if (_zustand.value.offenerEintrag == e.id) {
                        _zustand.update { it.copy(artikel = if (alt != null) ArtikelZustand.Da(alt) else ArtikelZustand.Fehler) }
                    }
                }
        }
    }

    fun lesenSchliessen() {
        _zustand.update { it.copy(offenerEintrag = null) }
        speicher.neuAnzeigen() // Fortschritt in der Liste zeigen
    }

    fun fortschritt(eintrag: String, anteil: Float) {
        viewModelScope.launch { speicher.fortschrittSetzen(eintrag, anteil) }
    }

    fun dunkelUmschalten() {
        val neu = !_zustand.value.dunkel
        _zustand.update { it.copy(dunkel = neu) }
        viewModelScope.launch { speicher.metaSetzen("lese_dunkel", if (neu) "1" else "0") }
    }

    fun schrift(groesse: Int) {
        val g = groesse.coerceIn(14, 28)
        _zustand.update { it.copy(schriftgroesse = g) }
        viewModelScope.launch { speicher.metaSetzen("lese_groesse", g.toString()) }
    }

    // ---------- Notizen ----------

    /** Markierten Text als Zitat merken (ein Satz, ein Absatz oder über mehrere Absätze). */
    fun zitatHinzufuegen(eintrag: String, text: String) {
        val alt = _zustand.value.notizen[eintrag]
        val neu = LeseLogik.zitatDazu(alt?.zitate.orEmpty(), text)
        if (neu != alt?.zitate) notizSpeichern(eintrag, neu, alt?.gedanke.orEmpty())
    }

    fun zitatEntfernen(eintrag: String, zitat: String) {
        val alt = _zustand.value.notizen[eintrag] ?: return
        notizSpeichern(eintrag, alt.zitate - zitat, alt.gedanke)
    }

    fun notizSpeichern(eintrag: String, zitate: List<String>, gedanke: String) {
        val alt = _zustand.value.notizen[eintrag]
        if (alt == null && zitate.isEmpty() && gedanke.isBlank()) return // nichts zu merken
        val n = alt?.copy(zitate = zitate, gedanke = gedanke)
            ?: Notiz(id = LeseLogik.neueId(), eintrag = eintrag, zitate = zitate, gedanke = gedanke, neu = true)
        viewModelScope.launch {
            LeseAbgleich.notizAendern(getApplication(), n)
        }
    }
}
