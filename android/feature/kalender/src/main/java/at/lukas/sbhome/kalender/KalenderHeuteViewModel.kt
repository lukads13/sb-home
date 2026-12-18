package at.lukas.sbhome.kalender

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime

/** Was der Kalender-Bereich auf „Heute“ zeigt. `versatz` = Tage ab heute (0 bis 7), `woche` = 0 diese, 1 nächste. */
data class HeuteKalenderZustand(
    val erlaubt: Boolean = false,
    val laedt: Boolean = true,
    val jetzt: ZonedDateTime = ZonedDateTime.now(),
    val versatz: Int = 0,
    val woche: Int = 0,
    val termine: List<Termin> = emptyList(),
    val wochenbeginn: java.time.DayOfWeek = java.time.DayOfWeek.MONDAY,
) {
    val heute: LocalDate get() = jetzt.toLocalDate()
    val tag: LocalDate get() = heute.plusDays(versatz.toLong())
    val wochenTage: List<LocalDate>
        get() = KalenderRaster.tage(Ansicht.Woche, heute, wochenbeginn).map { it.plusWeeks(woche.toLong()) }
}

/** Lädt die Termine für „Heute“: von Wochenbeginn bis zwei Wochen voraus, ohne ausgeblendete Kalender. */
class KalenderHeuteViewModel(app: Application) : AndroidViewModel(app) {
    private val quelle = KalenderQuelle(app)
    private val speicher = KalenderSpeicher.von(app)
    private val _zustand = MutableStateFlow(HeuteKalenderZustand())
    val zustand: StateFlow<HeuteKalenderZustand> = _zustand

    fun neuLaden() {
        viewModelScope.launch {
            val jetzt = ZonedDateTime.now()
            val e = speicher.einstellungen.value
            val erlaubt = quelle.hatErlaubnis()
            val von = KalenderRaster.wochenStart(jetzt.toLocalDate(), e.wochenbeginn)
            val termine = if (erlaubt) runCatching { quelle.termine(von, von.plusDays(14), e.aus) }.getOrDefault(emptyList()) else emptyList()
            _zustand.update { it.copy(erlaubt = erlaubt, laedt = false, jetzt = jetzt, termine = termine, wochenbeginn = e.wochenbeginn) }
        }
    }

    /** Pfeile auf „Heute“: bis zu sieben Tage voraus. */
    fun tag(schritt: Int) = _zustand.update { it.copy(versatz = (it.versatz + schritt).coerceIn(0, MAX_VORAUS)) }

    fun zurueckAufHeute() = _zustand.update { it.copy(versatz = 0) }

    fun woche(w: Int) = _zustand.update { it.copy(woche = w.coerceIn(0, 1)) }

    companion object {
        const val MAX_VORAUS = 7
    }
}
