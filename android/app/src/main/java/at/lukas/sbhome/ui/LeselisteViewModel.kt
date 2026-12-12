package at.lukas.sbhome.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import at.lukas.sbhome.leseliste.Eintrag
import at.lukas.sbhome.leseliste.FalschesPasswort
import at.lukas.sbhome.leseliste.LeseKonto
import at.lukas.sbhome.leseliste.LeseLogik
import at.lukas.sbhome.leseliste.PocketBaseDienst
import at.lukas.sbhome.leseliste.Profil
import at.lukas.sbhome.leseliste.Status
import at.lukas.sbhome.leseliste.Zugang
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LeseZustand(
    /** null, solange das gespeicherte Konto noch gelesen wird. */
    val profil: Profil? = null,
    val kontoGeprueft: Boolean = false,
    val eintraege: List<Eintrag> = emptyList(),
    val laedt: Boolean = false,
    val fehler: String? = null,
    val status: Status = Status.Neu,
    val kategorie: String? = null,
)

class LeselisteViewModel(app: Application) : AndroidViewModel(app) {
    private val konto = LeseKonto(app)
    private val dienst = PocketBaseDienst()
    private var zugang: Zugang? = null
    private var token: String? = null

    private val _zustand = MutableStateFlow(LeseZustand())
    val zustand: StateFlow<LeseZustand> = _zustand

    init {
        viewModelScope.launch {
            zugang = konto.lesen()
            _zustand.update { it.copy(profil = zugang?.profil, kontoGeprueft = true) }
            if (zugang != null) laden()
        }
    }

    fun anmelden(profil: Profil, passwort: String) {
        viewModelScope.launch {
            _zustand.update { it.copy(laedt = true, fehler = null) }
            runCatching { dienst.anmelden(profil.konto, passwort) }
                .onSuccess { t ->
                    token = t
                    zugang = Zugang(profil, passwort).also { konto.speichern(it) }
                    _zustand.update { it.copy(profil = profil) }
                    laden()
                }
                .onFailure { e -> _zustand.update { it.copy(laedt = false, fehler = fehlerText(e)) } }
        }
    }

    fun abmelden() {
        viewModelScope.launch {
            konto.loeschen()
            zugang = null
            token = null
            _zustand.value = LeseZustand(kontoGeprueft = true)
        }
    }

    fun laden() {
        val z = zugang ?: return
        viewModelScope.launch {
            _zustand.update { it.copy(laedt = true, fehler = null) }
            runCatching {
                // Bei jedem Laden neu anmelden: PocketBase ignoriert abgelaufene Tokens still.
                val t = dienst.anmelden(z.profil.konto, z.passwort).also { token = it }
                dienst.alleEintraege(t)
            }
                .onSuccess { liste -> _zustand.update { it.copy(laedt = false, eintraege = liste) } }
                .onFailure { e -> _zustand.update { it.copy(laedt = false, fehler = fehlerText(e)) } }
        }
    }

    fun reiter(status: Status) = _zustand.update { it.copy(status = status) }

    fun kategorie(kategorie: String?) = _zustand.update { it.copy(kategorie = kategorie) }

    fun statusAendern(eintrag: Eintrag, neu: Status) {
        val t = token ?: return
        val vorher = _zustand.value.eintraege
        _zustand.update { it.copy(eintraege = LeseLogik.mitStatus(vorher, eintrag.id, neu)) }
        viewModelScope.launch {
            runCatching { dienst.statusSetzen(t, eintrag.id, neu) }.onFailure { e ->
                _zustand.update { it.copy(eintraege = vorher, fehler = "Status nicht gespeichert. ${fehlerText(e)}") }
            }
        }
    }

    private fun fehlerText(e: Throwable): String = when (e) {
        is FalschesPasswort -> e.message!!
        else -> "Heimserver nicht erreichbar. Ist Tailscale am Handy an?"
    }
}
