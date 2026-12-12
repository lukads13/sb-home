package at.lukas.sbhome.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import at.lukas.sbhome.kalender.KalenderQuelle
import at.lukas.sbhome.kalender.Termin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

data class HeuteZustand(
    val jetzt: ZonedDateTime = ZonedDateTime.now(),
    val kalenderErlaubt: Boolean = false,
    val termine: List<Termin> = emptyList(),
    val laedt: Boolean = true,
)

class HeuteViewModel(app: Application) : AndroidViewModel(app) {
    private val kalender = KalenderQuelle(app)
    private val _zustand = MutableStateFlow(HeuteZustand())
    val zustand: StateFlow<HeuteZustand> = _zustand

    /** Lädt die Termine von heute und morgen neu, z. B. wenn die App wieder sichtbar wird. */
    fun neuLaden() {
        viewModelScope.launch {
            val jetzt = ZonedDateTime.now()
            val erlaubt = kalender.hatErlaubnis()
            val termine = runCatching { kalender.termine(jetzt.toLocalDate()) }.getOrDefault(emptyList())
            _zustand.value = HeuteZustand(jetzt, erlaubt, termine, laedt = false)
        }
    }
}
