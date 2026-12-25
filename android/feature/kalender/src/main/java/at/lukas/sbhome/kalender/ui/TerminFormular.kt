package at.lukas.sbhome.kalender.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.kalender.Formular
import at.lukas.sbhome.kalender.KalenderInfo
import at.lukas.sbhome.kalender.KalenderRaster
import at.lukas.sbhome.kalender.TerminEingabe
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

private val ERINNERUNGEN = listOf(null, 0, 10, 30, 60, 24 * 60)
private val Fehler = Color(0xFFB42318)

/** Formular „Neuer Termin“ und „Termin bearbeiten“. Gespeichert wird im gewählten Google-Kalender. */
@Composable
internal fun TerminFormular(
    modifier: Modifier,
    f: Formular,
    kalender: List<KalenderInfo>,
    aendern: (TerminEingabe) -> Unit,
    speichern: () -> Unit,
    abbrechen: () -> Unit,
) {
    val e = f.eingabe
    Column(modifier.fillMaxSize().background(Farben.Weiss)) {
        Kopf(if (f.id == null) "Neuer Termin" else "Termin bearbeiten", zurueck = abbrechen) {
            TextButton(onClick = speichern, enabled = !f.speichert) { Text("Speichern", color = Farben.Tinte, style = MaterialTheme.typography.titleMedium) }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            f.fehler?.let { Text(it, color = Fehler, style = MaterialTheme.typography.titleMedium) }
            OutlinedTextField(
                value = e.titel,
                onValueChange = { aendern(e.copy(titel = it)) },
                label = { Text("Titel") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Ganztägig", style = MaterialTheme.typography.bodyLarge, color = Farben.Tinte, modifier = Modifier.weight(1f))
                Switch(
                    checked = e.ganztags,
                    onCheckedChange = { aendern(e.mitGanztags(it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = Farben.Kalender),
                )
            }
            ZeitZeile(if (e.ganztags) "Erster Tag" else "Beginn", e.beginn, e.ganztags) { aendern(e.mitBeginn(it)) }
            ZeitZeile(if (e.ganztags) "Letzter Tag" else "Ende", e.ende, e.ganztags) { aendern(e.copy(ende = it)) }

            Text("Kalender", style = MaterialTheme.typography.labelLarge, color = Farben.TextLeise)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                kalender.filter { it.schreibbar }.forEach { k ->
                    FilterChip(
                        selected = e.kalenderId == k.id,
                        onClick = { aendern(e.copy(kalenderId = k.id)) },
                        label = { Text(k.name) },
                        leadingIcon = { Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(Color(k.farbe))) },
                    )
                }
            }
            OutlinedTextField(
                value = e.ort,
                onValueChange = { aendern(e.copy(ort = it)) },
                label = { Text("Ort") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Erinnerung", style = MaterialTheme.typography.labelLarge, color = Farben.TextLeise)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ERINNERUNGEN.forEach { m ->
                    FilterChip(
                        selected = e.erinnerung == m,
                        onClick = { aendern(e.copy(erinnerung = m)) },
                        label = { Text(if (m == null) "Keine" else KalenderRaster.erinnerungText(m)) },
                    )
                }
            }
            OutlinedTextField(
                value = e.beschreibung,
                onValueChange = { aendern(e.copy(beschreibung = it)) },
                label = { Text("Beschreibung") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                "Wird im Google Kalender gespeichert. Ohne Netz gleicht Android die Änderung später ab.",
                style = MaterialTheme.typography.bodySmall,
                color = Farben.TextLeise,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ZeitZeile(titel: String, wert: LocalDateTime, nurTag: Boolean, setzen: (LocalDateTime) -> Unit) {
    var datumOffen by remember { mutableStateOf(false) }
    var zeitOffen by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(titel, style = MaterialTheme.typography.labelLarge, color = Farben.TextLeise)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val d = wert.toLocalDate()
            OutlinedButton(onClick = { datumOffen = true }, modifier = Modifier.weight(1f)) {
                Text("${KalenderRaster.wochentagKurz(d)} ${d.dayOfMonth}. ${KalenderRaster.monat(d)} ${d.year}", color = Farben.Tinte)
            }
            if (!nurTag) {
                OutlinedButton(onClick = { zeitOffen = true }) { Text("%02d:%02d".format(wert.hour, wert.minute), color = Farben.Tinte) }
            }
        }
    }
    if (datumOffen) {
        val zustand = rememberDatePickerState(initialSelectedDateMillis = wert.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { datumOffen = false },
            confirmButton = {
                TextButton(onClick = {
                    zustand.selectedDateMillis?.let { ms ->
                        val tag = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        setzen(tag.atTime(wert.toLocalTime()))
                    }
                    datumOffen = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { datumOffen = false }) { Text("Abbrechen") } },
        ) { DatePicker(state = zustand) }
    }
    if (zeitOffen) {
        val zustand = rememberTimePickerState(initialHour = wert.hour, initialMinute = wert.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { zeitOffen = false },
            confirmButton = {
                TextButton(onClick = { setzen(wert.toLocalDate().atTime(LocalTime.of(zustand.hour, zustand.minute))); zeitOffen = false }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { zeitOffen = false }) { Text("Abbrechen") } },
            text = { TimePicker(state = zustand) },
        )
    }
}

/** Rückfrage vor dem Löschen. */
@Composable
internal fun LoeschenFrage(titel: String, kalender: String, loeschen: () -> Unit, abbrechen: () -> Unit) {
    AlertDialog(
        onDismissRequest = abbrechen,
        title = { Text("Termin löschen?") },
        text = { Text("„$titel“ verschwindet auch aus dem Google Kalender, für alle, die „$kalender“ sehen.") },
        confirmButton = { TextButton(onClick = loeschen) { Text("Löschen", color = Fehler) } },
        dismissButton = { TextButton(onClick = abbrechen) { Text("Abbrechen") } },
    )
}

