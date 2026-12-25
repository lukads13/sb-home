package at.lukas.sbhome.todo.ui

import at.lukas.sbhome.todo.TodoModul
import at.lukas.sbhome.core.ui.pinnwandEintrag
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.daten.Profil
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.todo.Aufgabe
import at.lukas.sbhome.todo.Liste
import at.lukas.sbhome.todo.SammelLogik
import at.lukas.sbhome.todo.TodoLogik
import at.lukas.sbhome.todo.WiederholLogik
import at.lukas.sbhome.todo.Wiederholung
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Detailseite einer Aufgabe: Titel, Schritte, Fällig, Zuständig, Beschreibung. */
@Composable
internal fun ColumnScope.AufgabeSeite(z: TodoZustand, a: Aufgabe, l: Liste, vm: TodoViewModel) {
    val heute = LocalDate.now()
    var loeschen by rememberSaveable { mutableStateOf(false) }
    var wiederholen by rememberSaveable(a.id) { mutableStateOf(false) }
    val aendern: ((Aufgabe) -> Aufgabe) -> Unit = { vm.aufgabeAendern(a.id, it) }

    if (wiederholen) {
        WiederholenSeite(
            a,
            speichern = { w ->
                aendern {
                    it.copy(
                        wiederholung = w?.json(),
                        faellig = if (w != null && it.faellig == null) WiederholLogik.startTermin(w, heute) else it.faellig,
                    )
                }
            },
            zurueck = { wiederholen = false },
        )
        return
    }

    if (loeschen) {
        AlertDialog(
            onDismissRequest = { loeschen = false },
            title = { Text("Aufgabe löschen?") },
            text = { Text("„${a.titel}“ verschwindet aus der Liste.") },
            confirmButton = { TextButton(onClick = { loeschen = false; vm.aufgabeLoeschen(a) }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { loeschen = false }) { Text("Abbrechen") } },
        )
    }

    Kopf(l.name, null, { vm.aufgabeOeffnen(null) }, menue = listOf(pinnwandEintrag(TodoModul.id, a.id))) {
        IconButton(onClick = { aendern { it.copy(wichtig = !it.wichtig) } }) {
            Text(
                if (a.wichtig) "★" else "☆",
                color = Farben.Kalender,
                style = MaterialTheme.typography.headlineSmall,
            )
        }
    }
    Leiste(z, vm)
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
        TitelZeile(a, vm)
        Trenner()
        Schritte(a, aendern)
        Trenner()
        val meinTag = SammelLogik.eintragHeute(z.stand.meinTag, a.id, heute)
        Eigenschaft(
            titel = if (meinTag != null) "In Mein Tag" else "Zu Mein Tag hinzufügen",
            wert = if (meinTag != null) "Steht heute auf „Heute“. Antippen zum Entfernen." else "Erscheint dann auf „Heute“",
            wertFarbe = if (meinTag != null) Farben.Todo else Farben.TextLeise,
            onClick = { if (meinTag != null) vm.ausMeinTag(meinTag.id) else vm.zuMeinTag(a.id) },
            links = { Text("☀", style = MaterialTheme.typography.titleLarge, color = Farben.Todo) },
        )
        Faellig(a, heute, aendern)
        Eigenschaft(
            titel = "Wiederholen",
            wert = Wiederholung.aus(a.wiederholung)?.let { WiederholLogik.text(it) } ?: "Nicht wiederholen",
            onClick = { wiederholen = true },
            links = { Text("↻", style = MaterialTheme.typography.titleLarge, color = Farben.Tinte) },
        )
        Erinnern(a, l, partner(z.ansicht.profil), setzen = { t -> aendern { it.copy(erinnerung = t) } }) { wert, hinweis, an, oeffnen ->
            Eigenschaft(
                titel = "Erinnern",
                wert = if (hinweis.isEmpty()) wert else "$wert\n$hinweis",
                wertFarbe = if (an) Farben.Todo else Farben.TextLeise,
                onClick = oeffnen,
                links = { Text("⏰", style = MaterialTheme.typography.titleMedium, color = Farben.Tinte) },
            )
        }
        if (l.geteilt || a.zustaendig != null) Zustaendig(a, aendern)
        Trenner()
        Beschreibung(a, vm)
        TodoLogik.erstelltText(a.erstelltAm, ZoneId.systemDefault(), heute)?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, modifier = Modifier.padding(horizontal = 20.dp))
        }
        TextButton(onClick = { loeschen = true }, modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
            Text("Aufgabe löschen", color = Farben.Kalender, style = MaterialTheme.typography.titleSmall)
        }
    }
}

@Composable
private fun Trenner() = Spacer(Modifier.fillMaxWidth().height(8.dp).background(Farben.Nebel))

/**
 * Text, der verzögert gespeichert wird: nach einer kurzen Tipp-Pause und spätestens beim Verlassen.
 * Kommt vom anderen Handy ein neuer Stand, während hier nichts getippt wird, zeigt das Feld ihn an.
 */
@Composable
private fun gespeicherterText(id: String, gespeichert: String, speichern: (String) -> Unit): Pair<String, (String) -> Unit> {
    var text by rememberSaveable(id) { mutableStateOf(gespeichert) }
    var zuletzt by rememberSaveable(id) { mutableStateOf(gespeichert) }
    LaunchedEffect(gespeichert) {
        if (gespeichert != zuletzt && text == zuletzt) {
            text = gespeichert
            zuletzt = gespeichert
        }
    }
    val aktuell by rememberUpdatedState(text)
    val speichernAktuell by rememberUpdatedState(speichern)
    LaunchedEffect(text) {
        delay(700)
        if (text != zuletzt) {
            speichernAktuell(text)
            zuletzt = text
        }
    }
    DisposableEffect(id) {
        onDispose { if (aktuell != zuletzt) speichernAktuell(aktuell) }
    }
    return text to { neu: String -> text = neu }
}

@Composable
private fun TitelZeile(a: Aufgabe, vm: TodoViewModel) {
    val (titel, setzen) = gespeicherterText(a.id, a.titel) { t -> if (t.isNotBlank()) vm.aufgabeAendern(a.id) { it.copy(titel = t.trim()) } }
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { vm.abhaken(a) }) {
            Kreis(a.erledigt, 28)
        }
        OutlinedTextField(
            value = titel,
            onValueChange = setzen,
            textStyle = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                textDecoration = if (a.erledigt) TextDecoration.LineThrough else null,
            ),
            isError = titel.isBlank(),
            supportingText = if (titel.isBlank()) ({ Text("Ohne Titel wird nicht gespeichert") }) else null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun Kreis(erledigt: Boolean, groesse: Int, farbe: Color = Farben.Todo) {
    Box(
        Modifier.size(groesse.dp).border(2.dp, farbe, CircleShape).background(if (erledigt) Farben.TodoHell else Farben.Blatt, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (erledigt) Text("✓", color = Farben.AufFarbe, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun Schritte(a: Aufgabe, aendern: ((Aufgabe) -> Aufgabe) -> Unit) {
    var neu by rememberSaveable(a.id) { mutableStateOf("") }
    val dazu = {
        val text = neu
        aendern { TodoLogik.schrittDazu(it, text) }
        neu = ""
    }
    Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 6.dp)) {
        val stand = TodoLogik.schrittStand(a.schritte)
        Text(if (stand.isEmpty()) "Schritte" else "Schritte · $stand", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        a.schritte.forEachIndexed { i, s ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClickLabel = if (s.erledigt) "Wieder öffnen" else "Abhaken") {
                    aendern { TodoLogik.schrittUmschalten(it, i) }
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Kreis(s.erledigt, 22)
                Text(
                    s.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (s.erledigt) Farben.TextLeise else Farben.Tinte,
                    textDecoration = if (s.erledigt) TextDecoration.LineThrough else null,
                    modifier = Modifier.weight(1f).padding(start = 12.dp),
                )
                TextButton(onClick = { aendern { TodoLogik.schrittWeg(it, i) } }) { Text("Entfernen", color = Farben.TextLeise) }
            }
        }
        OutlinedTextField(
            value = neu,
            onValueChange = { neu = it },
            placeholder = { Text("Schritt hinzufügen") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { dazu() }),
            trailingIcon = if (neu.isNotBlank()) ({ TextButton(onClick = dazu) { Text("Dazu", color = Farben.Todo) } }) else null,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, end = 8.dp),
        )
    }
}

@Composable
private fun Eigenschaft(titel: String, wert: String, wertFarbe: Color = Farben.TextLeise, onClick: () -> Unit, links: @Composable () -> Unit, rechts: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 60.dp).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) { links() }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(titel, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(wert, style = MaterialTheme.typography.bodyMedium, color = wertFarbe)
        }
        rechts()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Faellig(a: Aufgabe, heute: LocalDate, aendern: ((Aufgabe) -> Aufgabe) -> Unit) {
    var menue by remember { mutableStateOf(false) }
    var kalender by rememberSaveable { mutableStateOf(false) }
    val farbe = when {
        a.faellig == null -> Farben.TextLeise
        a.faellig.isBefore(heute) -> Farben.Kalender
        a.faellig == heute -> Farben.Todo
        else -> Farben.TextLeise
    }
    Box {
        Eigenschaft(
            titel = "Fällig",
            wert = a.faellig?.let { TodoLogik.faelligLang(it, heute) } ?: "Kein Datum",
            wertFarbe = farbe,
            onClick = { menue = true },
            links = { Icon(Symbole.Kalender, contentDescription = null, tint = Farben.Fotos, modifier = Modifier.size(22.dp)) },
        )
        DropdownMenu(expanded = menue, onDismissRequest = { menue = false }) {
            TodoLogik.schnellwahl(heute).forEach { w ->
                DropdownMenuItem(
                    text = { Text("${w.text} (${TodoLogik.datumKurz(w.datum)})") },
                    onClick = { menue = false; aendern { it.copy(faellig = w.datum) } },
                )
            }
            DropdownMenuItem(text = { Text("Datum wählen …") }, onClick = { menue = false; kalender = true })
            if (a.faellig != null) DropdownMenuItem(text = { Text("Datum entfernen") }, onClick = { menue = false; aendern { it.copy(faellig = null) } })
        }
    }
    if (kalender) {
        val start = (a.faellig ?: heute).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val zustand = rememberDatePickerState(initialSelectedDateMillis = start)
        DatePickerDialog(
            onDismissRequest = { kalender = false },
            confirmButton = {
                TextButton(onClick = {
                    kalender = false
                    zustand.selectedDateMillis?.let { ms ->
                        val d = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()
                        aendern { it.copy(faellig = d) }
                    }
                }) { Text("Übernehmen") }
            },
            dismissButton = { TextButton(onClick = { kalender = false }) { Text("Abbrechen") } },
        ) { DatePicker(state = zustand) }
    }
}

@Composable
private fun Zustaendig(a: Aufgabe, aendern: ((Aufgabe) -> Aufgabe) -> Unit) {
    var menue by remember { mutableStateOf(false) }
    Box {
        Eigenschaft(
            titel = "Zuständig",
            wert = a.zustaendig ?: "Niemand",
            onClick = { menue = true },
            links = { Avatar(a.zustaendig) },
        )
        DropdownMenu(expanded = menue, onDismissRequest = { menue = false }) {
            DropdownMenuItem(text = { Text("Niemand") }, onClick = { menue = false; aendern { it.copy(zustaendig = null) } })
            Profil.entries.forEach { p ->
                DropdownMenuItem(text = { Text(p.anzeige) }, onClick = { menue = false; aendern { it.copy(zustaendig = p.anzeige) } })
            }
        }
    }
}

@Composable
internal fun Avatar(name: String?) {
    if (name == null) {
        Box(Modifier.size(26.dp).border(2.dp, Farben.Linie, CircleShape))
        return
    }
    Box(Modifier.size(26.dp).background(if (name == Profil.Juliane.anzeige) Farben.Leseliste else Farben.Fotos, CircleShape), contentAlignment = Alignment.Center) {
        Text(name.take(1), color = Farben.Blatt, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Beschreibung(a: Aufgabe, vm: TodoViewModel) {
    val (text, setzen) = gespeicherterText(a.id + "/b", a.beschreibung) { t -> vm.aufgabeAendern(a.id) { it.copy(beschreibung = t) } }
    Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Beschreibung", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
        OutlinedTextField(
            value = text,
            onValueChange = setzen,
            placeholder = { Text("Notizen, Links, Mengen …") },
            minLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
