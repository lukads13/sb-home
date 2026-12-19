package at.lukas.sbhome.todo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import at.lukas.sbhome.core.daten.HeimserverZustand
import at.lukas.sbhome.core.daten.Profil
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.HeimserverLeiste
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.todo.Aufgabe
import at.lukas.sbhome.todo.Liste
import at.lukas.sbhome.todo.SortierLogik
import at.lukas.sbhome.todo.Sortierung
import at.lukas.sbhome.todo.TodoLogik
import kotlinx.coroutines.delay
import java.time.LocalDate

/** Das Modul To-do: Anmeldung beim ersten Mal, dann Listenübersicht und Listen. */
@Composable
fun TodoSeite(modifier: Modifier, vm: TodoViewModel, zurueck: () -> Unit) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    val a = z.ansicht
    val offen = a.offeneListe?.let { id -> z.stand.listen.firstOrNull { it.id == id } }
    val aufgabe = a.offeneAufgabe?.let { id -> z.stand.aufgaben.firstOrNull { it.id == id } }
    BackHandler(enabled = a.offeneListe != null) {
        when {
            a.offeneAufgabe != null -> vm.aufgabeOeffnen(null)
            a.offeneListe == Sammel.SUCHE -> vm.sucheSchliessen()
            else -> vm.listeOeffnen(null)
        }
    }
    Column(modifier.fillMaxSize().background(Farben.Weiss).imePadding()) {
        when {
            !a.kontoGeprueft -> Kopf("To-do", null, zurueck)
            !a.angemeldet -> {
                Kopf("To-do", null, zurueck)
                Anmeldung(a, vm)
            }
            aufgabe != null && listeVon(z, aufgabe) != null -> AufgabeSeite(z, aufgabe, listeVon(z, aufgabe)!!, vm)
            a.offeneListe == Sammel.MEIN_TAG -> MeinTagSeite(z, vm)
            a.offeneListe == Sammel.WICHTIG -> WichtigSeite(z, vm)
            a.offeneListe == Sammel.GEPLANT -> GeplantSeite(z, vm)
            a.offeneListe == Sammel.SUCHE -> SuchSeite(z, vm)
            offen != null -> ListeSeite(z, offen, vm)
            else -> Uebersicht(z, vm, zurueck)
        }
    }
}

@Composable
internal fun Leiste(z: TodoZustand, vm: TodoViewModel) {
    HeimserverLeiste(
        laeuft = z.heimserver == HeimserverZustand.Laeuft,
        nichtErreichbar = z.heimserver == HeimserverZustand.NichtErreichbar,
        wartend = z.wartend,
        nochmal = vm::abgleichen,
        farbe = Farben.Todo,
    )
}

@Composable
private fun Anmeldung(a: TodoAnsicht, vm: TodoViewModel) {
    var passwort by remember { mutableStateOf("") }
    a.anmeldeFehler?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = Farben.Tinte, modifier = Modifier.fillMaxWidth().background(Farben.Warnung).padding(horizontal = 20.dp, vertical = 10.dp))
    }
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Mit dem Heimserver verbinden", style = MaterialTheme.typography.titleLarge)
        Text(
            "Deine Listen liegen am Heimserver und als Kopie am Handy, damit sie auch ohne Netz gehen. Gib das Passwort deines Profils einmal ein.",
            style = MaterialTheme.typography.bodyLarge,
            color = Farben.TextLeise,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Profil.entries.forEach { p ->
                FilterChip(selected = a.profil == p, onClick = { vm.profilWaehlen(p) }, label = { Text(p.anzeige) })
            }
        }
        OutlinedTextField(
            value = passwort,
            onValueChange = { passwort = it },
            label = { Text("Passwort") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { vm.anmelden(passwort) }),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { vm.anmelden(passwort) },
            enabled = a.profil != null && passwort.isNotEmpty() && !a.anmeldungLaeuft,
            colors = ButtonDefaults.buttonColors(containerColor = Farben.Todo),
        ) { Text(if (a.anmeldungLaeuft) "Verbinde …" else "Verbinden") }
    }
}

@Composable
private fun Uebersicht(z: TodoZustand, vm: TodoViewModel, zurueck: () -> Unit) {
    var neu by rememberSaveable { mutableStateOf(false) }
    if (neu) NeueListeDialog(partner(z.ansicht.profil), fertig = { name, geteilt -> neu = false; vm.listeAnlegen(name, geteilt) }, abbrechen = { neu = false })
    val u = TodoLogik.uebersicht(z.stand.listen)
    val offenGesamt = z.stand.aufgaben.count { !it.erledigt }
    Kopf("To-do", if (z.stand.listen.isEmpty()) null else if (offenGesamt == 1) "1 offene Aufgabe" else "$offenGesamt offene Aufgaben", zurueck) {
        if (z.stand.aufgaben.isNotEmpty()) SuchKnopf(vm)
    }
    Leiste(z, vm)
    LazyColumn(Modifier.fillMaxSize()) {
        item { SammelZeilen(z, vm) }
        item { Abschnitt("Meine Listen", "nur für dich") }
        if (u.meine.isEmpty()) item { Leer("Noch keine eigene Liste.") }
        items(u.meine, key = { it.id }) { l -> ListenZeile(l, TodoLogik.anzahlOffen(z.stand.aufgaben, l.id)) { vm.listeOeffnen(l.id) } }
        item { Abschnitt("Geteilt", "mit ${partner(z.ansicht.profil)}") }
        if (u.geteilt.isEmpty()) item { Leer("Noch keine geteilte Liste.") }
        items(u.geteilt, key = { it.id }) { l -> ListenZeile(l, TodoLogik.anzahlOffen(z.stand.aufgaben, l.id)) { vm.listeOeffnen(l.id) } }
        item {
            TextButton(onClick = { neu = true }, modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
                Text("+ Neue Liste", color = Farben.Todo, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

internal fun partner(ich: Profil?): String = Profil.entries.firstOrNull { it != ich }?.anzeige ?: "dem Haushalt"

@Composable
private fun Abschnitt(titel: String, hinweis: String) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 6.dp), verticalAlignment = Alignment.Bottom) {
        Text(titel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
        Text(hinweis, style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
    }
}

internal fun listeVon(z: TodoZustand, a: Aufgabe): Liste? = z.stand.listen.firstOrNull { it.id == a.liste }

@Composable
internal fun Leer(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = Farben.TextLeise, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
}

@Composable
private fun ListenZeile(l: Liste, offen: Int, oeffnen: () -> Unit) {
    val farbe = if (l.geteilt) Farben.Leseliste else Farben.Todo
    Row(
        Modifier.fillMaxWidth().clickable(onClickLabel = "Öffnen", onClick = oeffnen).heightIn(min = 56.dp).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).background(farbe.copy(alpha = 0.12f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Icon(Symbole.Haken, contentDescription = null, tint = farbe, modifier = Modifier.size(20.dp))
        }
        Text(l.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 14.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("$offen", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
    }
}

@Composable
private fun NeueListeDialog(partner: String, fertig: (String, Boolean) -> Unit, abbrechen: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var geteilt by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = abbrechen,
        title = { Text("Neue Liste") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Mit $partner teilen", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = geteilt, onCheckedChange = { geteilt = it }, colors = SwitchDefaults.colors(checkedTrackColor = Farben.Todo))
                }
            }
        },
        confirmButton = { TextButton(onClick = { fertig(name, geteilt) }, enabled = name.isNotBlank()) { Text("Anlegen") } },
        dismissButton = { TextButton(onClick = abbrechen) { Text("Abbrechen") } },
    )
}

@Composable
private fun ColumnScope.ListeSeite(z: TodoZustand, l: Liste, vm: TodoViewModel) {
    val heute = LocalDate.now()
    val offen = SortierLogik.offen(z.stand.aufgaben, l.id, z.ansicht.sortierung[l.id] ?: Sortierung.Faelligkeit, z.stand.meinTag, heute)
    val erledigt = TodoLogik.erledigt(z.stand.aufgaben, l.id)
    var menue by remember { mutableStateOf(false) }
    var umbenennen by rememberSaveable { mutableStateOf(false) }
    var loeschen by rememberSaveable { mutableStateOf(false) }
    var zeigeErledigt by rememberSaveable { mutableStateOf(false) }
    var aufgabeLoeschen by remember { mutableStateOf<Aufgabe?>(null) }
    var aktionenFuer by remember { mutableStateOf<Aufgabe?>(null) }
    var verschiebenFuer by remember { mutableStateOf<Aufgabe?>(null) }
    var sortierenOffen by rememberSaveable { mutableStateOf(false) }
    val partner = partner(z.ansicht.profil)
    val darfTeilen = TodoLogik.darfTeilenAendern(l, z.ansicht.ich)
    val sortierung = z.ansicht.sortierung[l.id] ?: Sortierung.Faelligkeit
    val ziele = SortierLogik.ziele(z.stand.listen, l.id)

    if (sortierenOffen) SortierBlatt(sortierung, waehlen = { sortierenOffen = false; vm.sortieren(l.id, it) }, schliessen = { sortierenOffen = false })
    aktionenFuer?.let { a ->
        AufgabeAktionen(
            a,
            verschieben = if (ziele.isEmpty()) null else ({ aktionenFuer = null; verschiebenFuer = a }),
            loeschen = { aktionenFuer = null; aufgabeLoeschen = a },
            schliessen = { aktionenFuer = null },
        )
    }
    verschiebenFuer?.let { a ->
        VerschiebenBlatt(a, ziele, partner, waehlen = { ziel -> verschiebenFuer = null; vm.verschieben(a, ziel) }, schliessen = { verschiebenFuer = null })
    }

    if (umbenennen) NameDialog(l.name, fertig = { umbenennen = false; vm.listeAendern(l.copy(name = it)) }, abbrechen = { umbenennen = false })
    if (loeschen) {
        AlertDialog(
            onDismissRequest = { loeschen = false },
            title = { Text("„${l.name}“ löschen?") },
            text = { Text(if (l.geteilt) "Die Liste und ihre Aufgaben verschwinden auch bei $partner." else "Die Liste und ihre Aufgaben verschwinden.") },
            confirmButton = { TextButton(onClick = { loeschen = false; vm.listeLoeschen(l) }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { loeschen = false }) { Text("Abbrechen") } },
        )
    }
    aufgabeLoeschen?.let { a ->
        AlertDialog(
            onDismissRequest = { aufgabeLoeschen = null },
            title = { Text("Aufgabe löschen?") },
            text = { Text("„${a.titel}“ verschwindet aus der Liste.") },
            confirmButton = { TextButton(onClick = { aufgabeLoeschen = null; vm.aufgabeLoeschen(a) }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { aufgabeLoeschen = null }) { Text("Abbrechen") } },
        )
    }

    Kopf(l.name, if (l.geteilt) "Geteilt mit $partner · ${offen.size} offen" else "Nur für dich · ${offen.size} offen", { vm.listeOeffnen(null) }) {
        SuchKnopf(vm)
        Box {
            TextButton(onClick = { menue = true }) { Text("Liste", color = Farben.Weiss, style = MaterialTheme.typography.labelLarge) }
            DropdownMenu(expanded = menue, onDismissRequest = { menue = false }) {
                DropdownMenuItem(text = { Text("Sortieren …") }, onClick = { menue = false; sortierenOffen = true })
                DropdownMenuItem(text = { Text("Umbenennen") }, onClick = { menue = false; umbenennen = true })
                if (darfTeilen) {
                    DropdownMenuItem(
                        text = { Text(if (l.geteilt) "Nicht mehr teilen" else "Mit $partner teilen") },
                        onClick = { menue = false; vm.listeAendern(l.copy(geteilt = !l.geteilt)) },
                    )
                }
                DropdownMenuItem(text = { Text("Liste löschen") }, onClick = { menue = false; loeschen = true })
            }
        }
    }
    Leiste(z, vm)
    if (offen.size > 1) SortierZeile(sortierung) { sortierenOffen = true }
    Box(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (offen.isEmpty()) item { Leer("Alles erledigt. Neue Aufgaben kommen unten dazu.") }
            items(offen, key = { it.id }) { a ->
                AufgabeZeile(a, heute, { vm.aufgabeOeffnen(a.id) }, { vm.abhaken(a) }, { aktionenFuer = a }, langDruck = "Verschieben oder löschen")
            }
            if (erledigt.isNotEmpty()) {
                item {
                    TextButton(onClick = { zeigeErledigt = !zeigeErledigt }, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                        Text((if (zeigeErledigt) "▾ " else "▸ ") + "Erledigt (${erledigt.size})", color = Farben.TextLeise, style = MaterialTheme.typography.titleSmall)
                    }
                }
                if (zeigeErledigt) items(erledigt, key = { it.id }) { a -> AufgabeZeile(a, heute, { vm.aufgabeOeffnen(a.id) }, { vm.abhaken(a) }, { aufgabeLoeschen = a }) }
            }
        }
    }
    z.ansicht.zuletztErledigt?.let { ErledigtLeiste(it, vm::rueckgaengig, vm::hinweisWeg) }
    z.ansicht.verschoben?.let { VerschobenLeiste(it.text, vm::verschiebenRueckgaengig, vm::verschobenWeg) }
    NeueAufgabe(vm::aufgabeAnlegen)
}

@Composable
private fun NameDialog(start: String, fertig: (String) -> Unit, abbrechen: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(start) }
    AlertDialog(
        onDismissRequest = abbrechen,
        title = { Text("Liste umbenennen") },
        text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { fertig(name) }, enabled = name.isNotBlank()) { Text("Speichern") } },
        dismissButton = { TextButton(onClick = abbrechen) { Text("Abbrechen") } },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AufgabeZeile(
    a: Aufgabe,
    heute: LocalDate,
    oeffnen: () -> Unit,
    abhaken: () -> Unit,
    loeschen: () -> Unit,
    unter: String? = null,
    langDruck: String = "Löschen",
) {
    Row(
        Modifier.fillMaxWidth().combinedClickable(onClick = oeffnen, onClickLabel = "Details", onLongClick = loeschen, onLongClickLabel = langDruck)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = abhaken) {
            Box(
                Modifier.size(26.dp).border(2.dp, Farben.Todo, CircleShape).background(if (a.erledigt) Farben.Todo else Farben.Weiss, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (a.erledigt) Text("✓", color = Farben.Weiss, style = MaterialTheme.typography.labelLarge)
            }
        }
        Column(Modifier.weight(1f).padding(start = 6.dp)) {
            Text(
                a.titel,
                style = MaterialTheme.typography.bodyLarge,
                color = if (a.erledigt) Farben.TextLeise else Farben.Tinte,
                textDecoration = if (a.erledigt) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (unter != null) Text(unter, style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!a.erledigt && a.faellig != null) {
                val ueberfaellig = a.faellig.isBefore(heute)
                Text(
                    TodoLogik.faelligText(a.faellig, heute) + if (a.wiederholung != null) "  ↻" else "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        ueberfaellig -> Farben.Kalender
                        a.faellig == heute -> Farben.Todo
                        else -> Farben.TextLeise
                    },
                )
            }
        }
        if (a.schritte.isNotEmpty()) {
            Text(TodoLogik.schrittStand(a.schritte), style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, modifier = Modifier.padding(end = 8.dp))
        }
        a.zustaendig?.let { Avatar(it) }
        if (a.wichtig) Text("★", color = Farben.Kalender, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
    }
    HorizontalDivider(color = Farben.Linie)
}

@Composable
internal fun ErledigtLeiste(a: Aufgabe, rueckgaengig: () -> Unit, weg: () -> Unit) {
    LaunchedEffect(a) {
        delay(5000)
        weg()
    }
    Row(Modifier.fillMaxWidth().background(Farben.Tinte).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("„${a.titel}“ erledigt", color = Farben.Weiss, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        TextButton(onClick = rueckgaengig) { Text("Rückgängig", color = Farben.TodoHell) }
    }
}

@Composable
private fun NeueAufgabe(anlegen: (String) -> Unit) {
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
            placeholder = { Text("Aufgabe hinzufügen") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { senden() }),
            modifier = Modifier.weight(1f),
        )
        Button(onClick = senden, enabled = text.isNotBlank(), colors = ButtonDefaults.buttonColors(containerColor = Farben.Todo)) { Text("Dazu") }
    }
}
