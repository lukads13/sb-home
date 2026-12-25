package at.lukas.sbhome.todo.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.NeuKnopf
import at.lukas.sbhome.core.ui.Wahl
import at.lukas.sbhome.todo.Liste
import at.lukas.sbhome.todo.SammelLogik
import at.lukas.sbhome.todo.TodoLogik
import at.lukas.sbhome.todo.Wann

/** „Neu“ in To-do: legt eine Aufgabe an, vorgeschlagen für die Ansicht, aus der man kommt. */
@Composable
internal fun BoxScope.NeueAufgabeKnopf(z: TodoZustand, vm: TodoViewModel, wann: Wann = Wann.Offen) {
    val vorschlag = SammelLogik.vorgeschlageneListe(z.stand.listen, z.ansicht.offeneListe) ?: return
    var offen by rememberSaveable { mutableStateOf(false) }
    NeuKnopf("Neue Aufgabe", Farben.TodoHell) { offen = true }
    if (offen) NeueAufgabeBlatt(z.stand.listen, vorschlag, wann, vm::aufgabeAnlegen) { offen = false }
}

/** Titel tippen, der Rest ist vorgeschlagen. Das Blatt bleibt für die nächste Aufgabe offen, etwa beim Einkauf. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NeueAufgabeBlatt(listen: List<Liste>, vorschlag: Liste, start: Wann, anlegen: (String, String, Wann) -> Unit, schliessen: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var liste by rememberSaveable { mutableStateOf(vorschlag.id) }
    var wann by rememberSaveable { mutableStateOf(start) }
    var zuletzt by rememberSaveable { mutableStateOf<String?>(null) }
    val fokus = remember { FocusRequester() }
    LaunchedEffect(Unit) { fokus.requestFocus() }
    val dazu = {
        if (text.isNotBlank()) {
            anlegen(text, liste, wann)
            zuletzt = text.trim()
            text = ""
        }
    }
    ModalBottomSheet(onDismissRequest = schliessen, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Farben.Weiss) {
        Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Neue Aufgabe") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (text.isBlank()) schliessen() else dazu() }),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).focusRequester(fokus),
            )
            Auswahl { Wann.entries.forEach { w -> Wahl(w.text, w == wann, Farben.TodoHell) { wann = w } } }
            val u = TodoLogik.uebersicht(listen)
            Auswahl { (listOf(vorschlag) + (u.meine + u.geteilt).filter { it.id != vorschlag.id }).forEach { l -> Wahl(l.name, l.id == liste, Farben.TodoHell) { liste = l.id } } }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(zuletzt?.let { "„$it“ ist dabei." }.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, maxLines = 1, modifier = Modifier.weight(1f).padding(end = 12.dp))
                Button(
                    onClick = { if (text.isBlank()) schliessen() else dazu() },
                    colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte, contentColor = Farben.Weiss),
                ) { Text(if (text.isBlank()) "Fertig" else "Dazu") }
            }
        }
    }
}

@Composable
private fun Auswahl(inhalt: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { inhalt() }
}
