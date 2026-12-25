package at.lukas.sbhome.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import at.lukas.sbhome.core.daten.AnmeldeLogik
import at.lukas.sbhome.core.daten.AnmeldeStand
import at.lukas.sbhome.core.daten.FalschesPasswort
import at.lukas.sbhome.core.daten.HeimserverSitzung
import at.lukas.sbhome.core.daten.ModulAuswahl
import at.lukas.sbhome.core.daten.ModulEinstellungen
import at.lukas.sbhome.core.daten.Profil
import at.lukas.sbhome.core.daten.ProfilSpeicher
import at.lukas.sbhome.core.ui.ThemaWahl
import at.lukas.sbhome.core.ui.UmschlagWahl
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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

/** Anmeldeseite: läuft gerade eine Prüfung, und was ist schiefgegangen? */
data class AnmeldeVersuch(val laeuft: Boolean = false, val fehler: String? = null)

/** Profil des Handys, die Auswahl der Module für dieses Profil und die Anmeldung am Heimserver. */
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

    val sticker: StateFlow<Boolean> = speicher.profil
        .flatMapLatest { p -> if (p == null) flowOf(true) else module.sticker(p) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** null, solange sie noch lädt. */
    val anmeldung: StateFlow<AnmeldeStand?> = HeimserverSitzung.stand(app)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Die Anmeldeseite von selbst zeigen (einmal, solange niemand angemeldet ist)? */
    val anmeldungFragen: StateFlow<Boolean> = combine(HeimserverSitzung.stand(app), HeimserverSitzung.gefragt(app)) { s, g ->
        AnmeldeLogik.fragen(s, g)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _versuch = MutableStateFlow(AnmeldeVersuch())
    val versuch: StateFlow<AnmeldeVersuch> = _versuch

    init {
        viewModelScope.launch { speicher.uebernehmen() }
    }

    fun anmelden(passwort: String, fertig: () -> Unit) {
        val p = (stand.value as? ProfilStand.Gewaehlt)?.profil ?: return
        viewModelScope.launch {
            _versuch.value = AnmeldeVersuch(laeuft = true)
            runCatching { HeimserverSitzung.anmelden(getApplication(), p, passwort) }
                .onSuccess { _versuch.value = AnmeldeVersuch(); fertig() }
                .onFailure { e ->
                    val text = if (e is FalschesPasswort) e.message!! else "Heimserver nicht erreichbar. Für die Anmeldung muss Tailscale am Handy an sein."
                    _versuch.value = AnmeldeVersuch(fehler = text)
                }
        }
    }

    fun ueberspringen() {
        _versuch.value = AnmeldeVersuch()
        viewModelScope.launch { HeimserverSitzung.ueberspringen(getApplication()) }
    }

    fun abmelden() {
        viewModelScope.launch { HeimserverSitzung.abmelden(getApplication()) }
    }

    fun waehlen(profil: Profil) {
        viewModelScope.launch { speicher.setzen(profil) }
    }

    fun stickerSetzen(an: Boolean) {
        val p = (stand.value as? ProfilStand.Gewaehlt)?.profil ?: return
        viewModelScope.launch { module.stickerSetzen(p, an) }
    }

    /** Zeigen tut es die Application, sobald es gespeichert ist. */
    fun aussehen(thema: ThemaWahl, umschlag: UmschlagWahl) {
        val p = (stand.value as? ProfilStand.Gewaehlt)?.profil ?: return
        viewModelScope.launch { module.aussehenSetzen(p, thema.name, umschlag.name) }
    }

    fun modulAuswahl(neu: ModulAuswahl) {
        val p = (stand.value as? ProfilStand.Gewaehlt)?.profil ?: return
        viewModelScope.launch { module.speichern(p, neu) }
    }
}
