package at.lukas.sbhome.todo.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import at.lukas.sbhome.todo.Aufgabe
import at.lukas.sbhome.todo.AnmeldungAbgelaufen
import at.lukas.sbhome.todo.GraphDienst
import at.lukas.sbhome.todo.MicrosoftKonto
import at.lukas.sbhome.todo.TodoListe
import at.lukas.sbhome.todo.TodoLogik
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Auswahl oben: alles Fällige über alle Listen, oder eine bestimmte Liste. */
sealed interface Auswahl {
    data object Faellig : Auswahl
    data class Liste(val id: String) : Auswahl
}

data class TodoZustand(
    val eingerichtet: Boolean = true,
    val geprueft: Boolean = false,
    val angemeldet: Boolean = false,
    val laedt: Boolean = false,
    val fehler: String? = null,
    val listen: List<TodoListe> = emptyList(),
    val aufgaben: List<Aufgabe> = emptyList(),
    val auswahl: Auswahl = Auswahl.Faellig,
    /** Gerade abgehakt, für „Rückgängig“. */
    val zuletztErledigt: Aufgabe? = null,
)

class TodoViewModel(app: Application) : AndroidViewModel(app) {
    private val konto = MicrosoftKonto.von(app)
    private val dienst = GraphDienst(konto)

    private val _zustand = MutableStateFlow(TodoZustand(eingerichtet = konto.eingerichtet))
    val zustand: StateFlow<TodoZustand> = _zustand

    init {
        viewModelScope.launch {
            val an = konto.eingerichtet && konto.angemeldet()
            _zustand.update { it.copy(geprueft = true, angemeldet = an) }
            if (an) laden()
        }
        viewModelScope.launch {
            MicrosoftKonto.rueckmeldung.filterNotNull().collect { r ->
                MicrosoftKonto.rueckmeldung.value = null
                einloesen(r)
            }
        }
    }

    /** Adresse für den Chrome-Tab. */
    suspend fun anmeldeAdresse(): String = konto.anmeldeAdresse()

    private suspend fun einloesen(r: TodoLogik.Rueckmeldung) {
        if (r.code == null) {
            _zustand.update { it.copy(fehler = r.fehler?.let { f -> "Anmeldung abgebrochen: $f" } ?: "Anmeldung abgebrochen.") }
            return
        }
        _zustand.update { it.copy(laedt = true, fehler = null) }
        runCatching { konto.codeEinloesen(r.code, r.state) }
            .onSuccess {
                _zustand.update { it.copy(angemeldet = true) }
                laden()
            }
            .onFailure { e -> _zustand.update { it.copy(laedt = false, fehler = e.message ?: "Anmeldung fehlgeschlagen.") } }
    }

    fun laden() {
        viewModelScope.launch {
            _zustand.update { it.copy(laedt = true, fehler = null) }
            runCatching { dienst.alles() }
                .onSuccess { (listen, aufgaben) ->
                    _zustand.update { z ->
                        // Ist die gewählte Liste weg (in To Do gelöscht), zurück auf „Fällig“.
                        val auswahl = when (val a = z.auswahl) {
                            is Auswahl.Liste -> if (listen.any { it.id == a.id }) a else Auswahl.Faellig
                            Auswahl.Faellig -> a
                        }
                        z.copy(laedt = false, listen = listen, aufgaben = aufgaben, auswahl = auswahl)
                    }
                }
                .onFailure(::fehlschlag)
        }
    }

    fun waehlen(auswahl: Auswahl) = _zustand.update { it.copy(auswahl = auswahl) }

    /** Abhaken: sofort aus der Liste, dann an Microsoft. Klappt es nicht, kommt sie zurück. */
    fun abhaken(a: Aufgabe) {
        _zustand.update { z -> z.copy(aufgaben = z.aufgaben - a, zuletztErledigt = a) }
        viewModelScope.launch {
            runCatching { dienst.erledigt(a, true) }.onFailure { e ->
                _zustand.update { z -> z.copy(aufgaben = z.aufgaben + a, zuletztErledigt = null) }
                fehlschlag(e)
            }
        }
    }

    fun rueckgaengig() {
        val a = _zustand.value.zuletztErledigt ?: return
        _zustand.update { z -> z.copy(aufgaben = z.aufgaben + a, zuletztErledigt = null) }
        viewModelScope.launch {
            runCatching { dienst.erledigt(a, false) }.onFailure { e ->
                _zustand.update { z -> z.copy(aufgaben = z.aufgaben - a) }
                fehlschlag(e)
            }
        }
    }

    fun hinweisWeg() = _zustand.update { it.copy(zuletztErledigt = null) }

    /** Neue Aufgabe in der gewählten Liste; unter „Fällig“ in der Standardliste mit heute als Datum. */
    fun anlegen(titel: String) {
        if (titel.isBlank()) return
        val z = _zustand.value
        val (liste, faellig) = when (val a = z.auswahl) {
            is Auswahl.Liste -> a.id to null
            Auswahl.Faellig -> (z.listen.firstOrNull { it.standard } ?: z.listen.firstOrNull())?.id to LocalDate.now()
        }
        if (liste == null) return
        viewModelScope.launch {
            runCatching { dienst.anlegen(liste, titel, faellig) }
                .onSuccess { neu -> _zustand.update { it.copy(aufgaben = it.aufgaben + neu) } }
                .onFailure(::fehlschlag)
        }
    }

    fun abmelden() {
        viewModelScope.launch {
            konto.abmelden()
            _zustand.value = TodoZustand(eingerichtet = konto.eingerichtet, geprueft = true)
        }
    }

    private fun fehlschlag(e: Throwable) {
        if (e is AnmeldungAbgelaufen) {
            _zustand.value = TodoZustand(eingerichtet = konto.eingerichtet, geprueft = true, fehler = "Die Anmeldung bei Microsoft ist abgelaufen. Bitte melde dich neu an.")
        } else {
            _zustand.update { it.copy(laedt = false, fehler = "Microsoft To Do ist gerade nicht erreichbar. Prüfe die Internetverbindung.") }
        }
    }
}
