package at.lukas.sbhome.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import at.lukas.sbhome.core.daten.Profil
import at.lukas.sbhome.core.daten.ProfilSpeicher
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Profil des Handys; [Laedt] nur kurz beim Start, damit die Frage nicht aufblitzt. */
sealed interface ProfilStand {
    data object Laedt : ProfilStand
    data object Offen : ProfilStand
    data class Gewaehlt(val profil: Profil) : ProfilStand
}

class ProfilViewModel(app: Application) : AndroidViewModel(app) {
    private val speicher = ProfilSpeicher(app)

    val stand: StateFlow<ProfilStand> = speicher.profil
        .map { p -> if (p == null) ProfilStand.Offen else ProfilStand.Gewaehlt(p) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ProfilStand.Laedt)

    init {
        viewModelScope.launch { speicher.uebernehmen() }
    }

    fun waehlen(profil: Profil) {
        viewModelScope.launch { speicher.setzen(profil) }
    }
}
