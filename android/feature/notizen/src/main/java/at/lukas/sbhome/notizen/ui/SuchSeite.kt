package at.lukas.sbhome.notizen.ui

import at.lukas.sbhome.core.ui.SuchKopf
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.notizen.Notiz
import at.lukas.sbhome.notizen.NotizLogik
import at.lukas.sbhome.notizen.NotizModul
import at.lukas.sbhome.notizen.SuchLogik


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

    SuchKopf(frage, "In allen Notizen suchen", vm::suchen) { vm.suchen(null) }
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
