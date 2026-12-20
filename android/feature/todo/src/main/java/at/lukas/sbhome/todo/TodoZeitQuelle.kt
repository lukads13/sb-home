package at.lukas.sbhome.todo

import android.content.Context
import androidx.compose.ui.graphics.toArgb
import at.lukas.sbhome.core.daten.ZeitEintrag
import at.lukas.sbhome.core.daten.ZeitQuelle
import at.lukas.sbhome.core.ui.Farben
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import java.time.LocalDate

/** Aufgaben mit Fälligkeitsdatum für andere Module, z. B. den Kalender. Die Hülle meldet sie an. */
class TodoZeitQuelle(context: Context) : ZeitQuelle {
    private val speicher = TodoSpeicher.von(context)
    private val aenderungen = TodoAenderungen(context.applicationContext)

    override val modul = TodoModul.id

    override fun eintraege(von: LocalDate, bis: LocalDate): Flow<List<ZeitEintrag>> = speicher.stand
        .onStart { if (!speicher.stand.value.geladen) speicher.laden() }
        .map { TodoZeit.eintraege(it.aufgaben, von, bis, FARBE) }
        .distinctUntilChanged()

    override suspend fun abhaken(id: String, erledigt: Boolean) = aenderungen.erledigtSetzen(id, erledigt)

    private companion object {
        val FARBE = Farben.Todo.toArgb().toLong() and 0xFFFFFFFFL
    }
}
