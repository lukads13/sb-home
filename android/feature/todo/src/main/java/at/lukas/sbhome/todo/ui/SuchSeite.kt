package at.lukas.sbhome.todo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.todo.Aufgabe
import at.lukas.sbhome.todo.SuchLogik
import java.time.LocalDate

/** Lupe als Strich-Symbol wie in core (dort gibt es noch keine). */
internal val Lupe: ImageVector = ImageVector.Builder("Lupe", 24.dp, 24.dp, 24f, 24f).apply {
    addPath(
        pathData = addPathNodes("M4.5 11a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0-13 0M16 16l4.5 4.5"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
    )
}.build()

/** Knopf im Kopf, der die Suche öffnet. */
@Composable
internal fun SuchKnopf(vm: TodoViewModel) {
    IconButton(onClick = vm::sucheOeffnen) { Icon(Lupe, contentDescription = "In allen Listen suchen", tint = Farben.Weiss) }
}

/** Suche über alle Listen: Titel, Schritte und Beschreibung; Erledigte zuschaltbar. */
@Composable
internal fun ColumnScope.SuchSeite(z: TodoZustand, vm: TodoViewModel) {
    val heute = LocalDate.now()
    val frage = z.ansicht.suchtext
    val gruppen = SuchLogik.suchen(z.stand.aufgaben, z.stand.listen, frage, z.ansicht.sucheMitErledigten)
    var aufgabeLoeschen by remember { mutableStateOf<Aufgabe?>(null) }
    aufgabeLoeschen?.let { a ->
        AlertDialog(
            onDismissRequest = { aufgabeLoeschen = null },
            title = { Text("Aufgabe löschen?") },
            text = { Text("„${a.titel}“ verschwindet aus der Liste.") },
            confirmButton = { TextButton(onClick = { aufgabeLoeschen = null; vm.aufgabeLoeschen(a) }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { aufgabeLoeschen = null }) { Text("Abbrechen") } },
        )
    }

    SuchKopf(frage, vm::suchen, vm::sucheSchliessen)
    Leiste(z, vm)
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (SuchLogik.woerter(frage).isEmpty()) "Tippe, um zu suchen" else SuchLogik.zusammenfassung(gruppen),
            style = MaterialTheme.typography.bodyMedium,
            color = Farben.TextLeise,
            modifier = Modifier.weight(1f),
        )
        FilterChip(
            selected = z.ansicht.sucheMitErledigten,
            onClick = vm::sucheErledigteUmschalten,
            label = { Text("Erledigte zeigen") },
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Farben.Tinte, selectedLabelColor = Farben.Weiss),
        )
    }
    HorizontalDivider(color = Farben.Linie)
    Box(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (SuchLogik.woerter(frage).isNotEmpty() && gruppen.isEmpty()) {
                item { Leer("Nichts gefunden. Die Suche schaut in Titel, Schritte und Beschreibung aller Listen.") }
            }
            gruppen.forEach { g ->
                item(key = "liste-" + g.liste.id) {
                    Text(
                        g.liste.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (g.liste.geteilt) Farben.Leseliste else Farben.Todo,
                        modifier = Modifier.semantics { heading() }.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 2.dp),
                    )
                }
                items(g.treffer, key = { it.aufgabe.id }) { t ->
                    AufgabeZeile(
                        t.aufgabe, heute,
                        oeffnen = { vm.aufgabeOeffnen(t.aufgabe.id) },
                        abhaken = { vm.abhaken(t.aufgabe) },
                        loeschen = { aufgabeLoeschen = t.aufgabe },
                        unter = t.fund,
                    )
                }
            }
        }
    }
    z.ansicht.zuletztErledigt?.let { ErledigtLeiste(it, vm::rueckgaengig, vm::hinweisWeg) }
}

@Composable
private fun SuchKopf(text: String, suchen: (String) -> Unit, schliessen: () -> Unit) {
    val fokus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (text.isEmpty()) fokus.requestFocus() }
    Row(
        Modifier
            .fillMaxWidth()
            .background(Farben.Tinte)
            .statusBarsPadding()
            .heightIn(min = 56.dp)
            .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = schliessen) { Icon(Symbole.Zurueck, contentDescription = "Suche schließen", tint = Farben.Weiss) }
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(Color(0xFF24345A)).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Lupe, contentDescription = null, tint = Farben.TinteGedaempft, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Box(Modifier.weight(1f)) {
                if (text.isEmpty()) Text("In allen Listen suchen", color = Farben.TinteGedaempft, style = MaterialTheme.typography.bodyLarge)
                BasicTextField(
                    value = text,
                    onValueChange = suchen,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Farben.Weiss),
                    cursorBrush = SolidColor(Farben.Weiss),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {}),
                    modifier = Modifier.fillMaxWidth().focusRequester(fokus),
                )
            }
            if (text.isNotEmpty()) {
                TextButton(onClick = { suchen("") }) { Text("Leeren", color = Farben.TinteGedaempft) }
            }
        }
    }
}
