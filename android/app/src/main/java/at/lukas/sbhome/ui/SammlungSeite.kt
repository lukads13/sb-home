package at.lukas.sbhome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.daten.Sammlung
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.SuchTreffer
import kotlinx.coroutines.delay

/** Eine Sammlung: alles, was zu ihrer Frage passt, und darunter Name und Teilen. */
@Composable
fun SammlungSeite(
    s: Sammlung,
    gruppen: List<Fundgruppe>,
    partner: String,
    oeffne: (modul: String, ziel: String) -> Unit,
    herausnehmen: (modul: String, treffer: SuchTreffer) -> Unit,
    umbenennen: (String) -> Unit,
    teilen: (Boolean) -> Unit,
    abnehmen: () -> Unit,
    zurueck: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Farben.Weiss).imePadding()) {
        Kopf(s.name, unter = if (s.fremd) "Von $partner" else if (s.geteilt) "Geteilt mit $partner" else null, zurueck = zurueck)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
            Text(
                if (gruppen.isEmpty()) "Gerade passt nichts zu „${s.frage}“." else "Alles mit „${s.frage}“. Neues kommt von selbst dazu.",
                style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            gruppen.forEach { g -> key(g.modul.id) { Gruppe(g, oeffne) { herausnehmen(g.modul.id, it) } } }
            Ueberschrift("Sammlung")
            Column(Modifier.padding(horizontal = 20.dp)) {
                var name by rememberSaveable(s.id) { mutableStateOf(s.name) }
                val sichern by rememberUpdatedState { name.trim().let { if (it.isNotEmpty() && it != s.name) umbenennen(it) } }
                LaunchedEffect(name) { delay(800); sichern() }
                DisposableEffect(s.id) { onDispose { sichern() } }
                OutlinedTextField(value = name, onValueChange = { name = it.take(100) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (!s.fremd) {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 8.dp).toggleable(s.geteilt, role = Role.Switch, onValueChange = teilen).heightIn(min = 56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Auch für $partner", style = MaterialTheme.typography.titleMedium, color = Farben.Tinte)
                            Text("$partner sieht darin nur, was $partner auch sonst sieht.", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
                        }
                        Switch(checked = s.geteilt, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = Farben.Tinte), modifier = Modifier.padding(start = 12.dp))
                    }
                    OutlinedButton(onClick = abnehmen, modifier = Modifier.padding(top = 12.dp).heightIn(min = 48.dp)) { Text("Von der Pinnwand nehmen", color = Farben.Tinte) }
                }
            }
        }
    }
}

/** „7 Einträge“ für den Zettel an der Pinnwand. */
fun sammlungStand(gruppen: List<Fundgruppe>): String = when (val n = gruppen.sumOf { it.treffer.size }) {
    0 -> "Gerade passt nichts"
    1 -> "1 Eintrag"
    else -> "$n Einträge"
}
