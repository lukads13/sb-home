package at.lukas.sbhome.todo.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.todo.SammelLogik
import at.lukas.sbhome.todo.TodoLogik
import java.time.LocalDate

/** Ansichten über alle Listen. Sie stehen als besondere Ids in `offeneListe`. */
object Sammel {
    const val MEIN_TAG = "@mein_tag"
    const val WICHTIG = "@wichtig"
    const val GEPLANT = "@geplant"
    const val SUCHE = "@suche"
}

private val MONATE = listOf("Januar", "Februar", "März", "April", "Mai", "Juni", "Juli", "August", "September", "Oktober", "November", "Dezember")
private val TAGE = listOf("Montag", "Dienstag", "Mittwoch", "Donnerstag", "Freitag", "Samstag", "Sonntag")

internal fun datumLang(d: LocalDate) = "${TAGE[d.dayOfWeek.value - 1]}, ${d.dayOfMonth}. ${MONATE[d.monthValue - 1]}"

/** Oben in der Übersicht: Mein Tag, Wichtig, Geplant. */
@Composable
internal fun SammelZeilen(z: TodoZustand, vm: TodoViewModel) {
    val heute = LocalDate.now()
    val meinTag = SammelLogik.meinTag(z.stand.meinTag, z.stand.aufgaben, heute).count { !it.aufgabe.erledigt }
    val wichtig = SammelLogik.wichtig(z.stand.aufgaben, z.stand.listen).size
    val geplant = SammelLogik.geplant(z.stand.aufgaben, heute).sumOf { it.second.size }
    Column(Modifier.padding(top = 8.dp)) {
        SammelZeile("☀", Farben.Todo, "Mein Tag", meinTag) { vm.listeOeffnen(Sammel.MEIN_TAG) }
        SammelZeile("★", Farben.Kalender, "Wichtig", wichtig) { vm.listeOeffnen(Sammel.WICHTIG) }
        SammelZeile("▦", Farben.Fotos, "Geplant", geplant) { vm.listeOeffnen(Sammel.GEPLANT) }
        HorizontalDivider(color = Farben.Linie, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
    }
}

@Composable
private fun SammelZeile(zeichen: String, farbe: Color, name: String, zahl: Int, oeffnen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Öffnen", onClick = oeffnen).heightIn(min = 56.dp).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).background(farbe.copy(alpha = 0.12f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Text(zeichen, color = farbe, style = MaterialTheme.typography.titleMedium)
        }
        Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 14.dp))
        if (zahl > 0) Text("$zahl", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
    }
}

/** Mein Tag: was ich mir für heute vorgenommen habe. Um Mitternacht wieder leer. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColumnScope.MeinTagSeite(z: TodoZustand, vm: TodoViewModel) {
    val heute = LocalDate.now()
    val zeilen = SammelLogik.meinTag(z.stand.meinTag, z.stand.aufgaben, heute)
    val vorschlaege = SammelLogik.vorschlaege(z.stand.meinTag, z.stand.aufgaben, heute, z.ansicht.profil?.anzeige)
    var zeigeVorschlaege by rememberSaveable { mutableStateOf(false) }
    val listenName = z.stand.listen.associate { it.id to it.name }
    val zielListe = TodoLogik.uebersicht(z.stand.listen).meine.firstOrNull()

    Kopf("Mein Tag", datumLang(heute), { vm.listeOeffnen(null) }) {
        TextButton(onClick = { zeigeVorschlaege = true }) {
            Text(
                if (vorschlaege.isEmpty()) "Vorschläge" else "Vorschläge (${vorschlaege.size})",
                color = Farben.Todo,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
    Leiste(z, vm)
    Text(
        "Um Mitternacht wird Mein Tag leer. Was offen bleibt, findest du morgen unter Vorschläge.",
        style = MaterialTheme.typography.bodyMedium,
        color = Farben.TextLeise,
        modifier = Modifier.fillMaxWidth().background(Farben.Nebel).padding(horizontal = 20.dp, vertical = 10.dp),
    )
    Box(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (zeilen.isEmpty()) {
                item { Leer(if (vorschlaege.isEmpty()) "Noch nichts für heute." else "Noch nichts für heute. Hol dir Aufgaben aus den Vorschlägen.") }
            }
            items(zeilen, key = { it.eintrag.id }) { zeile ->
                AufgabeZeile(
                    zeile.aufgabe, heute,
                    oeffnen = { vm.aufgabeOeffnen(zeile.aufgabe.id) },
                    abhaken = { vm.abhaken(zeile.aufgabe) },
                    loeschen = { vm.ausMeinTag(zeile.eintrag.id) },
                    unter = listenName[zeile.aufgabe.liste],
                    langDruck = "Aus Mein Tag entfernen",
                )
            }
        }
    }
    z.ansicht.zuletztErledigt?.let { ErledigtLeiste(it, vm::rueckgaengig, vm::hinweisWeg) }
    if (zielListe != null) NeueFuerHeute(zielListe.name, vm::aufgabeFuerHeute)

    if (zeigeVorschlaege) {
        ModalBottomSheet(onDismissRequest = { zeigeVorschlaege = false }, containerColor = Farben.Weiss) {
            Vorschlaege(vorschlaege, listenName, heute, vm) { zeigeVorschlaege = false }
        }
    }
}

@Composable
private fun Vorschlaege(
    vorschlaege: List<SammelLogik.Vorschlag>,
    listenName: Map<String, String>,
    heute: LocalDate,
    vm: TodoViewModel,
    fertig: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Vorschläge", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            TextButton(onClick = fertig) { Text("Fertig", color = Farben.Todo) }
        }
        if (vorschlaege.isEmpty()) Leer("Gerade keine Vorschläge. Überfälliges, heute Fälliges und dir Zugewiesenes erscheint hier.")
        LazyColumn {
            SammelLogik.Grund.entries.forEach { grund ->
                val teil = vorschlaege.filter { it.grund == grund }
                if (teil.isNotEmpty()) {
                    item(key = grund.name) {
                        Text(grund.titel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Farben.TextLeise,
                            modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 4.dp))
                    }
                    items(teil, key = { it.aufgabe.id }) { v ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(v.aufgabe.titel, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                val info = when (grund) {
                                    SammelLogik.Grund.Ueberfaellig -> v.aufgabe.faellig?.let { TodoLogik.faelligText(it, heute) }
                                    SammelLogik.Grund.HeuteFaellig -> "heute fällig"
                                    SammelLogik.Grund.Zugewiesen -> "dir zugewiesen"
                                    SammelLogik.Grund.VonGestern -> "gestern in Mein Tag, noch offen"
                                }
                                Text(
                                    listOfNotNull(listenName[v.aufgabe.liste], info).joinToString(" · "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (grund == SammelLogik.Grund.Ueberfaellig) Farben.Kalender else Farben.TextLeise,
                                )
                            }
                            IconButton(onClick = { vm.zuMeinTag(v.aufgabe.id) }) {
                                Box(Modifier.size(40.dp).background(Farben.Nebel, CircleShape), contentAlignment = Alignment.Center) {
                                    Text("+", color = Farben.Todo, style = MaterialTheme.typography.titleLarge)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NeueFuerHeute(listenName: String, anlegen: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val senden = {
        anlegen(text)
        text = ""
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            placeholder = { Text("Für heute (landet in „$listenName“)", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { senden() }),
            modifier = Modifier.weight(1f),
        )
        Button(onClick = senden, enabled = text.isNotBlank(), colors = ButtonDefaults.buttonColors(containerColor = Farben.TodoHell, contentColor = Farben.Tinte)) { Text("Dazu") }
    }
}

/** Alle offenen Aufgaben mit Stern, aus allen Listen. */
@Composable
internal fun ColumnScope.WichtigSeite(z: TodoZustand, vm: TodoViewModel) {
    val heute = LocalDate.now()
    val aufgaben = SammelLogik.wichtig(z.stand.aufgaben, z.stand.listen)
    val listenName = z.stand.listen.associate { it.id to it.name }
    Kopf("Wichtig", "Alle Aufgaben mit Stern, aus allen Listen", { vm.listeOeffnen(null) })
    Leiste(z, vm)
    Box(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (aufgaben.isEmpty()) item { Leer("Keine wichtigen Aufgaben. Setz in einer Aufgabe den Stern.") }
            items(aufgaben, key = { it.id }) { a ->
                AufgabeZeile(a, heute, { vm.aufgabeOeffnen(a.id) }, { vm.abhaken(a) }, { vm.zuMeinTag(a.id) },
                    unter = listenName[a.liste], langDruck = "Zu Mein Tag hinzufügen")
            }
        }
    }
    z.ansicht.zuletztErledigt?.let { ErledigtLeiste(it, vm::rueckgaengig, vm::hinweisWeg) }
}

/** Alle offenen Aufgaben mit Datum, nach Überfällig, Heute, Morgen und Später. */
@Composable
internal fun ColumnScope.GeplantSeite(z: TodoZustand, vm: TodoViewModel) {
    val heute = LocalDate.now()
    val gruppen = SammelLogik.geplant(z.stand.aufgaben, heute)
    val listenName = z.stand.listen.associate { it.id to it.name }
    Kopf("Geplant", "Alle Aufgaben mit Datum, aus allen Listen", { vm.listeOeffnen(null) })
    Leiste(z, vm)
    Box(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (gruppen.isEmpty()) item { Leer("Keine Aufgaben mit Datum.") }
            gruppen.forEach { (zeitraum, aufgaben) ->
                item(key = zeitraum.name) {
                    Text(
                        "${zeitraum.titel}  ${aufgaben.size}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = when (zeitraum) {
                            SammelLogik.Zeitraum.Ueberfaellig -> Farben.Kalender
                            SammelLogik.Zeitraum.Heute -> Farben.Todo
                            else -> Farben.Tinte
                        },
                        modifier = Modifier.padding(start = 20.dp, top = 18.dp, bottom = 4.dp),
                    )
                }
                items(aufgaben, key = { it.id }) { a ->
                    AufgabeZeile(a, heute, { vm.aufgabeOeffnen(a.id) }, { vm.abhaken(a) }, { vm.zuMeinTag(a.id) },
                        unter = listenName[a.liste], langDruck = "Zu Mein Tag hinzufügen")
                }
            }
        }
    }
    z.ansicht.zuletztErledigt?.let { ErledigtLeiste(it, vm::rueckgaengig, vm::hinweisWeg) }
}
