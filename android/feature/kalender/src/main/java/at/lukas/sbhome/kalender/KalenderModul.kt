package at.lukas.sbhome.kalender

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Platz
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.kalender.ui.KalenderSeite
import at.lukas.sbhome.kalender.ui.TerminSeite

/**
 * Anmeldung des Moduls Kalender bei der Hülle. Termine kommen aus dem Kalender-Speicher von Android.
 * Sprungziele: „tag/2026-12-17“ öffnet einen Tag, „termin/<id>/<beginn>/<ende>“ einen Termin.
 */
object KalenderModul : SbModul {
    override val id = "kalender"
    override val titel = "Kalender"
    override val beschreibung = "Termine aus dem Google Kalender"
    override val symbol = Symbole.Kalender
    override val farbe = Farben.Kalender
    override val platz = Platz.Leiste

    @Composable
    override fun Seite(modifier: Modifier, ziel: String?, zurueck: () -> Unit) {
        val vm: KalenderViewModel = viewModel()
        LaunchedEffect(ziel) {
            KalenderZiel.tag(ziel)?.let(vm::zeigeTag)
            KalenderZiel.termin(ziel)?.let { vm.oeffnen(it) }
        }
        val offen by vm.offen.collectAsStateWithLifecycle()
        if (offen != null) {
            BackHandler { vm.schliessen() }
            TerminSeite(modifier, vm, zurueck = vm::schliessen)
        } else {
            KalenderSeite(modifier, vm, oeffneTermin = vm::oeffnen)
        }
    }
}
