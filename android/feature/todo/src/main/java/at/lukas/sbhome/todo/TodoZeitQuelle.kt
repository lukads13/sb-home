package at.lukas.sbhome.todo

import android.content.Context
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.toArgb
import at.lukas.sbhome.core.daten.ZeitEintrag
import at.lukas.sbhome.core.daten.ZeitQuelle
import at.lukas.sbhome.core.ui.Farben
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import java.time.LocalDate

/** Aufgaben mit Fälligkeitsdatum für andere Module, z. B. den Kalender. Die Hülle meldet sie an. */
class TodoZeitQuelle(context: Context) : ZeitQuelle {
    private val speicher = TodoSpeicher.von(context)
    private val aenderungen = TodoAenderungen(context.applicationContext)

    override val modul = TodoModul.id

    override fun eintraege(von: LocalDate, bis: LocalDate): Flow<List<ZeitEintrag>> = combine(speicher.stand, snapshotFlow { Farben.Todo }) { s, farbe ->
        TodoZeit.eintraege(s.aufgaben, von, bis, farbe.toArgb().toLong() and 0xFFFFFFFFL)
    }
        .onStart { if (!speicher.stand.value.geladen) speicher.laden() }
        .distinctUntilChanged()

    override suspend fun abhaken(id: String, erledigt: Boolean) = aenderungen.erledigtSetzen(id, erledigt)
}
