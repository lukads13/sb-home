package at.lukas.sbhome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.daten.Sammlung
import at.lukas.sbhome.core.daten.SammlungLogik
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.SuchKopf
import at.lukas.sbhome.core.ui.SuchTreffer
import at.lukas.sbhome.core.ui.Symbole
import kotlinx.coroutines.delay

/** Die Treffer eines Moduls. */
data class Fundgruppe(val modul: SbModul, val treffer: List<SuchTreffer>)

/** Fragt alle Module; ohne Frage gibt es nichts. Module ohne Treffer fehlen. */
@Composable
fun ueberallSuchen(module: List<SbModul>, frage: String, ohne: Collection<String> = emptyList()): List<Fundgruppe> {
    if (frage.isBlank()) return emptyList()
    return module.map { m -> key(m.id) { Fundgruppe(m, m.suchen(frage).filter { SammlungLogik.schluessel(m.id, it.eintrag) !in ohne }) } }
        .filter { it.treffer.isNotEmpty() }
}

/** Die gemeinsame Suche hinter der Lupe: alle Module auf einmal. */
@Composable
fun SuchSeite(
    /** In der Reihenfolge der Ergebnisse. */
    module: List<SbModul>,
    text: String,
    schreiben: (String) -> Unit,
    sammlungen: List<Sammlung>,
    aufhaengen: (String) -> Unit,
    sammlungOeffnen: (Sammlung) -> Unit,
    oeffne: (modul: String, ziel: String) -> Unit,
    genauer: (SbModul) -> Unit,
    zurueck: () -> Unit,
) {
    // Kurz warten, damit nicht jeder Buchstabe alles durchsucht.
    var frage by remember { mutableStateOf(text.trim()) }
    LaunchedEffect(text) {
        if (text.trim() != frage) delay(200)
        frage = text.trim()
    }
    val gruppen = ueberallSuchen(module, frage)
    Column(Modifier.fillMaxSize().background(Farben.Blatt).imePadding()) {
        SuchKopf(text, "In allen Modulen", schreiben, zurueck)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
            val anzahl = gruppen.sumOf { it.treffer.size }
            when {
                frage.isEmpty() -> Hinweis("Sucht in ${aufzaehlen(module.filter { it.hatSuche || it.id == "kalender" }.map { it.titel })} gleichzeitig.")
                anzahl == 0 -> Hinweis("Nichts gefunden. Versuch ein kürzeres Wort.")
                anzahl > 1 && frage.length > 1 -> {
                    val da = SammlungLogik.vorhanden(sammlungen, frage)
                    OutlinedButton(
                        onClick = { if (da != null) sammlungOeffnen(da) else aufhaengen(frage) },
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).heightIn(min = 48.dp),
                    ) {
                        Icon(Symbole.Pin, contentDescription = null, tint = Farben.Tinte, modifier = Modifier.size(18.dp))
                        Text(if (da != null) "Sammlung „${da.name}“ öffnen" else "Als Sammlung an die Pinnwand", color = Farben.Tinte, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
            gruppen.forEach { g -> key(g.modul.id, frage) { Gruppe(g, oeffne = oeffne) } }
            val mehr = module.filter { it.hatSuche }
            if (frage.isNotEmpty() && mehr.isNotEmpty()) {
                Ueberschrift("Genauer suchen")
                Text("Auch in Erledigtem und im Archiv", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, modifier = Modifier.padding(horizontal = 20.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    mehr.forEach { m ->
                        Button(onClick = { genauer(m) }, colors = ButtonDefaults.buttonColors(containerColor = m.flaeche, contentColor = Farben.AufFarbe), modifier = Modifier.heightIn(min = 48.dp)) { Text(m.titel) }
                    }
                }
            }
        }
    }
}

private fun aufzaehlen(namen: List<String>): String = if (namen.size < 2) namen.joinToString() else namen.dropLast(1).joinToString(", ") + " und " + namen.last()

@Composable
private fun Hinweis(text: String) =
    Text(text, style = MaterialTheme.typography.bodyLarge, color = Farben.TextLeise, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))

@Composable
internal fun Ueberschrift(text: String) =
    Text(text, style = MaterialTheme.typography.titleLarge, color = Farben.Tinte, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 2.dp).semantics { heading() })

private const val AM_ANFANG = 5

/** Ein Modul mit seinen Treffern, zuerst fünf. Mit [weg] steht neben jedem ein Kreuz. */
@Composable
internal fun Gruppe(g: Fundgruppe, oeffne: (String, String) -> Unit, weg: ((SuchTreffer) -> Unit)? = null) {
    var alle by rememberSaveable { mutableStateOf(false) }
    Ueberschrift(g.modul.titel)
    (if (alle) g.treffer else g.treffer.take(AM_ANFANG)).forEach { t ->
        key(t.eintrag) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).clickable(onClickLabel = "Öffnen") { oeffne(g.modul.id, t.ziel) }.heightIn(min = 56.dp).padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(g.modul.flaeche), contentAlignment = Alignment.Center) {
                        Icon(g.modul.symbol, contentDescription = null, tint = Farben.AufFarbe, modifier = Modifier.size(18.dp))
                    }
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(t.titel, style = MaterialTheme.typography.titleMedium, color = Farben.Tinte, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val unter = listOfNotNull(t.text.takeIf { it.isNotBlank() }, "geteilt".takeIf { t.geteilt }).joinToString(", ")
                        if (unter.isNotEmpty()) Text(unter, style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (weg != null) {
                    Box(Modifier.padding(end = 8.dp).size(48.dp).clip(CircleShape).clickable(onClickLabel = "${t.titel} aus der Sammlung nehmen") { weg(t) }, contentAlignment = Alignment.Center) {
                        Icon(Symbole.Kreuz, contentDescription = "${t.titel} aus der Sammlung nehmen", tint = Farben.TextLeise, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
    if (!alle && g.treffer.size > AM_ANFANG) {
        TextButton(onClick = { alle = true }, modifier = Modifier.padding(horizontal = 8.dp)) { Text("Alle ${g.treffer.size} zeigen", color = Farben.Tinte) }
    }
}
