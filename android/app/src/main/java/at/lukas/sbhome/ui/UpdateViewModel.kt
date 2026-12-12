package at.lukas.sbhome.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import at.lukas.sbhome.update.Update
import at.lukas.sbhome.update.UpdateDienst
import at.lukas.sbhome.update.UpdateLogik
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed interface UpdateZustand {
    data object Ruhe : UpdateZustand
    data class Laeuft(val text: String) : UpdateZustand
    data object Aktuell : UpdateZustand
    data class Verfuegbar(val update: Update) : UpdateZustand
    data class FreigabeNoetig(val update: Update) : UpdateZustand
    data class Fehler(val text: String) : UpdateZustand
}

class UpdateViewModel(app: Application) : AndroidViewModel(app) {
    private val dienst = UpdateDienst(app)
    private val _zustand = MutableStateFlow<UpdateZustand>(UpdateZustand.Ruhe)
    val zustand: StateFlow<UpdateZustand> = _zustand
    private var gestartet = false

    /** Bei jedem 10. Start still im Hintergrund suchen; nur ein Fund wird angezeigt. */
    fun beimStart() {
        if (gestartet) return
        gestartet = true
        viewModelScope.launch {
            val nummer = dienst.startZaehlen()
            if (!UpdateLogik.sollAutomatischPruefen(nummer)) return@launch
            runCatching { dienst.suchen() }.getOrNull()?.let {
                _zustand.value = UpdateZustand.Verfuegbar(it)
            }
        }
    }

    fun manuellSuchen() {
        viewModelScope.launch {
            _zustand.value = UpdateZustand.Laeuft("Suche nach Updates …")
            _zustand.value = runCatching { dienst.suchen() }.fold(
                onSuccess = { it?.let(UpdateZustand::Verfuegbar) ?: UpdateZustand.Aktuell },
                onFailure = { UpdateZustand.Fehler(it.message ?: "unbekannter Fehler") },
            )
        }
    }

    fun installieren() {
        val update = when (val z = _zustand.value) {
            is UpdateZustand.Verfuegbar -> z.update
            is UpdateZustand.FreigabeNoetig -> z.update
            else -> return
        }
        if (!dienst.darfInstallieren()) {
            _zustand.value = UpdateZustand.FreigabeNoetig(update)
            return
        }
        viewModelScope.launch {
            _zustand.value = UpdateZustand.Laeuft("Lade Version ${update.versionName} …")
            runCatching { dienst.herunterladen(update) }.fold(
                onSuccess = {
                    _zustand.value = UpdateZustand.Ruhe
                    dienst.installieren(it)
                },
                onFailure = { _zustand.value = UpdateZustand.Fehler(it.message ?: "Download fehlgeschlagen") },
            )
        }
    }

    fun freigabeOeffnen() {
        val z = _zustand.value
        dienst.freigabeOeffnen()
        if (z is UpdateZustand.FreigabeNoetig) _zustand.value = UpdateZustand.Verfuegbar(z.update)
    }

    fun spaeter() {
        _zustand.value = UpdateZustand.Ruhe
    }
}
