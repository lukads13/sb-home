package at.lukas.sbhome.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import at.lukas.sbhome.core.daten.ModulAuswahl
import at.lukas.sbhome.core.daten.ModulEinstellungen
import at.lukas.sbhome.core.daten.Profil
import at.lukas.sbhome.core.daten.ProfilSpeicher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Profil des Handys; [Laedt] nur kurz beim Start, damit die Frage nicht aufblitzt. */
sealed interface ProfilStand {
    data object Laedt : ProfilStand
    data object Offen : ProfilStand
    data class Gewaehlt(val profil: Profil) : ProfilStand
}

/** Profil des Handys und die Auswahl der Module für dieses Profil. */
@OptIn(ExperimentalCoroutinesApi::class)
class ProfilViewModel(app: Application) : AndroidViewModel(app) {
    private val speicher = ProfilSpeicher(app)
    private val module = ModulEinstellungen(app)

    val stand: StateFlow<ProfilStand> = speicher.profil
        .map { p -> if (p == null) ProfilStand.Offen else ProfilStand.Gewaehlt(p) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ProfilStand.Laedt)

    /** null, solange sie noch lädt. */
    val auswahl: StateFlow<ModulAuswahl?> = speicher.profil
        .flatMapLatest { p -> if (p == null) flowOf(null) else module.auswahl(p) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch { speicher.uebernehmen() }
    }

    fun waehlen(profil: Profil) {
        viewModelScope.launch { speicher.setzen(profil) }
    }

    fun modulAuswahl(neu: ModulAuswahl) {
        val p = (stand.value as? ProfilStand.Gewaehlt)?.profil ?: return
        viewModelScope.launch { module.speichern(p, neu) }
    }
}
