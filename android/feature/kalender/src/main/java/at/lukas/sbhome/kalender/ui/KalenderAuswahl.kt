package at.lukas.sbhome.kalender.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.kalender.KalenderInfo
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Auswahlliste von unten: welche Kalender das Modul und „Heute“ zeigen. Häkchen in der Farbe aus Google. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KalenderAuswahl(kalender: List<KalenderInfo>, aus: Set<Long>, zeigen: (Long, Boolean) -> Unit, schliessen: () -> Unit) {
    ModalBottomSheet(onDismissRequest = schliessen, containerColor = Farben.Blatt) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Text("Kalender einblenden", style = MaterialTheme.typography.titleLarge, color = Farben.Tinte, modifier = Modifier.padding(bottom = 8.dp))
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                var konto = ""
                kalender.forEach { k ->
                    if (k.konto != konto) {
                        konto = k.konto
                        Text(konto, style = MaterialTheme.typography.labelLarge, color = Farben.TextLeise, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
                    }
                    val an = k.id !in aus
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .toggleable(value = an, role = Role.Checkbox) { zeigen(k.id, it) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(
                            checked = an,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(checkedColor = farbeVon(k.farbe), uncheckedColor = farbeVon(k.farbe)),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(k.name, style = MaterialTheme.typography.titleMedium, color = Farben.Tinte)
                            if (!k.schreibbar) Text("nur lesen", style = MaterialTheme.typography.bodySmall, color = Farben.TextLeise)
                        }
                    }
                    HorizontalDivider(color = Farben.Linie)
                }
                if (kalender.isEmpty()) Text("Keine Kalender am Handy gefunden.", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
            }
            Button(
                onClick = schliessen,
                colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte),
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            ) { Text("Fertig") }
        }
    }
}

/** „Gehe zu Datum …“ */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GeheZuDatum(start: LocalDate, gehe: (LocalDate) -> Unit, schliessen: () -> Unit) {
    val zustand = rememberDatePickerState(initialSelectedDateMillis = start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = schliessen,
        confirmButton = {
            TextButton(onClick = {
                zustand.selectedDateMillis?.let { gehe(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                schliessen()
            }) { Text("Gehe hin") }
        },
        dismissButton = { TextButton(onClick = schliessen) { Text("Abbrechen") } },
    ) { DatePicker(state = zustand) }
}
