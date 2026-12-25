package at.lukas.sbhome.notizen.ui

import at.lukas.sbhome.notizen.EingangLogik
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import at.lukas.sbhome.core.daten.AbgleichLogik
import at.lukas.sbhome.core.daten.AnmeldeStand
import at.lukas.sbhome.core.daten.HeimserverAbgleich
import at.lukas.sbhome.core.daten.HeimserverSitzung
import at.lukas.sbhome.core.daten.HeimserverZustand
import at.lukas.sbhome.core.daten.Profil
import at.lukas.sbhome.core.daten.ProfilSpeicher
import at.lukas.sbhome.core.daten.Warteschlange
import at.lukas.sbhome.notizen.Label
import at.lukas.sbhome.notizen.Notiz
import at.lukas.sbhome.notizen.NotizAenderungen
import at.lukas.sbhome.notizen.NotizJson
import at.lukas.sbhome.notizen.NotizLogik
import at.lukas.sbhome.notizen.NotizSpeicher
import at.lukas.sbhome.notizen.NotizStand
import at.lukas.sbhome.notizen.SuchLogik
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant

/** Was außer dem Editor zu sehen ist. */
enum class Bereich(val text: String) {
    Notizen("Notizen"), Nachschlagen("Nachschlagen"), Geteilt("Geteilt"),
    Archiv("Archiv"), Papierkorb("Papierkorb"), Labels("Labels");

    companion object {
        /** Die Ansichten unter dem Kopf; der Rest liegt eine Ebene tiefer im Menü. */
        val REITER = listOf(Notizen, Nachschlagen, Geteilt)
    }
}

/** Eine Meldung unten, mit „Rückgängig“, wenn [vorher] gesetzt ist. */
data class Hinweis(val text: String, val vorher: Notiz? = null)

/** Die offene Notiz. Jede neue [ladung] bringt [titel] und [text] in den Editor. */
data class EditorStand(
    val id: String,
    val titel: String,
    val text: String,
    val ladung: Int = 0,
    /** Gerade angelegt, der Cursor kommt gleich in den Text. */
    val neu: Boolean = false,
)

data class NotizAnsicht(
    /** Anmeldestand der Hülle ist gelesen. */
    val kontoGeprueft: Boolean = false,
    val angemeldet: Boolean = false,
    val passwortFalsch: Boolean = false,
    val profil: Profil? = null,
    /** Konto-Id am Heimserver, null bis zum ersten Abgleich. */
    val ich: String? = null,
    val bereich: Bereich = Bereich.Notizen,
    val editor: EditorStand? = null,
    val hinweis: Hinweis? = null,
    /** Suchtext, null = Suche zu. */
    val suche: String? = null,
    /** Nur Notizen mit diesem Label zeigen. */
    val labelFilter: String? = null,
)

data class NotizZustand(
    val ansicht: NotizAnsicht,
    val stand: NotizStand,
    val heimserver: HeimserverZustand,
    val wartend: Int,
    /** Der letzte Abgleich kam nicht durch. Bleibt während des nächsten Versuchs stehen, sonst springt die Seite. */
    val offline: Boolean = false,
) {
    val offen: Notiz? get() = ansicht.editor?.let { e -> stand.notizen.firstOrNull { it.id == e.id } }
}

class NotizViewModel(app: Application) : AndroidViewModel(app) {
    private val speicher = NotizSpeicher.von(app)
    private val aenderungen = NotizAenderungen(app)
    private val hintergrund = NotizAenderungen.hintergrund
    private val ansicht = MutableStateFlow(NotizAnsicht())

    private var offline = false

    val zustand: StateFlow<NotizZustand> = combine(
        ansicht, speicher.stand, HeimserverAbgleich.zustand, Warteschlange.von(app).anzahl,
    ) { a, s, h, w ->
        if (h != HeimserverZustand.Laeuft) offline = h == HeimserverZustand.NichtErreichbar
        NotizZustand(a, s, h, w, offline)
    }
        .stateIn(viewModelScope, SharingStarted.Eagerly, NotizZustand(NotizAnsicht(), NotizStand(), HeimserverZustand.Ruhe, 0))

    /** Was im Editor steht. Bleibt nach dem Schließen, bis die nächste Notiz aufgeht, denn der Editor meldet sich noch einmal. */
    private var entwurf: Entwurf? = null
    private var sichern: Job? = null

    init {
        viewModelScope.launch {
            speicher.laden()
            combine(HeimserverSitzung.stand(app), ProfilSpeicher(app).profil) { stand, handy -> stand to handy }
                .collect { (stand, handy) ->
                    val vorher = ansicht.value.angemeldet
                    val angemeldet = stand !is AnmeldeStand.Abgemeldet
                    val profil = when (stand) {
                        is AnmeldeStand.Angemeldet -> stand.profil
                        is AnmeldeStand.PasswortFalsch -> stand.profil
                        AnmeldeStand.Abgemeldet -> handy
                    }
                    if (profil != null) {
                        if (ansicht.value.profil != null && ansicht.value.profil != profil) verwerfen()
                        speicher.fuerProfil(profil)
                    }
                    val ich = speicher.meta(NotizSpeicher.ICH)
                    ansicht.update {
                        it.copy(kontoGeprueft = true, angemeldet = angemeldet, passwortFalsch = stand is AnmeldeStand.PasswortFalsch, profil = profil, ich = ich)
                    }
                    if (angemeldet && !vorher) abgleichen()
                }
        }
        viewModelScope.launch { speicher.stand.collect { if (it.geladen) vonAussen(it) } }
    }

    fun abgleichen() {
        viewModelScope.launch {
            HeimserverAbgleich.abgleichen(getApplication())
            val ich = speicher.meta(NotizSpeicher.ICH)
            ansicht.update { it.copy(ich = ich) }
        }
    }

    fun bereichZeigen(b: Bereich) = ansicht.update { it.copy(bereich = b, hinweis = null, labelFilter = null) }

    fun suchen(text: String?) = ansicht.update { it.copy(suche = text, hinweis = null) }

    /** Die Suche mit einem Text aus der gemeinsamen Suche. */
    fun sucheOeffnen(text: String) {
        if (ansicht.value.editor != null) schliessen()
        suchen(text)
    }

    /** Eine private Notiz aus bloßem Text: Die erste Zeile ist der Titel, wenn darunter noch etwas steht. */
    suspend fun anlegen(text: String): String {
        val zeilen = text.trim().split("\n", limit = 2)
        val jetzt = Instant.now()
        val titel = if (zeilen.size > 1 || text.length <= 80) zeilen[0].trim() else ""
        return aenderungen.anlegen(
            Notiz(
                id = AbgleichLogik.neueId(), erstelltAm = jetzt, geaendertAm = jetzt, titel = titel,
                text = EingangLogik.alsMarkdown(if (titel.isEmpty()) text else zeilen.getOrElse(1) { "" }),
            ),
        ).id
    }

    fun labelFiltern(id: String?) = ansicht.update { it.copy(labelFilter = id) }

    fun hinweisWeg() = ansicht.update { it.copy(hinweis = null) }

    // --- Editor ---

    /**
     * Stand des Editors. [gespeichert] ist, was zuletzt am Handy abgelegt oder geladen wurde, [basis] die
     * Fassung des Heimservers, auf der der Text aufbaut.
     */
    private class Entwurf(val vorlage: Notiz, val neu: Boolean) {
        val id = vorlage.id
        var titel = vorlage.titel
        var text = vorlage.text
        var basis = vorlage.fassung
        var gespeichert = titel to text
        var geschlossen = false
        val wartet get() = gespeichert != titel to text
        val leer get() = titel.isBlank() && text.isBlank()
    }

    fun oeffnen(id: String) {
        if (ansicht.value.editor?.id == id) return
        viewModelScope.launch {
            // Von einem Sprungziel aus kann der Speicher noch laden oder die Schnellnotiz gerade entstehen
            val n = withTimeoutOrNull(3000) {
                speicher.stand.mapNotNull { s -> s.notizen.firstOrNull { it.id == id } }.first()
            } ?: return@launch
            zeigen(n)
        }
    }

    private fun zeigen(n: Notiz) {
        festhalten()
        entwurf = Entwurf(n, neu = false)
        ansicht.update { it.copy(editor = EditorStand(n.id, n.titel, n.text), hinweis = null) }
    }

    /** Öffnet eine leere Notiz. Angelegt wird sie erst, wenn etwas darin steht. */
    fun neu() {
        festhalten()
        val jetzt = Instant.now()
        val n = Notiz(
            id = AbgleichLogik.neueId(), erstelltAm = jetzt, geaendertAm = jetzt,
            nachschlagen = ansicht.value.bereich == Bereich.Nachschlagen,
            geteilt = ansicht.value.bereich == Bereich.Geteilt,
            // Aus einer gefilterten Liste heraus gehört die neue Notiz dorthin
            labels = listOfNotNull(ansicht.value.labelFilter),
        )
        entwurf = Entwurf(n, neu = true)
        ansicht.update { it.copy(editor = EditorStand(n.id, "", "", neu = true), hinweis = null) }
    }

    /** Der Editor ist bereit (auch nach einem Wechsel zu einem anderen Modul): der aktuelle Text dafür. */
    fun fuerEditor(id: String): Pair<String, String>? = entwurf?.takeIf { it.id == id }?.let { it.titel to it.text }

    /** Der Editor meldet jede Änderung; gespeichert wird nach einer kurzen Tipp-Pause. */
    fun geaendert(id: String, titel: String, text: String) {
        val e = entwurf?.takeIf { it.id == id } ?: return
        e.titel = titel.take(NotizJson.MAX_TITEL)
        e.text = text.take(NotizJson.MAX_TEXT)
        sichern?.cancel()
        if (e.geschlossen) festhalten() else sichern = viewModelScope.launch { delay(PAUSE_MS); festhalten() }
    }

    /** Speichert sofort, was der Editor zuletzt gemeldet hat (Tipp-Pause, Schließen, App im Hintergrund). */
    fun festhalten() {
        sichern?.cancel()
        val e = entwurf ?: return
        if (!e.wartet) return
        val (titel, text) = e.titel to e.text
        val basis = e.basis
        e.gespeichert = titel to text
        hintergrund.launch { aenderungen.schreiben(e.vorlage, titel, text, basis) }
    }

    fun schliessen() {
        val e = entwurf
        festhalten()
        ansicht.update { it.copy(editor = null) }
        if (e == null) return
        e.geschlossen = true
        // Neu angelegt und wieder geleert: nichts davon aufheben
        if (e.neu && e.leer) hintergrund.launch { aenderungen.entfernenFallsLeer(e.id) }
    }

    private fun verwerfen() {
        sichern?.cancel()
        entwurf = null
        ansicht.update { it.copy(editor = null, hinweis = null, bereich = Bereich.Notizen, suche = null, labelFilter = null) }
    }

    /** Der Abgleich kann die offene Notiz geändert haben. Solange hier etwas zu speichern ist, gilt der Editor. */
    private fun vonAussen(stand: NotizStand) {
        val e = entwurf?.takeIf { !it.geschlossen && !it.wartet } ?: return
        val n = stand.notizen.firstOrNull { it.id == e.id } ?: return
        if (n.titel to n.text == e.gespeichert) {
            e.basis = n.fassung
            return
        }
        // Noch unterwegs: Das eigene Speichern läuft, der Stand hier ist älter.
        if (n.fassung <= e.basis) return
        e.titel = n.titel
        e.text = n.text
        e.basis = n.fassung
        e.gespeichert = n.titel to n.text
        ansicht.update { a ->
            val offen = a.editor
            if (offen?.id == e.id) a.copy(editor = offen.copy(titel = n.titel, text = n.text, ladung = offen.ladung + 1, neu = false)) else a
        }
    }

    // --- Aktionen ---

    private fun aendern(n: Notiz, hinweis: String?, aendern: (Notiz) -> Notiz) {
        festhalten()
        ansicht.update { it.copy(hinweis = hinweis?.let { t -> Hinweis(t, n) }) }
        hintergrund.launch { aenderungen.aendern(n.id, aendern = aendern) }
    }

    fun archivieren(n: Notiz) = aendern(n, "Archiviert") { NotizLogik.archivieren(it, Instant.now()) }

    fun hervorholen(n: Notiz) = aendern(n, "Wieder in den Notizen") { NotizLogik.hervorholen(it) }

    fun loeschen(n: Notiz) = aendern(n, "Im Papierkorb") { NotizLogik.loeschen(it, Instant.now()) }

    fun wiederherstellen(n: Notiz) = aendern(n, "Wiederhergestellt") { NotizLogik.wiederherstellen(it) }

    fun anheften(n: Notiz, an: Boolean) = aendern(n, null) { NotizLogik.anheften(it, an) }

    fun nachschlagen(n: Notiz, an: Boolean) =
        aendern(n, if (an) "Liegt jetzt unter Nachschlagen" else "Liegt jetzt bei den Notizen") { NotizLogik.nachschlagen(it, an) }

    fun merker(n: Notiz, an: Boolean) =
        aendern(n, if (an) "Archiviert sich in ${NotizLogik.MERKER_TAGE} Tagen" else "Bleibt jetzt stehen") { NotizLogik.merker(it, an, Instant.now()) }

    /** Nur für eigene Notizen; das prüft auch der Heimserver. */
    fun teilen(n: Notiz, an: Boolean) {
        val partner = NotizLogik.partner(ansicht.value.profil)
        aendern(n, if (an) "$partner sieht die Notiz ab dem nächsten Abgleich" else "$partner sieht die Notiz nicht mehr") { it.copy(geteilt = an) }
    }

    /** Nur Lage und Schalter, nie der Text: Der kann inzwischen weitergeschrieben sein. */
    fun rueckgaengig() {
        val v = ansicht.value.hinweis?.vorher ?: return
        ansicht.update { it.copy(hinweis = null) }
        hintergrund.launch {
            aenderungen.aendern(v.id) {
                it.copy(
                    archiviertAm = v.archiviertAm, geloeschtAm = v.geloeschtAm, merkerBis = v.merkerBis,
                    angeheftet = v.angeheftet, nachschlagen = v.nachschlagen, geteilt = v.geteilt,
                )
            }
        }
    }

    // --- Labels ---

    fun labelUmschalten(n: Notiz, label: String) = aendern(n, null) { SuchLogik.umschalten(it, label) }

    fun labelAnlegen(name: String, geteilt: Boolean, fuer: Notiz?) {
        if (name.isBlank()) return
        hintergrund.launch {
            val l = aenderungen.labelAnlegen(name, geteilt)
            if (fuer != null) aenderungen.aendern(fuer.id) { if (l.id in it.labels) it else SuchLogik.umschalten(it, l.id) }
        }
    }

    fun labelAendern(l: Label) {
        if (l.name.isNotBlank()) hintergrund.launch { aenderungen.labelAendern(l.copy(name = l.name.trim())) }
    }

    fun labelLoeschen(l: Label) {
        hintergrund.launch { aenderungen.labelLoeschen(l.id) }
    }

    fun endgueltigLoeschen(n: Notiz) {
        hintergrund.launch { aenderungen.entfernen(n.id) }
    }

    fun papierkorbLeeren() {
        val weg = NotizLogik.papierkorb(speicher.stand.value.notizen, ansicht.value.ich, Instant.now())
        hintergrund.launch { weg.forEach { aenderungen.entfernen(it.id) } }
    }

    override fun onCleared() {
        festhalten()
    }

    private companion object {
        const val PAUSE_MS = 700L
    }
}
