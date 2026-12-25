package at.lukas.sbhome.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.todo.Aufgabe
import at.lukas.sbhome.todo.Liste
import at.lukas.sbhome.todo.Sortierung
import kotlinx.coroutines.delay

/** Zeile unter dem Kopf einer Liste: zeigt die Sortierung, Antippen öffnet die Auswahl. */
@Composable
internal fun SortierZeile(art: Sortierung, oeffnen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Sortierung ändern", onClick = oeffnen).background(Farben.Nebel)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Sortiert: ", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
        Text(art.text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = Farben.Tinte, modifier = Modifier.weight(1f))
        Icon(Symbole.Runter, contentDescription = null, tint = Farben.TextLeise, modifier = Modifier.size(18.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SortierBlatt(art: Sortierung, waehlen: (Sortierung) -> Unit, schliessen: () -> Unit) {
    ModalBottomSheet(onDismissRequest = schliessen, containerColor = Farben.Blatt) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            BlattTitel("Sortieren nach")
            Sortierung.entries.forEach { s ->
                Row(
                    Modifier.fillMaxWidth().selectable(selected = s == art, role = Role.RadioButton, onClick = { waehlen(s) })
                        .heightIn(min = 56.dp).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = s == art, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = Farben.Todo))
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(s.text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(s.erklaerung, style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
                    }
                }
            }
            Text(
                "Die Sortierung gilt pro Liste und wird am Handy gemerkt.",
                style = MaterialTheme.typography.bodyMedium,
                color = Farben.TextLeise,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
    }
}

/** Lange drücken auf eine Aufgabe: Verschieben oder Löschen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AufgabeAktionen(a: Aufgabe, verschieben: (() -> Unit)?, loeschen: () -> Unit, schliessen: () -> Unit) {
    ModalBottomSheet(onDismissRequest = schliessen, containerColor = Farben.Blatt) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(
                a.titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            if (verschieben != null) BlattZeile("In andere Liste verschieben …", verschieben)
            BlattZeile("Löschen", loeschen)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VerschiebenBlatt(a: Aufgabe, ziele: List<Liste>, partner: String, waehlen: (Liste) -> Unit, schliessen: () -> Unit) {
    ModalBottomSheet(onDismissRequest = schliessen, containerColor = Farben.Blatt) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            BlattTitel("Verschieben nach")
            Text("„${a.titel}“", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp))
            LazyColumn {
                items(ziele, key = { it.id }) { l ->
                    val farbe = if (l.geteilt) Farben.Leseliste else Farben.Todo
                    Row(
                        Modifier.fillMaxWidth().clickable(onClickLabel = "Hierher verschieben") { waehlen(l) }.heightIn(min = 52.dp).padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(Modifier.size(32.dp).background(farbe.copy(alpha = 0.12f), RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                            Icon(Symbole.Haken, contentDescription = null, tint = farbe, modifier = Modifier.size(18.dp))
                        }
                        Text(l.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (l.geteilt) "mit $partner" else "nur für dich", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
                    }
                }
            }
            Text(
                "Kommt die Aufgabe in eine geteilte Liste, sieht $partner sie auch. „Zuständig“ fällt weg, wenn sie in eine eigene Liste geht.",
                style = MaterialTheme.typography.bodyMedium,
                color = Farben.TextLeise,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
internal fun VerschobenLeiste(text: String, rueckgaengig: () -> Unit, weg: () -> Unit) {
    LaunchedEffect(text) {
        delay(5000)
        weg()
    }
    Row(Modifier.fillMaxWidth().background(Farben.Leiste).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Farben.AufDunkel, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        TextButton(onClick = rueckgaengig) { Text("Rückgängig", color = Farben.TodoHell) }
    }
}

@Composable
private fun BlattTitel(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp))
}

@Composable
private fun BlattZeile(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 20.dp, vertical = 14.dp),
    )
}
