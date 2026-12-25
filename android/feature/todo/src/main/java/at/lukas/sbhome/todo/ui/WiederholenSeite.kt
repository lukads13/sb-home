package at.lukas.sbhome.todo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.todo.Aufgabe
import at.lukas.sbhome.todo.WiederholLogik
import at.lukas.sbhome.todo.Wiederholung
import at.lukas.sbhome.todo.Wiederholung.WArt
import java.time.DayOfWeek
import java.time.LocalDate

/** Auswahl der Wiederholung wie im Mockup: Vorlage, Abstand, Tage, „nach Plan“ oder „ab Erledigen“. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.WiederholenSeite(a: Aufgabe, speichern: (Wiederholung?) -> Unit, zurueck: () -> Unit) {
    val start = Wiederholung.aus(a.wiederholung)
    val heute = LocalDate.now()
    var art by rememberSaveable(a.id) { mutableStateOf(start?.art) }
    var abstand by rememberSaveable(a.id) { mutableStateOf(start?.abstand ?: 1) }
    var tage by rememberSaveable(a.id) { mutableStateOf(start?.tage?.map { it.value }?.toSet() ?: emptySet()) }
    var abErledigen by rememberSaveable(a.id) { mutableStateOf(start?.abErledigen ?: false) }
    val monatstag = start?.monatstag ?: (a.faellig ?: heute).dayOfMonth

    val regel = art?.let { Wiederholung(it, abstand, tage.map(DayOfWeek::of).toSet(), abErledigen, if (it == WArt.Monat) monatstag else null) }
    BackHandler { zurueck() }

    Kopf("Wiederholen", a.titel, zurueck) {
        TextButton(onClick = { speichern(regel); zurueck() }) {
            Text("Fertig", color = Farben.Tinte, style = MaterialTheme.typography.labelLarge)
        }
    }
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Auswahl("Nicht wiederholen", art == null) { art = null }
            WArt.entries.forEach { w ->
                Auswahl(w.text, art == w) {
                    val v = Wiederholung.vorlage(w, a.faellig ?: heute)
                    art = w
                    tage = v.tage.map { it.value }.toSet()
                }
            }
        }
        val aktuell = art
        if (aktuell != null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Ueberschrift("Alle")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { abstand = (abstand - 1).coerceAtLeast(1) }, enabled = abstand > 1) { Text("−") }
                    Text("$abstand", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    OutlinedButton(onClick = { abstand = (abstand + 1).coerceAtMost(12) }, enabled = abstand < 12) { Text("+") }
                    Text(if (abstand > 1) aktuell.mehrzahl else aktuell.einzahl, style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (aktuell == WArt.Woche && !abErledigen) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Ueberschrift("An diesen Tagen")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DayOfWeek.entries.forEach { d ->
                            val an = d.value in tage
                            Box(
                                Modifier.size(40.dp)
                                    .background(if (an) Farben.Tinte else Farben.Nebel, CircleShape)
                                    .toggleable(value = an, role = Role.Checkbox) { tage = if (it) tage + d.value else tage - d.value },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(WiederholLogik.TAGE_KURZ[d.value - 1], color = if (an) Farben.Blatt else Farben.Tinte, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Ueberschrift("Nächster Termin zählt")
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    SegmentedButton(selected = !abErledigen, onClick = { abErledigen = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) { Text("nach Plan") }
                    SegmentedButton(selected = abErledigen, onClick = { abErledigen = true }, shape = SegmentedButtonDefaults.itemShape(1, 2)) { Text("ab Erledigen") }
                }
                Text(
                    if (abErledigen) {
                        "Gut für Pflanzen gießen: Hakst du später ab, kommt die Aufgabe erst nach dem Abstand ab diesem Tag wieder."
                    } else {
                        "Gut für Müll und Rechnungen: Der nächste Termin steht fest, egal wann du abhakst."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Farben.TextLeise,
                )
            }
        }
        Text(
            regel?.let { WiederholLogik.text(it) } ?: "Die Aufgabe wiederholt sich nicht.",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = Farben.Todo,
        )
    }
}

@Composable
private fun Ueberschrift(text: String) = Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)

@Composable
private fun Auswahl(text: String, an: Boolean, waehlen: () -> Unit) {
    FilterChip(
        selected = an,
        onClick = waehlen,
        label = { Text(text) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Farben.TodoHell, selectedLabelColor = Farben.AufFarbe),
    )
}
