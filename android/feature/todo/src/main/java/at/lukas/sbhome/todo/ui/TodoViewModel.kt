package at.lukas.sbhome.todo.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import at.lukas.sbhome.core.daten.FalschesPasswort
import at.lukas.sbhome.core.daten.HeimserverAbgleich
import at.lukas.sbhome.core.daten.HeimserverKonto
import at.lukas.sbhome.core.daten.HeimserverZustand
import at.lukas.sbhome.core.daten.PocketBase
import at.lukas.sbhome.core.daten.Profil
import at.lukas.sbhome.core.daten.ProfilSpeicher
import at.lukas.sbhome.core.daten.Warteschlange
import at.lukas.sbhome.core.daten.Zugang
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

/** Was die Seite neben dem Stand am Handy braucht. */
data class TodoAnsicht(
    val kontoGeprueft: Boolean = false,
    val angemeldet: Boolean = false,
    val profil: Profil? = null,
    val anmeldungLaeuft: Boolean = false,
    val anmeldeFehler: String? = null,
    val offeneListe: String? = null,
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
    private val konto = HeimserverKonto(app)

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
            val zugang = konto.lesen()
            val profil = zugang?.profil ?: ProfilSpeicher(app).profil.first()
            ansicht.update { it.copy(kontoGeprueft = true, angemeldet = zugang != null, profil = profil, ich = speicher.meta(TodoSpeicher.ICH)) }
            if (zugang != null) abgleichen()
        }
    }

    fun abgleichen() {
        viewModelScope.launch {
            HeimserverAbgleich.abgleichen(getApplication())
            ansicht.update { it.copy(ich = speicher.meta(TodoSpeicher.ICH)) }
        }
    }

    fun profilWaehlen(p: Profil) = ansicht.update { it.copy(profil = p) }

    /** Einmal mit dem Passwort des Profils anmelden; gilt dann für alle Module mit Heimserver. */
    fun anmelden(passwort: String) {
        val profil = ansicht.value.profil ?: return
        viewModelScope.launch {
            ansicht.update { it.copy(anmeldungLaeuft = true, anmeldeFehler = null) }
            runCatching { PocketBase().anmelden(profil.konto, passwort) }
                .onSuccess { a ->
                    konto.speichern(Zugang(profil, passwort))
                    speicher.metaSetzen(TodoSpeicher.ICH, a.record.id)
                    HeimserverAbgleich.einrichten(getApplication())
                    ansicht.update { it.copy(angemeldet = true, anmeldungLaeuft = false, ich = a.record.id) }
                    abgleichen()
                }
                .onFailure { e ->
                    val text = if (e is FalschesPasswort) e.message!! else "Heimserver nicht erreichbar. Für die erste Anmeldung muss Tailscale am Handy an sein."
                    ansicht.update { it.copy(anmeldungLaeuft = false, anmeldeFehler = text) }
                }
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

    fun sucheOeffnen() = ansicht.update {
        it.copy(offeneListe = Sammel.SUCHE, vorSuche = it.offeneListe, offeneAufgabe = null, zuletztErledigt = null, suchtext = "")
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

    /** Neue Aufgabe direkt in Mein Tag; sie landet in der ersten eigenen Liste. */
    fun aufgabeFuerHeute(titel: String) {
        if (titel.isBlank()) return
        val liste = TodoLogik.uebersicht(zustand.value.stand.listen).meine.firstOrNull() ?: return
        viewModelScope.launch {
            val a = aenderungen.aufgabeAnlegen(liste.id, titel)
            aenderungen.zuMeinTag(a.id, LocalDate.now())
        }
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

    fun aufgabeAnlegen(titel: String) {
        val liste = ansicht.value.offeneListe ?: return
        if (titel.isBlank()) return
        viewModelScope.launch { aenderungen.aufgabeAnlegen(liste, titel) }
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

    fun hinweisWeg() = ansicht.update { it.copy(zuletztErledigt = null, zuletztKopie = null) }

    fun aufgabeLoeschen(a: Aufgabe) {
        if (ansicht.value.offeneAufgabe == a.id) aufgabeOeffnen(null)
        viewModelScope.launch { aenderungen.aufgabeLoeschen(a) }
    }
}
