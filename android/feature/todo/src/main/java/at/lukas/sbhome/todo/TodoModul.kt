package at.lukas.sbhome.todo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.HeuteKarte
import at.lukas.sbhome.core.ui.KartenZeile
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
    override val flaeche = Farben.TodoHell

    @Composable
    override fun Seite(modifier: Modifier, ziel: String?, zurueck: () -> Unit) {
        val vm: TodoViewModel = viewModel()
        LaunchedEffect(ziel) {
            when {
                ziel == MEIN_TAG -> vm.listeOeffnen(Sammel.MEIN_TAG)
                TodoZeit.aufgabeAusZiel(ziel) != null -> vm.aufgabeOeffnen(TodoZeit.aufgabeAusZiel(ziel))
            }
        }
        TodoSeite(modifier, vm, zurueck)
    }

    /**
     * Mein Tag auf „Heute“, Aufgabe für Aufgabe zum Abhaken. Ist Mein Tag leer, stehen dort die
     * Vorschläge. Das Häkchen zeichnet die Hülle; abgehakt wird über die Warteschlange, also auch offline.
     */
    @Composable
    override fun heuteKarten(): List<HeuteKarte> {
        // Dasselbe ViewModel wie die Seite: Es gleicht beim App-Start mit dem Heimserver ab.
        val vm: TodoViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        if (!z.ansicht.angemeldet) return emptyList()
        val heute = LocalDate.now()
        val meinTag = SammelLogik.meinTag(z.stand.meinTag, z.stand.aufgaben, heute)
        val vorschlaege = SammelLogik.vorschlaege(z.stand.meinTag, z.stand.aufgaben, heute, z.ansicht.profil?.anzeige)
        val kopf = SammelLogik.heuteKopf(meinTag, vorschlaege) ?: return emptyList()
        val zeilen = SammelLogik.heuteZeilen(z.stand.meinTag, z.stand.aufgaben, z.stand.listen, heute, z.ansicht.profil?.anzeige).map { r ->
            KartenZeile(
                id = r.aufgabe.id,
                text = r.aufgabe.titel,
                unter = r.unter,
                erledigt = r.aufgabe.erledigt,
                ziel = TodoZeit.ZIEL_AUFGABE + r.aufgabe.id,
                abhaken = { erledigt -> vm.erledigtSetzen(r.aufgabe.id, erledigt) },
            )
        }
        return listOf(HeuteKarte(modul = id, farbe = farbe, titel = kopf.titel, text = kopf.hinweis, ziel = MEIN_TAG, zeilen = zeilen, stand = kopf.stand))
    }

    /** Offenes aus „Mein Tag“. */
    @Composable
    override fun laschenZahl(): Int {
        val vm: TodoViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        return SammelLogik.meinTag(z.stand.meinTag, z.stand.aufgaben, LocalDate.now()).count { !it.aufgabe.erledigt }
    }

    private const val MEIN_TAG = "mein_tag"
}
