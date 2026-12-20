package at.lukas.sbhome.core.daten

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/**
 * Vertrag für Module, die Einträge mit Datum anbieten (z. B. To-do für den Kalender).
 * Anbieter und Anzeiger kennen sich nicht; die Hülle meldet die Quellen in [ZeitQuellen] an.
 */
interface ZeitQuelle {
    /** Id des Moduls, das die Quelle anbietet. */
    val modul: String

    /** Die Einträge im Zeitraum [von, bis], laufend aktuell (auch offline aus dem Speicher am Handy). */
    fun eintraege(von: LocalDate, bis: LocalDate): Flow<List<ZeitEintrag>>

    /** Erledigt setzen oder zurücknehmen; das Modul gleicht über seine Warteschlange ab. */
    suspend fun abhaken(id: String, erledigt: Boolean)
}

/** Die angemeldeten Quellen. Die Hülle setzt nur die von Modulen, die im Profil eingeblendet sind. */
@OptIn(ExperimentalCoroutinesApi::class)
object ZeitQuellen {
    private val _quellen = MutableStateFlow<List<ZeitQuelle>>(emptyList())
    val quellen: StateFlow<List<ZeitQuelle>> = _quellen

    fun setzen(quellen: List<ZeitQuelle>) {
        _quellen.value = quellen
    }

    /** Alle Einträge aller Quellen im Zeitraum, sortiert. */
    fun eintraege(von: LocalDate, bis: LocalDate): Flow<List<ZeitEintrag>> = _quellen.flatMapLatest { qs ->
        if (qs.isEmpty()) flowOf(emptyList())
        else combine(qs.map { q -> q.eintraege(von, bis).map { ZeitLogik.imZeitraum(it, von, bis) } }) { teile ->
            ZeitLogik.sortieren(teile.flatMap { it })
        }
    }

    /** Leitet das Abhaken an die Quelle des Moduls weiter. */
    suspend fun abhaken(eintrag: ZeitEintrag, erledigt: Boolean) {
        _quellen.value.firstOrNull { it.modul == eintrag.modul }?.abhaken(eintrag.id, erledigt)
    }
}
