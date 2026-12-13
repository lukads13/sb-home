package at.lukas.sbhome.todo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.HeuteKarte
import at.lukas.sbhome.core.ui.Platz
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.todo.ui.Auswahl
import at.lukas.sbhome.todo.ui.TodoSeite
import at.lukas.sbhome.todo.ui.TodoViewModel
import java.time.LocalDate

/** Anmeldung des Moduls To-do (Microsoft To Do) bei der Hülle. */
object TodoModul : SbModul {
    /** Ziel innerhalb des Moduls: alles Fällige. */
    const val FAELLIG = "faellig"

    override val id = "todo"
    override val titel = "To-do"
    override val beschreibung = "Listen und fällige Aufgaben aus Microsoft To Do"
    override val symbol = Symbole.Haken
    override val farbe = Farben.Todo
    override val platz = Platz.Leiste
    /** Ausgeblendet, bis die Client-ID der Microsoft-Registrierung eingetragen ist. */
    override val sichtbar: Boolean get() = MicrosoftKonto.CLIENT_ID.isNotBlank()

    @Composable
    override fun Seite(modifier: Modifier, ziel: String?, zurueck: () -> Unit) {
        val vm: TodoViewModel = viewModel()
        LaunchedEffect(ziel) { if (ziel == FAELLIG) vm.waehlen(Auswahl.Faellig) }
        TodoSeite(modifier, vm, zurueck)
    }

    @Composable
    override fun heuteKarten(): List<HeuteKarte> {
        // Dasselbe ViewModel wie die Seite: Es lädt beim App-Start einmal von Microsoft.
        val vm: TodoViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        if (!z.angemeldet) return emptyList()
        val heute = LocalDate.now()
        val faellig = TodoLogik.faellig(z.aufgaben, heute)
        if (faellig.isEmpty()) return emptyList()
        val ueberfaellig = faellig.count { it.faellig!!.isBefore(heute) }
        val text = buildString {
            append(if (faellig.size == 1) "1 Aufgabe ist fällig" else "${faellig.size} Aufgaben sind fällig")
            if (ueberfaellig > 0) append(", davon $ueberfaellig überfällig")
            append(": ")
            append(faellig.take(3).joinToString(", ") { it.titel })
            if (faellig.size > 3) append(" …")
        }
        return listOf(HeuteKarte(modul = id, farbe = farbe, titel = titel, text = text, ziel = FAELLIG))
    }
}
