package at.lukas.sbhome.kalender.ui

import androidx.compose.material3.TextButton
import androidx.lifecycle.viewmodel.compose.viewModel
import at.lukas.sbhome.kalender.KalenderLogik
import at.lukas.sbhome.kalender.KalenderHeuteViewModel
import at.lukas.sbhome.core.ui.Stand
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.LocalModulOeffnen
import at.lukas.sbhome.core.ui.MenueEintrag
import at.lukas.sbhome.core.ui.Reiter
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.core.daten.ZeitEintrag
import at.lukas.sbhome.kalender.Ansicht
import at.lukas.sbhome.kalender.KalenderViewModel
import at.lukas.sbhome.kalender.Termin

/** Die Hauptseite des Moduls: Kopf, Umschalter der Ansichten, Zeile mit Pfeilen und die Ansicht selbst. */
@Composable
internal fun KalenderSeite(
    modifier: Modifier,
    vm: KalenderViewModel,
    oeffneTermin: (Termin) -> Unit,
    menue: List<MenueEintrag> = emptyList(),
    unten: @Composable BoxScope.() -> Unit = {},
) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    val kalender by vm.kalender.collectAsStateWithLifecycle()
    val einstellungen by vm.einstellungen.collectAsStateWithLifecycle()
    var auswahlOffen by remember { mutableStateOf(false) }
    var datumOffen by remember { mutableStateOf(false) }
    val todos by vm.todos.collectAsStateWithLifecycle()
    // Gemerkt wird nur, welcher Eintrag offen ist; der Stand kommt laufend aus der Quelle.
    var todoOffen by remember { mutableStateOf<Pair<String, String>?>(null) }
    val modulOeffnen = LocalModulOeffnen.current
    val todoAntippen: (ZeitEintrag) -> Unit = { todoOffen = it.modul to it.id }
    val eintraege = listOf(
        MenueEintrag("Kalender einblenden …") { auswahlOffen = true },
        MenueEintrag("To-dos anzeigen", haken = einstellungen.todos) { vm.einstellen { it.copy(todos = !it.todos) } },
        MenueEintrag("Gehe zu Datum …") { datumOffen = true },
    ) + menue
    val erlaubnis = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { vm.neuLaden() }
    Box(modifier.fillMaxSize().background(Farben.Blatt)) {
        Column(Modifier.fillMaxSize()) {
            Kopf("Kalender", menue = eintraege, stand = { NaechsterTermin(oeffneTermin) })
            Reiter(Ansicht.entries, z.ansicht, Farben.KalenderHell, text = { it.text }, waehlen = vm::ansicht)
            Periode(
                z.titel, zurueck = { vm.blaettern(-1) }, vor = { vm.blaettern(1) },
                heute = if (z.jetzt.toLocalDate() in z.tage && z.gewaehlt == z.jetzt.toLocalDate()) null else vm::heute,
            )
            HorizontalDivider(color = Farben.Linie)
            if (!z.erlaubt && !z.laedt) {
                KeineErlaubnis { erlaubnis.launch(KALENDER_RECHTE) }
            } else {
                Box(Modifier.fillMaxSize().clipToBounds().wischen(vm::blaettern)) {
                    when (z.ansicht) {
                        Ansicht.Tag, Ansicht.Woche -> Zeitraster(
                            tage = z.tage, termine = z.termine, jetzt = z.jetzt, oeffne = oeffneTermin, tagAntippen = vm::tagGewaehlt,
                            todos = todos, todoAntippen = todoAntippen,
                        )
                        Ansicht.ZweiWochen -> ZweiWochen(z.tage, z.termine, z.jetzt, oeffneTermin, vm::tagGewaehlt, todos, todoAntippen)
                        Ansicht.Monat -> Monat(z.tage, z.datum, z.gewaehlt, z.termine, z.jetzt, oeffneTermin, vm::tagGewaehlt, todos, todoAntippen)
                    }
                }
            }
        }
        unten()
    }
    if (auswahlOffen) KalenderAuswahl(kalender, einstellungen.aus, vm::kalenderZeigen) { auswahlOffen = false }
    if (datumOffen) GeheZuDatum(z.gewaehlt, vm::gehe) { datumOffen = false }
    val offenerTodo = todoOffen?.let { (modul, id) -> todos.firstOrNull { it.modul == modul && it.id == id } }
    if (offenerTodo != null) {
        ToDoBlatt(
            offenerTodo,
            abhaken = { vm.abhaken(offenerTodo, it) },
            oeffnen = offenerTodo.ziel?.let { ziel -> { todoOffen = null; modulOeffnen(offenerTodo.modul, ziel) } },
            schliessen = { todoOffen = null },
        )
    }
}

/** Kurzer Stand im Kopf: was als Nächstes kommt, sonst dass nichts mehr ansteht. */
@Composable
private fun NaechsterTermin(oeffneTermin: (Termin) -> Unit, vm: KalenderHeuteViewModel = viewModel()) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    if (!z.erlaubt) return
    val naechster = KalenderLogik.naechster(z.termine, z.jetzt)
    if (naechster == null) Stand("Nichts geplant", "in den nächsten Tagen", Farben.KalenderHell)
    else Stand(naechster.titel, KalenderLogik.wannText(naechster, z.jetzt), Farben.KalenderHell) { oeffneTermin(naechster) }
}

internal val KALENDER_RECHTE = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)

@Composable
private fun Periode(titel: String, zurueck: () -> Unit, vor: () -> Unit, heute: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = zurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück", tint = Farben.Tinte) }
        Text(
            titel,
            style = MaterialTheme.typography.titleMedium,
            color = Farben.Tinte,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = vor) { Icon(Symbole.Zurueck, contentDescription = "Weiter", tint = Farben.Tinte, modifier = Modifier.rotate(180f)) }
        // Nur, wenn man weggeblättert hat
        if (heute != null) TextButton(onClick = heute) { Text("Heute", color = Farben.Kalender) }
    }
}

@Composable
private fun KeineErlaubnis(freigeben: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Erlaube den Zugriff auf deinen Kalender, dann erscheinen hier deine Termine aus dem Google Kalender.",
            style = MaterialTheme.typography.bodyLarge,
            color = Farben.Tinte,
        )
        Button(onClick = freigeben, colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte)) { Text("Kalender freigeben") }
    }
}
