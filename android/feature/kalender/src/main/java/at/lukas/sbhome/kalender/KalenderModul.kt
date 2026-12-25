package at.lukas.sbhome.kalender

import at.lukas.sbhome.core.ui.NeuErgebnis
import at.lukas.sbhome.core.ui.NeuArt
import at.lukas.sbhome.core.ui.SuchTreffer
import at.lukas.sbhome.core.ui.SprungZurueck
import kotlinx.coroutines.CompletableDeferred
import java.time.LocalDate
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import at.lukas.sbhome.core.ui.PinnZettel
import at.lukas.sbhome.core.ui.pinnwandEintrag
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.MenueEintrag
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.kalender.ui.EinstellungenSeite
import at.lukas.sbhome.kalender.ui.KALENDER_RECHTE
import at.lukas.sbhome.kalender.ui.KalenderSeite
import at.lukas.sbhome.kalender.ui.LoeschenFrage
import at.lukas.sbhome.core.ui.NeuKnopf
import at.lukas.sbhome.kalender.ui.TerminFormular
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
    override val farbe get() = Farben.Kalender
    override val flaeche get() = Farben.KalenderHell
    override val hatEinstellungen = true

    /** Termine, die heute noch kommen oder laufen. */
    @Composable
    override fun laschenZahl(): Int {
        val vm: KalenderHeuteViewModel = viewModel()
        LifecycleResumeEffect(Unit) {
            vm.neuLaden()
            onPauseOrDispose { }
        }
        val z by vm.zustand.collectAsStateWithLifecycle()
        return KalenderRaster.alsNaechstesAb(z.termine, z.jetzt).first().second.size
    }

    /** Angeheftete Termine zählen an der Pinnwand die Tage, wiederkehrende bis zum nächsten Mal. */
    @Composable
    override fun pinnZettel(eintraege: Set<String>): List<PinnZettel> {
        val context = LocalContext.current
        var termine by remember { mutableStateOf<Map<String, Termin>>(emptyMap()) }
        val scope = rememberCoroutineScope()
        LifecycleResumeEffect(eintraege) {
            val laden = scope.launch { termine = KalenderQuelle(context).angeheftete(eintraege, LocalDate.now()) }
            onPauseOrDispose { laden.cancel() }
        }
        val heute = LocalDate.now()
        return termine.filterKeys { it in eintraege }.map { (s, t) ->
            PinnZettel(s, t.titel, ziel = KalenderZiel.termin(t), tag = maxOf(t.beginn.toLocalDate(), heute))
        }
    }

    @Composable
    override fun suchen(frage: String): List<SuchTreffer> {
        val vm: KalenderViewModel = viewModel()
        val alle by vm.suchbar.collectAsStateWithLifecycle()
        val heute = LocalDate.now()
        return remember(alle, frage) {
            SuchLogik.suchen(alle, frage).map { f -> SuchTreffer(f.schluessel, f.termin.titel, SuchLogik.wann(f.termin, heute), KalenderZiel.termin(f.termin)) }
        }
    }

    /** Ein Termin braucht noch Kalender und Dauer, darum geht damit das ausgefüllte Formular auf. */
    @Composable
    override fun neuArt(): NeuArt {
        val vm: KalenderViewModel = viewModel()
        var warten by remember { mutableStateOf<CompletableDeferred<Boolean>?>(null) }
        val erlaubnis = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { e -> warten?.complete(e.values.all { it }) }
        return NeuArt(
            name = "Termin", passt = { if (it.zeit != null) 3 else 0 }, mitZeit = true, knopf = "Weiter",
            anlegen = { text, _ ->
                val darf = vm.darfSchreiben() || CompletableDeferred<Boolean>().let { d -> warten = d; erlaubnis.launch(KALENDER_RECHTE); d.await() }
                if (darf) vm.neu(text)
                NeuErgebnis(angelegt = darf, oeffnen = darf)
            },
        )
    }

    @Composable
    override fun Einstellungen(modifier: Modifier, zurueck: () -> Unit) {
        val vm: KalenderViewModel = viewModel()
        BackHandler { zurueck() }
        EinstellungenSeite(modifier, vm, zurueck)
    }

    @Composable
    override fun Seite(modifier: Modifier, ziel: String?, zurueck: () -> Unit) {
        val vm: KalenderViewModel = viewModel()
        LaunchedEffect(ziel) {
            KalenderZiel.tag(ziel)?.let(vm::zeigeTag)
            KalenderZiel.termin(ziel)?.let { vm.oeffnen(it) }
        }
        val offen by vm.offen.collectAsStateWithLifecycle()
        val formular by vm.formular.collectAsStateWithLifecycle()
        SprungZurueck(ziel?.takeIf { KalenderZiel.termin(it) != null }, offen = offen != null || formular != null, zurueck = zurueck)
        val kalender by vm.kalender.collectAsStateWithLifecycle()
        var loeschFrage by remember { mutableStateOf<TerminDetails?>(null) }
        // Schreibrecht erst fragen, wenn jemand etwas ändern will
        var nachErlaubnis by remember { mutableStateOf<(() -> Unit)?>(null) }
        val erlaubnis = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { ergebnis ->
            if (ergebnis.values.all { it }) nachErlaubnis?.invoke()
            nachErlaubnis = null
            vm.neuLaden()
        }
        fun mitSchreibrecht(aktion: () -> Unit) {
            if (vm.darfSchreiben()) aktion() else { nachErlaubnis = aktion; erlaubnis.launch(KALENDER_RECHTE) }
        }

        val f = formular
        when {
            f != null -> {
                BackHandler { vm.formularSchliessen() }
                TerminFormular(modifier, f, kalender, vm::formularAendern, vm::speichern, vm::formularSchliessen)
            }
            offen != null -> {
                BackHandler { vm.schliessen() }
                TerminSeite(modifier, vm, zurueck = vm::schliessen, menue = { d ->
                    listOf(pinnwandEintrag(id, TerminPin.schluessel(d))) + if (!d.schreibbar || d.wiederkehrend) emptyList()
                    else listOf(
                        MenueEintrag("Bearbeiten") { mitSchreibrecht { vm.bearbeiten(d) } },
                        MenueEintrag("Löschen") { mitSchreibrecht { loeschFrage = d } },
                    )
                })
            }
            else -> KalenderSeite(modifier, vm, oeffneTermin = vm::oeffnen, unten = {
                NeuKnopf("Neuer Termin", flaeche) { mitSchreibrecht(vm::neu) }
            })
        }
        loeschFrage?.let { d ->
            LoeschenFrage(d.termin.titel, d.termin.kalender, loeschen = { loeschFrage = null; vm.loeschen(d.termin.id) }, abbrechen = { loeschFrage = null })
        }
    }
}
