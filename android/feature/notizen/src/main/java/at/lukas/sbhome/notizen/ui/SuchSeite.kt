package at.lukas.sbhome.notizen.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import at.lukas.sbhome.notizen.Notiz
import at.lukas.sbhome.notizen.NotizLogik
import at.lukas.sbhome.notizen.NotizModul
import at.lukas.sbhome.notizen.SuchLogik

/** Lupe als Strich-Symbol wie in core (dort gibt es noch keine). */
internal val Lupe: ImageVector = ImageVector.Builder("Lupe", 24.dp, 24.dp, 24f, 24f).apply {
    addPath(
        pathData = addPathNodes("M4.5 11a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0-13 0M16 16l4.5 4.5"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
    )
}.build()

/** Suche über alle Notizen, auch Archiv und Nachschlagen. */
@Composable
internal fun ColumnScope.SuchSeite(z: NotizZustand, frage: String, vm: NotizViewModel) {
    val jetzt = jetzt()
    val e = remember(z.stand, frage, jetzt) { SuchLogik.suchen(z.stand.notizen, z.stand.labels, frage, jetzt) }
    var aktionenFuer by remember { mutableStateOf<Notiz?>(null) }
    aktionenFuer?.let { NotizAktionen(it, z, vm) { aktionenFuer = null } }

    fun LazyListScope.treffer(titel: String, liste: List<SuchLogik.Treffer>) {
        if (liste.isEmpty()) return
        item(key = titel) {
            Text(
                "$titel (${liste.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = NotizModul.farbe,
                modifier = Modifier.semantics { heading() }.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 2.dp),
            )
        }
        items(liste, key = { it.notiz.id }) { t ->
            NotizZeile(
                t.notiz, jetzt, unter = NotizLogik.teilText(t.notiz, z.ansicht.ich, z.ansicht.profil),
                oeffnen = { vm.oeffnen(t.notiz.id) }, lang = { aktionenFuer = t.notiz }, labels = z.stand.labels, fund = t.fund,
            )
        }
    }

    SuchKopf(frage, vm::suchen) { vm.suchen(null) }
    Box(Modifier.weight(1f).imePadding()) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (SuchLogik.woerter(frage).isEmpty()) item { Leer("Sucht in Titel, Text, Quelle und Labels, auch im Archiv.") }
            else if (e.anzahl == 0) item { Leer("Nichts gefunden.") }
            treffer("Notizen", e.aktuell)
            treffer("Archiv", e.archiv)
        }
    }
    HinweisLeiste(z, vm)
}

@Composable
private fun SuchKopf(text: String, suchen: (String) -> Unit, schliessen: () -> Unit) {
    val fokus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (text.isEmpty()) fokus.requestFocus() }
    Row(
        Modifier.fillMaxWidth().background(Farben.Tinte).statusBarsPadding().heightIn(min = 56.dp)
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
                if (text.isEmpty()) Text("In allen Notizen suchen", color = Farben.TinteGedaempft, style = MaterialTheme.typography.bodyLarge)
                BasicTextField(
                    value = text,
                    onValueChange = suchen,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Farben.Weiss),
                    cursorBrush = SolidColor(Farben.Weiss),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth().focusRequester(fokus),
                )
            }
            if (text.isNotEmpty()) TextButton(onClick = { suchen("") }) { Text("Leeren", color = Farben.TinteGedaempft) }
        }
    }
}
