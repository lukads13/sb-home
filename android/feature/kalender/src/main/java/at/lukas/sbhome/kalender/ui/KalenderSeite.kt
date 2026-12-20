package at.lukas.sbhome.kalender.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.clickable
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.LocalModulOeffnen
import at.lukas.sbhome.core.ui.MenueEintrag
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.core.daten.ZeitEintrag
import at.lukas.sbhome.kalender.Ansicht
import at.lukas.sbhome.kalender.KalenderRaster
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
    Box(modifier.fillMaxSize().background(Farben.Weiss)) {
        Column(Modifier.fillMaxSize()) {
            Kopf("Kalender", unter = "${KalenderRaster.monat(z.datum)} ${z.datum.year}", menue = eintraege) {
                OutlinedButton(
                    onClick = vm::heute,
                    border = BorderStroke(1.5.dp, Farben.TinteGedaempft),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Farben.Weiss),
                    modifier = Modifier.padding(end = 4.dp),
                ) { Text("Heute") }
            }
            Umschalter(z.ansicht, vm::ansicht)
            Periode(z.titel, zurueck = { vm.blaettern(-1) }, vor = { vm.blaettern(1) })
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

internal val KALENDER_RECHTE = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)

@Composable
private fun Umschalter(aktiv: Ansicht, waehlen: (Ansicht) -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Farben.Tinte).padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Farben.TinteHell).padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Ansicht.entries.forEach { a ->
                val an = a == aktiv
                Box(
                    Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (an) Farben.Weiss else Farben.TinteHell)
                        .clickable { waehlen(a) }
                        .semantics { role = Role.Tab; selected = an },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(a.text, style = MaterialTheme.typography.labelLarge, color = if (an) Farben.Tinte else Farben.Weiss, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun Periode(titel: String, zurueck: () -> Unit, vor: () -> Unit) {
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

/** Runder Plus-Knopf rechts unten für einen neuen Termin am gewählten Tag. */
@Composable
internal fun BoxScope.NeuKnopf(neu: () -> Unit) {
    FloatingActionButton(
        onClick = neu,
        containerColor = Farben.Fotos,
        contentColor = Farben.Weiss,
        modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
    ) { Icon(KalenderSymbole.Plus, contentDescription = "Neuer Termin") }
}
