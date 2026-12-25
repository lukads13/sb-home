package at.lukas.sbhome.todo.ui

import at.lukas.sbhome.todo.Wann
import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import at.lukas.sbhome.core.daten.AnmeldeStand
import at.lukas.sbhome.core.daten.HeimserverAbgleich
import at.lukas.sbhome.core.daten.HeimserverSitzung
import at.lukas.sbhome.core.daten.HeimserverZustand
import at.lukas.sbhome.core.daten.Profil
import at.lukas.sbhome.core.daten.ProfilSpeicher
import at.lukas.sbhome.core.daten.Warteschlange
import at.lukas.sbhome.todo.Aufgabe
import at.lukas.sbhome.todo.Liste
import at.lukas.sbhome.todo.SammelLogik
import at.lukas.sbhome.todo.SortierLogik
import at.lukas.sbhome.todo.Sortierung
import at.lukas.sbhome.todo.TodoAenderungen
import at.lukas.sbhome.todo.TodoErinnerung
import at.lukas.sbhome.todo.TodoLogik
import at.lukas.sbhome.todo.TodoSpeicher
import at.lukas.sbhome.todo.TodoStand
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

/** Was die Seite neben dem Stand am Handy braucht. */
data class TodoAnsicht(
    /** Anmeldestand der Hülle ist gelesen. */
    val kontoGeprueft: Boolean = false,
    /** Am Heimserver angemeldet (auch wenn der Pi das Passwort gerade ablehnt). */
    val angemeldet: Boolean = false,
    /** Der Pi lehnt das gespeicherte Passwort ab; die Hülle fragt neu. */
    val passwortFalsch: Boolean = false,
    val profil: Profil? = null,
    /** Liste, Sammelansicht oder null für den Reiter „Listen“. */
    val offeneListe: String? = Sammel.MEIN_TAG,
    /** Aufgabe, deren Detailseite offen ist. */
    val offeneAufgabe: String? = null,
    val ich: String? = null,
    /** Gerade abgehakt, für „Rückgängig“. */
    val zuletztErledigt: Aufgabe? = null,
    /** Erledigte Kopie, falls die zuletzt abgehakte Aufgabe wiederkehrend war. */
    val zuletztKopie: String? = null,
    /** Suche über alle Listen (offeneListe == Sammel.SUCHE). */
    val suchtext: String = "",
    val sucheMitErledigten: Boolean = false,
    /** Liste, aus der die Suche geöffnet wurde; dorthin geht „Zurück“. */
    val vorSuche: String? = null,
    /** Sortierung je Liste (Liste-Id → Art), am Handy gemerkt. */
    val sortierung: Map<String, Sortierung> = emptyMap(),
    /** Gerade verschoben, für „Rückgängig“. */
    val verschoben: Verschiebung? = null,
)

/** Eine Verschiebung, die sich rückgängig machen lässt. */
data class Verschiebung(val aufgabe: String, val vonListe: String, val zustaendig: String?, val text: String)

data class TodoZustand(
    val ansicht: TodoAnsicht,
    val stand: TodoStand,
    val heimserver: HeimserverZustand,
    val wartend: Int,
)

class TodoViewModel(app: Application) : AndroidViewModel(app) {
    private val speicher = TodoSpeicher.von(app)
    private val aenderungen = TodoAenderungen(app)

    private val sortSpeicher = app.getSharedPreferences("todo_sortierung", Context.MODE_PRIVATE)
    private val ansicht = MutableStateFlow(
        TodoAnsicht(sortierung = sortSpeicher.all.mapValues { Sortierung.aus(it.value as? String) }),
    )

    val zustand: StateFlow<TodoZustand> = combine(
        ansicht, speicher.stand, HeimserverAbgleich.zustand, Warteschlange.von(app).anzahl,
    ) { a, s, h, w -> TodoZustand(a, s, h, w) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, TodoZustand(TodoAnsicht(), TodoStand(), HeimserverZustand.Ruhe, 0))

    init {
        // Jede Änderung am Handy kann Erinnerungen betreffen (setzen, abhaken, löschen, Zuständig)
        viewModelScope.launch {
            speicher.stand.collect { if (it.geladen) runCatching { TodoErinnerung.planen(app) } }
        }
        viewModelScope.launch {
            speicher.laden()
            ansicht.update { it.copy(ich = speicher.meta(TodoSpeicher.ICH)) }
            // Anmelden und Abmelden macht die Hülle für alle Module; hier nur lesen.
            combine(HeimserverSitzung.stand(app), ProfilSpeicher(app).profil) { stand, handy -> stand to handy }
                .collect { (stand, handy) ->
                    val vorher = ansicht.value.angemeldet
                    val angemeldet = stand !is AnmeldeStand.Abgemeldet
                    val profil = when (stand) {
                        is AnmeldeStand.Angemeldet -> stand.profil
                        is AnmeldeStand.PasswortFalsch -> stand.profil
                        AnmeldeStand.Abgemeldet -> handy
                    }
                    ansicht.update {
                        it.copy(kontoGeprueft = true, angemeldet = angemeldet, passwortFalsch = stand is AnmeldeStand.PasswortFalsch, profil = profil)
                    }
                    if (angemeldet && !vorher) abgleichen()
                }
        }
    }

    fun abgleichen() {
        viewModelScope.launch {
            HeimserverAbgleich.abgleichen(getApplication())
            ansicht.update { it.copy(ich = speicher.meta(TodoSpeicher.ICH)) }
        }
    }

    fun listeOeffnen(id: String?) = ansicht.update { it.copy(offeneListe = id, offeneAufgabe = null, zuletztErledigt = null, verschoben = null) }

    fun sortieren(liste: String, art: Sortierung) {
        sortSpeicher.edit().putString(liste, art.name).apply()
        ansicht.update { it.copy(sortierung = it.sortierung + (liste to art)) }
    }

    /** In eine andere Liste; „Zuständig“ fällt weg, wenn das Ziel nicht geteilt ist. */
    fun verschieben(a: Aufgabe, ziel: Liste) {
        ansicht.update { it.copy(verschoben = Verschiebung(a.id, a.liste, a.zustaendig, "„${a.titel}“ ist jetzt in „${ziel.name}“"), zuletztErledigt = null) }
        viewModelScope.launch { aenderungen.aufgabeAendern(a.id) { SortierLogik.verschieben(it, ziel) } }
    }

    fun verschiebenRueckgaengig() {
        val v = ansicht.value.verschoben ?: return
        ansicht.update { it.copy(verschoben = null) }
        viewModelScope.launch { aenderungen.aufgabeAendern(v.aufgabe) { it.copy(liste = v.vonListe, zustaendig = v.zustaendig) } }
    }

    fun verschobenWeg() = ansicht.update { it.copy(verschoben = null) }

    /** Die Suche mit einem Text, z. B. aus der gemeinsamen Suche. */
    fun sucheOeffnen(text: String) = ansicht.update {
        it.copy(
            offeneListe = Sammel.SUCHE, vorSuche = if (it.offeneListe == Sammel.SUCHE) it.vorSuche else it.offeneListe,
            offeneAufgabe = null, zuletztErledigt = null, suchtext = text,
        )
    }

    fun sucheSchliessen() = ansicht.update { it.copy(offeneListe = it.vorSuche, vorSuche = null, offeneAufgabe = null, zuletztErledigt = null, suchtext = "") }

    fun suchen(text: String) = ansicht.update { it.copy(suchtext = text) }

    fun sucheErledigteUmschalten() = ansicht.update { it.copy(sucheMitErledigten = !it.sucheMitErledigten) }

    /** Mein Tag gilt nur für dieses Profil. */
    fun zuMeinTag(aufgabe: String) {
        val heute = LocalDate.now()
        if (SammelLogik.eintragHeute(zustand.value.stand.meinTag, aufgabe, heute) != null) return
        viewModelScope.launch { aenderungen.zuMeinTag(aufgabe, heute) }
    }

    fun ausMeinTag(eintrag: String) {
        viewModelScope.launch { aenderungen.ausMeinTag(eintrag) }
    }

    fun aufgabeOeffnen(id: String?) = ansicht.update { it.copy(offeneAufgabe = id, zuletztErledigt = null) }

    /** Änderung aus der Detailseite; geht immer vom gespeicherten Stand aus. */
    fun aufgabeAendern(id: String, aendern: (Aufgabe) -> Aufgabe) {
        viewModelScope.launch { aenderungen.aufgabeAendern(id, aendern) }
    }

    fun listeAnlegen(name: String, geteilt: Boolean) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val l = aenderungen.listeAnlegen(name, geteilt, TodoLogik.naechsteReihenfolge(zustand.value.stand.listen))
            listeOeffnen(l.id)
        }
    }

    fun listeAendern(l: Liste) {
        if (l.name.isBlank()) return
        viewModelScope.launch { aenderungen.listeAendern(l.copy(name = l.name.trim())) }
    }

    fun listeLoeschen(l: Liste) {
        viewModelScope.launch {
            aenderungen.listeLoeschen(l, zustand.value.stand.aufgaben.filter { it.liste == l.id }.map { it.id })
            listeOeffnen(null)
        }
    }

    /** Neue Aufgabe aus „Neu“. Für heute heißt Mein Tag, die anderen Tage werden zur Fälligkeit. */
    fun aufgabeAnlegen(titel: String, liste: String, wann: Wann) =
        aufgabeAnlegen(titel, liste, LocalDate.now().let { if (wann == Wann.Heute) it else wann.faellig(it) })

    /** Für heute kommt sie in Mein Tag, dafür braucht es keine Frist. */
    fun aufgabeAnlegen(titel: String, liste: String, tag: LocalDate?) {
        if (titel.isBlank()) return
        val heute = LocalDate.now()
        viewModelScope.launch {
            val a = aenderungen.aufgabeAnlegen(liste, titel, faellig = tag.takeIf { it != heute })
            if (tag == heute) aenderungen.zuMeinTag(a.id, heute)
        }
    }

    fun abhaken(a: Aufgabe) {
        val erledigt = !a.erledigt
        ansicht.update { it.copy(zuletztErledigt = if (erledigt) a else null, zuletztKopie = null) }
        viewModelScope.launch {
            val kopie = aenderungen.abhaken(a.id, Instant.now(), LocalDate.now())
            if (kopie != null) ansicht.update { if (it.zuletztErledigt?.id == a.id) it.copy(zuletztKopie = kopie) else it }
        }
    }

    /** Macht das letzte Abhaken rückgängig; bei wiederkehrenden Aufgaben verschwindet die Kopie, und Termin und Schritte kommen zurück. */
    fun rueckgaengig() {
        val a = ansicht.value.zuletztErledigt ?: return
        val kopie = ansicht.value.zuletztKopie
        ansicht.update { it.copy(zuletztErledigt = null, zuletztKopie = null) }
        viewModelScope.launch {
            if (kopie != null) {
                aenderungen.aufgabeLoeschen(kopie)
                aenderungen.aufgabeAendern(a.id) { it.copy(faellig = a.faellig, schritte = a.schritte, erledigt = false, erledigtAm = null) }
            } else {
                aenderungen.aufgabeAendern(a.id) { it.copy(erledigt = a.erledigt, erledigtAm = a.erledigtAm) }
            }
        }
    }

    /** Häkchen von der Heute-Karte; „false“ direkt danach macht das Abhaken ganz rückgängig. */
    fun erledigtSetzen(id: String, erledigt: Boolean) {
        viewModelScope.launch { aenderungen.erledigtSetzen(id, erledigt) }
    }

    fun hinweisWeg() = ansicht.update { it.copy(zuletztErledigt = null, zuletztKopie = null) }

    fun aufgabeLoeschen(a: Aufgabe) {
        if (ansicht.value.offeneAufgabe == a.id) aufgabeOeffnen(null)
        viewModelScope.launch { aenderungen.aufgabeLoeschen(a) }
    }
}
