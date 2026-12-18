package at.lukas.sbhome.kalender

import android.app.Application
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime

/** Was das Modul gerade zeigt. `datum` ist der Tag, um den sich die Ansicht dreht. */
data class KalenderZustand(
    val erlaubt: Boolean = false,
    val laedt: Boolean = true,
    val ansicht: Ansicht = Ansicht.Woche,
    val datum: LocalDate = LocalDate.now(),
    val gewaehlt: LocalDate = LocalDate.now(),
    val wochenbeginn: DayOfWeek = DayOfWeek.MONDAY,
    val termine: List<Termin> = emptyList(),
    val jetzt: ZonedDateTime = ZonedDateTime.now(),
) {
    val tage: List<LocalDate> get() = KalenderRaster.tage(ansicht, datum, wochenbeginn)
    val titel: String get() = KalenderRaster.titel(ansicht, datum, wochenbeginn)
}

class KalenderViewModel(app: Application) : AndroidViewModel(app) {
    private val quelle = KalenderQuelle(app)
    private val _zustand = MutableStateFlow(KalenderZustand())
    val zustand: StateFlow<KalenderZustand> = _zustand
    private var laden: Job? = null

    /** Der Termin auf der Detailseite; null = keine Detailseite offen. */
    private val _offen = MutableStateFlow<TerminAuswahl?>(null)
    val offen: StateFlow<TerminAuswahl?> = _offen
    private val _details = MutableStateFlow<TerminDetails?>(null)
    val details: StateFlow<TerminDetails?> = _details

    // Lädt neu, wenn Android den Kalender abgleicht oder eine andere App etwas ändert.
    private val beobachter = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = neuLaden()
    }

    init {
        runCatching { app.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, beobachter) }
        neuLaden()
    }

    override fun onCleared() {
        getApplication<Application>().contentResolver.unregisterContentObserver(beobachter)
    }

    fun neuLaden() {
        _offen.value?.let { detailsLaden(it) }
        laden?.cancel()
        laden = viewModelScope.launch {
            val z = _zustand.value
            val erlaubt = quelle.hatErlaubnis()
            val tage = z.tage
            val termine = if (erlaubt) runCatching { quelle.termine(tage.first(), tage.last().plusDays(1), emptySet()) }.getOrDefault(emptyList()) else emptyList()
            _zustand.update { it.copy(erlaubt = erlaubt, laedt = false, termine = termine, jetzt = ZonedDateTime.now()) }
        }
    }

    fun ansicht(a: Ansicht) {
        _zustand.update { it.copy(ansicht = a, datum = it.gewaehlt) }
        neuLaden()
    }

    /** Pfeile: einen Zeitraum vor oder zurück. Der gewählte Tag wandert mit. */
    fun blaettern(schritt: Int) {
        _zustand.update {
            val d = KalenderRaster.weiter(it.ansicht, it.datum, schritt)
            val h = LocalDate.now()
            val gewaehlt = when {
                it.ansicht != Ansicht.Monat -> d
                d.year == h.year && d.month == h.month -> h
                else -> d.withDayOfMonth(1)
            }
            it.copy(datum = d, gewaehlt = gewaehlt)
        }
        neuLaden()
    }

    fun heute() {
        val h = LocalDate.now()
        _zustand.update { it.copy(datum = h, gewaehlt = h) }
        neuLaden()
    }

    /** Tag antippen: im Monat nur wählen (Liste darunter), sonst in die Tagesansicht. */
    fun tagGewaehlt(tag: LocalDate) {
        val z = _zustand.value
        if (z.ansicht == Ansicht.Monat && tag != z.gewaehlt) {
            _zustand.update { it.copy(gewaehlt = tag) }
            return
        }
        _zustand.update { it.copy(ansicht = Ansicht.Tag, datum = tag, gewaehlt = tag) }
        neuLaden()
    }

    /** Für Sprungziele, z. B. „tag/2026-12-17“ von „Heute“. */
    fun zeigeTag(tag: LocalDate) {
        _zustand.update { it.copy(ansicht = Ansicht.Tag, datum = tag, gewaehlt = tag) }
        neuLaden()
    }

    fun oeffnen(t: Termin) = oeffnen(TerminAuswahl(t.id, t.beginn.toInstant().toEpochMilli(), t.ende.toInstant().toEpochMilli()))

    fun oeffnen(a: TerminAuswahl) {
        _details.value = null
        _offen.value = a
        detailsLaden(a)
    }

    fun schliessen() {
        _offen.value = null
        _details.value = null
    }

    private fun detailsLaden(a: TerminAuswahl) {
        viewModelScope.launch {
            val d = runCatching { quelle.details(a.id, a.beginnMs, a.endeMs) }.getOrNull()
            if (_offen.value != a) return@launch
            // Termin gibt es nicht mehr, z. B. in einer anderen App gelöscht
            if (d == null) schliessen() else _details.value = d
        }
    }
}
