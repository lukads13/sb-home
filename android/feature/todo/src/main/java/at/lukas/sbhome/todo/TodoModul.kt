package at.lukas.sbhome.todo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.HeuteKarte
import at.lukas.sbhome.core.ui.Platz
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.todo.ui.Sammel
import at.lukas.sbhome.todo.ui.TodoSeite
import at.lukas.sbhome.todo.ui.TodoViewModel
import java.time.LocalDate

/**
 * Anmeldung des Moduls To-do bei der Hülle: eigene Listen am Heimserver, auch offline.
 * Die Anbindung an Microsoft To Do liegt ausgeblendet im Paket `microsoft`.
 */
object TodoModul : SbModul {
    override val id = "todo"
    override val titel = "To-do"
    override val beschreibung = "Eigene und geteilte Listen, auch ohne Netz"
    override val symbol = Symbole.Haken
    override val farbe = Farben.Todo
    override val platz = Platz.Leiste

    @Composable
    override fun Seite(modifier: Modifier, ziel: String?, zurueck: () -> Unit) {
        val vm: TodoViewModel = viewModel()
        LaunchedEffect(ziel) {
            when {
                ziel == MEIN_TAG -> vm.listeOeffnen(Sammel.MEIN_TAG)
                ziel != null && ziel.startsWith(TodoErinnerung.ZIEL_AUFGABE) -> vm.aufgabeOeffnen(ziel.removePrefix(TodoErinnerung.ZIEL_AUFGABE))
            }
        }
        TodoSeite(modifier, vm, zurueck)
    }

    /** Mein Tag auf „Heute“. Direkt abhaken kommt, sobald core Karten mit Aktionen kann; bis dahin öffnet die Karte Mein Tag. */
    @Composable
    override fun heuteKarten(): List<HeuteKarte> {
        // Dasselbe ViewModel wie die Seite: Es gleicht beim App-Start mit dem Heimserver ab.
        val vm: TodoViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        if (!z.ansicht.angemeldet) return emptyList()
        val heute = LocalDate.now()
        val zeilen = SammelLogik.meinTag(z.stand.meinTag, z.stand.aufgaben, heute)
        val vorschlaege = SammelLogik.vorschlaege(z.stand.meinTag, z.stand.aufgaben, heute, z.ansicht.profil?.anzeige)
        val text = SammelLogik.heuteText(zeilen, vorschlaege) ?: return emptyList()
        return listOf(HeuteKarte(modul = id, farbe = farbe, titel = "Mein Tag", text = text, ziel = MEIN_TAG))
    }

    private const val MEIN_TAG = "mein_tag"
}
