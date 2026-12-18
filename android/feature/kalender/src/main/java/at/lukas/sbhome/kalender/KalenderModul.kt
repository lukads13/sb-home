package at.lukas.sbhome.kalender

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Platz
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.kalender.ui.KalenderSeite
import java.time.LocalDate

/**
 * Anmeldung des Moduls Kalender bei der Hülle. Termine kommen aus dem Kalender-Speicher von Android.
 * Sprungziele: „tag/2026-12-17“ öffnet einen Tag.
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
        }
        KalenderSeite(modifier, vm, oeffneTermin = {})
    }
}

/** Sprungziele in das Modul, z. B. von „Heute“. */
object KalenderZiel {
    fun tag(d: LocalDate): String = "tag/$d"

    fun tag(ziel: String?): LocalDate? =
        ziel?.removePrefix("tag/")?.takeIf { ziel.startsWith("tag/") }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
}
