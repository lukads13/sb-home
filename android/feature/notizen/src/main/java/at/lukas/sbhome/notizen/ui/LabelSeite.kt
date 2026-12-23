package at.lukas.sbhome.notizen.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.notizen.Label
import at.lukas.sbhome.notizen.NotizJson
import at.lukas.sbhome.notizen.NotizLogik
import at.lukas.sbhome.notizen.NotizModul
import at.lukas.sbhome.notizen.SuchLogik

/** Auswahl von unten: welche Labels eine Notiz hat. Gilt sofort. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LabelBlatt(notiz: String, z: NotizZustand, vm: NotizViewModel, schliessen: () -> Unit) {
    // Immer der aktuelle Stand, damit das Häkchen gleich umspringt
    val n = z.stand.notizen.firstOrNull { it.id == notiz } ?: return
    var neu by remember { mutableStateOf(false) }
    if (neu) {
        LabelDialog(null, NotizLogik.partner(z.ansicht.profil), fertig = { name, geteilt -> neu = false; vm.labelAnlegen(name, geteilt, n) }, abbrechen = { neu = false })
    }
    ModalBottomSheet(onDismissRequest = schliessen, containerColor = Farben.Weiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            BlattTitel("Labels")
            LazyColumn(Modifier.weight(1f, fill = false)) {
                items(SuchLogik.sortiert(z.stand.labels), key = { it.id }) { l ->
                    val an = l.id in n.labels
                    Row(
                        Modifier.fillMaxWidth().toggleable(value = an, role = Role.Checkbox) { vm.labelUmschalten(n, l.id) }.heightIn(min = 52.dp).padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Checkbox(checked = an, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = NotizModul.farbe))
                        Text(l.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                        if (l.geteilt) Text("geteilt", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
                    }
                }
            }
            BlattZeile("+ Neues Label") { neu = true }
        }
    }
}

/** Alle Labels: umbenennen, teilen, löschen. */
@Composable
internal fun ColumnScope.LabelSeite(z: NotizZustand, vm: NotizViewModel) {
    val partner = NotizLogik.partner(z.ansicht.profil)
    var neu by remember { mutableStateOf(false) }
    var gewaehlt by remember { mutableStateOf<Label?>(null) }
    var weg by remember { mutableStateOf<Label?>(null) }
    if (neu) LabelDialog(null, partner, fertig = { name, geteilt -> neu = false; vm.labelAnlegen(name, geteilt, null) }, abbrechen = { neu = false })
    gewaehlt?.let { l ->
        LabelDialog(
            l, partner,
            fertig = { name, geteilt -> gewaehlt = null; vm.labelAendern(l.copy(name = name, geteilt = geteilt)) },
            abbrechen = { gewaehlt = null },
            loeschen = { gewaehlt = null; weg = l },
        )
    }
    weg?.let { l -> Frage("„${l.name}“ löschen?", "Nur das Label verschwindet, die Notizen bleiben.", "Löschen", { vm.labelLoeschen(l) }) { weg = null } }

    Kopf("Labels", null, { vm.bereichZeigen(Bereich.Notizen) }, einstellungen = null)
    Box(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (z.stand.labels.isEmpty()) item { Leer("Noch keine Labels. Damit fasst du Notizen zu einem Thema zusammen, auch wenn sie an verschiedenen Orten liegen.") }
            items(SuchLogik.sortiert(z.stand.labels), key = { it.id }) { l ->
                val eigenes = NotizLogik.istEigenes(l, z.ansicht.ich)
                val anzahl = z.stand.notizen.count { l.id in it.labels && it.geloeschtAm == null }
                Column(Modifier.then(if (eigenes) Modifier.clickable(onClickLabel = "Bearbeiten") { gewaehlt = l } else Modifier)) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                        Text(l.name, style = MaterialTheme.typography.bodyLarge, color = Farben.Tinte)
                        Text(
                            listOfNotNull(anzahlText(anzahl), if (!eigenes) "von $partner" else if (l.geteilt) "geteilt mit $partner" else null).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise,
                        )
                    }
                    HorizontalDivider(color = Farben.Linie)
                }
            }
            item {
                TextButton(onClick = { neu = true }, modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
                    Text("+ Neues Label", color = NotizModul.farbe, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

@Composable
private fun LabelDialog(label: Label?, partner: String, fertig: (String, Boolean) -> Unit, abbrechen: () -> Unit, loeschen: (() -> Unit)? = null) {
    var name by remember { mutableStateOf(label?.name.orEmpty()) }
    var geteilt by remember { mutableStateOf(label?.geteilt ?: false) }
    AlertDialog(
        onDismissRequest = abbrechen,
        title = { Text(if (label == null) "Neues Label" else "Label bearbeiten") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(NotizJson.MAX_LABEL) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier.fillMaxWidth().toggleable(value = geteilt, role = Role.Switch) { geteilt = it },
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Mit $partner teilen", style = MaterialTheme.typography.bodyLarge)
                        Text("Nur das Label. Notizen teilst du einzeln.", style = MaterialTheme.typography.bodySmall, color = Farben.TextLeise)
                    }
                    Switch(checked = geteilt, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = NotizModul.farbe))
                }
                if (loeschen != null) TextButton(onClick = loeschen) { Text("Label löschen …") }
            }
        },
        confirmButton = { TextButton(onClick = { fertig(name, geteilt) }, enabled = name.isNotBlank()) { Text("Speichern") } },
        dismissButton = { TextButton(onClick = abbrechen) { Text("Abbrechen") } },
    )
}
