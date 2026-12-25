package at.lukas.sbhome.kalender

import kotlinx.coroutines.flow.flow
import at.lukas.sbhome.core.ui.NeuText
import android.app.Application
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.CalendarContract
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import at.lukas.sbhome.core.daten.ZeitEintrag
import at.lukas.sbhome.core.daten.ZeitQuellen
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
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

@OptIn(ExperimentalCoroutinesApi::class)
class KalenderViewModel(app: Application) : AndroidViewModel(app) {
    private val quelle = KalenderQuelle(app)
    private val speicher = KalenderSpeicher.von(app)
    val einstellungen: StateFlow<KalenderEinstellungen> = speicher.einstellungen
    private val _zustand = MutableStateFlow(
        speicher.einstellungen.value.let { KalenderZustand(ansicht = it.start, wochenbeginn = it.wochenbeginn) },
    )
    val zustand: StateFlow<KalenderZustand> = _zustand
    private var laden: Job? = null

    /** To-dos anderer Module im gezeigten Zeitraum, leer wenn „To-dos anzeigen“ aus ist. */
    val todos: StateFlow<List<ZeitEintrag>> = combine(
        _zustand.map { it.tage.first() to it.tage.last() }.distinctUntilChanged(),
        speicher.einstellungen.map { it.todos }.distinctUntilChanged(),
    ) { zeitraum, an -> zeitraum to an }
        .flatMapLatest { (zeitraum, an) -> if (an) ZeitQuellen.eintraege(zeitraum.first, zeitraum.second) else flowOf(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun abhaken(e: ZeitEintrag, erledigt: Boolean) {
        viewModelScope.launch { ZeitQuellen.abhaken(e, erledigt) }
    }

    /** Der Termin auf der Detailseite; null = keine Detailseite offen. */
    private val _offen = MutableStateFlow<TerminAuswahl?>(null)
    val offen: StateFlow<TerminAuswahl?> = _offen
    private val _details = MutableStateFlow<TerminDetails?>(null)
    val details: StateFlow<TerminDetails?> = _details

    /** Alle Kalender am Handy, für Formular und Auswahl. */
    private val _kalender = MutableStateFlow<List<KalenderInfo>>(emptyList())
    val kalender: StateFlow<List<KalenderInfo>> = _kalender

    /** Offenes Formular; null = keins. */
    private val _formular = MutableStateFlow<Formular?>(null)
    val formular: StateFlow<Formular?> = _formular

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
            if (erlaubt) _kalender.value = runCatching { quelle.kalender() }.getOrDefault(emptyList())
            val termine = if (erlaubt) runCatching { quelle.termine(tage.first(), tage.last().plusDays(1), speicher.einstellungen.value.aus) }.getOrDefault(emptyList()) else emptyList()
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

    /** Termine für die gemeinsame Suche; geladen nur, solange jemand sucht. */
    val suchbar: StateFlow<List<TerminFund>> = flow { emit(quelle.fuerSuche(LocalDate.now())) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun darfSchreiben(): Boolean = quelle.darfSchreiben()

    /** Formular für einen neuen Termin am gewählten Tag. */
    fun neu() {
        val z = _zustand.value
        _formular.value = Formular(TerminEingabe.neu(z.gewaehlt, ZonedDateTime.now(), standardKalender()), id = null)
    }

    /** Formular aus dem gemeinsamen „Neu“; ohne Uhrzeit, aber mit Tag gilt der Termin ganztags. */
    fun neu(text: NeuText) {
        schliessen()
        val jetzt = ZonedDateTime.now()
        val leer = TerminEingabe.neu(text.tag ?: jetzt.toLocalDate(), jetzt, standardKalender())
        val beginn = text.zeit?.let { leer.beginn.toLocalDate().atTime(it) }
        _formular.value = Formular(
            leer.copy(
                titel = text.titel, beginn = beginn ?: leer.beginn, ende = beginn?.plusHours(1) ?: leer.ende,
                ganztags = text.tag != null && text.zeit == null,
            ),
            id = null,
        )
    }

    fun bearbeiten(d: TerminDetails) {
        _formular.value = Formular(TerminEingabe.aus(d), id = d.termin.id)
    }

    fun formularAendern(e: TerminEingabe) {
        _formular.update { it?.copy(eingabe = e, fehler = null) }
    }

    fun formularSchliessen() {
        _formular.value = null
    }

    fun speichern() {
        val f = _formular.value ?: return
        f.eingabe.fehler()?.let { fehler -> _formular.value = f.copy(fehler = fehler); return }
        _formular.value = f.copy(speichert = true)
        viewModelScope.launch {
            val ok = runCatching { quelle.speichern(f.eingabe, f.id) }
            if (ok.isFailure) {
                _formular.value = f.copy(fehler = "Speichern hat nicht geklappt. Ist der Kalender schreibbar?")
                return@launch
            }
            _formular.value = null
            val e = f.eingabe
            val (von, bis, _) = e.fuerSpeicher(java.time.ZoneId.systemDefault())
            // Nach dem Ändern die Detailseite mit den neuen Zeiten zeigen, nach dem Anlegen den Tag
            if (f.id != null) oeffnen(TerminAuswahl(f.id, von, bis)) else zeigeTagFallsNoetig(e.beginn.toLocalDate())
            neuLaden()
        }
    }

    fun loeschen(id: Long) {
        viewModelScope.launch {
            runCatching { quelle.loeschen(id) }
            schliessen()
            neuLaden()
        }
    }

    private fun zeigeTagFallsNoetig(tag: LocalDate) {
        val z = _zustand.value
        if (tag !in z.tage) _zustand.update { it.copy(datum = tag, gewaehlt = tag) }
    }

    /** Kalender für neue Termine: der eingestellte, wenn es ihn noch gibt und er schreibbar ist, sonst der Hauptkalender. */
    private fun standardKalender(): Long? {
        val k = _kalender.value
        val gewaehlt = speicher.einstellungen.value.standard
        return gewaehlt?.takeIf { id -> k.any { it.id == id && it.schreibbar } } ?: TerminEingabe.vorschlag(k)
    }

    fun kalenderZeigen(id: Long, an: Boolean) {
        speicher.kalenderZeigen(id, an)
        neuLaden()
    }

    fun einstellen(neu: (KalenderEinstellungen) -> KalenderEinstellungen) {
        speicher.aendern(neu)
        val wb = speicher.einstellungen.value.wochenbeginn
        if (wb != _zustand.value.wochenbeginn) {
            _zustand.update { it.copy(wochenbeginn = wb) }
            neuLaden()
        }
    }

    /** „Gehe zu Datum …“: Ansicht bleibt, nur der Zeitraum springt. */
    fun gehe(tag: LocalDate) {
        _zustand.update { it.copy(datum = tag, gewaehlt = tag) }
        neuLaden()
    }
}

/** Zustand des Formulars. `id` = null bei einem neuen Termin. */
data class Formular(
    val eingabe: TerminEingabe,
    val id: Long?,
    val fehler: String? = null,
    val speichert: Boolean = false,
)
