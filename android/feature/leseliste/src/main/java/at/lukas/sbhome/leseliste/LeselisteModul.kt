package at.lukas.sbhome.leseliste

import at.lukas.sbhome.core.ui.Reiter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.HeuteKarte
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.Symbole
import androidx.activity.compose.BackHandler
import at.lukas.sbhome.leseliste.ui.KategorienSeite
import at.lukas.sbhome.leseliste.ui.LeselisteSeite
import at.lukas.sbhome.leseliste.ui.LeselisteViewModel
import java.time.LocalDate

/** Anmeldung des Moduls Bibliothek (früher Leseliste) bei der Hülle. Id bleibt „leseliste“. */
object LeselisteModul : SbModul {
    /** Ziel innerhalb des Moduls: Reiter Wiedervorlage. */
    const val WIEDERVORLAGE = "wiedervorlage"

    override val id = "leseliste"
    override val titel = "Bibliothek"
    override val beschreibung = "Gespeicherte Artikel und Videos sichten und sortieren"
    override val symbol = Symbole.Buch
    override val farbe = Farben.Leseliste
    override val flaeche = Farben.LeselisteHell
    override val hatEinstellungen = true

    /** Einstellungen der Bibliothek: Kategorien selbst pflegen. */
    @Composable
    override fun Einstellungen(modifier: Modifier, zurueck: () -> Unit) {
        val vm: LeselisteViewModel = viewModel()
        BackHandler { zurueck() }
        KategorienSeite(modifier, vm, zurueck)
    }

    @Composable
    override fun Seite(modifier: Modifier, ziel: String?, zurueck: () -> Unit) {
        val vm: LeselisteViewModel = viewModel()
        LaunchedEffect(ziel) { if (ziel == WIEDERVORLAGE) vm.zeigeWiedervorlage() }
        LeselisteSeite(modifier, vm, zurueck)
    }

    @Composable
    override fun heuteKarten(): List<HeuteKarte> {
        // Dasselbe ViewModel wie die Seite: Es gleicht beim App-Start mit dem Heimserver ab.
        val vm: LeselisteViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        val faellig = LeseLogik.faellig(z.eintraege, LocalDate.now()).size
        if (faellig == 0) return emptyList()
        return listOf(
            HeuteKarte(
                modul = id,
                farbe = farbe,
                titel = titel,
                text = if (faellig == 1) "1 Eintrag wartet in der Wiedervorlage auf dich." else "$faellig Einträge warten in der Wiedervorlage auf dich.",
                ziel = WIEDERVORLAGE,
            ),
        )
    }
}
