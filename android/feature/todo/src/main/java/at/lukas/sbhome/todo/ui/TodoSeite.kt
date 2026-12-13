package at.lukas.sbhome.todo.ui

import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.todo.Aufgabe
import at.lukas.sbhome.todo.TodoLogik
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Das Modul To-do: Anmeldung bei Microsoft beim ersten Mal, danach Fälliges und Listen. */
@Composable
fun TodoSeite(modifier: Modifier, vm: TodoViewModel, zurueck: () -> Unit) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    val heute = LocalDate.now()
    val faellig = TodoLogik.faellig(z.aufgaben, heute)
    Column(modifier.fillMaxSize().background(Farben.Weiss).imePadding()) {
        TodoKopf(z, faellig.size, zurueck, vm::laden, vm::abmelden)
        if (z.laedt) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Farben.Todo)
        z.fehler?.let { Hinweis(it) }
        when {
            !z.eingerichtet -> NichtEingerichtet()
            !z.geprueft -> Unit
            !z.angemeldet -> Anmeldung(vm)
            else -> Listen(z, faellig, heute, vm)
        }
    }
}

@Composable
private fun TodoKopf(z: TodoZustand, faellig: Int, zurueck: () -> Unit, laden: () -> Unit, abmelden: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Farben.Tinte)
            .statusBarsPadding()
            .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = zurueck) { Icon(Symbole.Zurueck, contentDescription = "Zurück", tint = Farben.Weiss) }
            Spacer(Modifier.weight(1f))
            if (z.angemeldet) {
                TextButton(onClick = laden) { Text("Aktualisieren", color = Farben.Weiss, style = MaterialTheme.typography.labelLarge) }
                TextButton(onClick = abmelden) { Text("Abmelden", color = Farben.TinteGedaempft, style = MaterialTheme.typography.labelLarge) }
            }
        }
        Column(Modifier.padding(horizontal = 12.dp)) {
            Text("To-do", color = Farben.Weiss, style = MaterialTheme.typography.headlineLarge)
            if (z.angemeldet && z.listen.isNotEmpty()) {
                Text(
                    when (faellig) {
                        0 -> "Heute ist nichts fällig"
                        1 -> "1 Aufgabe fällig"
                        else -> "$faellig Aufgaben fällig"
                    },
                    color = Farben.TinteGedaempft,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun Hinweis(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = Farben.Tinte,
        modifier = Modifier.fillMaxWidth().background(Farben.Warnung).padding(horizontal = 20.dp, vertical = 10.dp),
    )
}

@Composable
private fun NichtEingerichtet() {
    Text(
        "Noch nicht eingerichtet. Für Microsoft To Do braucht die App eine Registrierung bei Microsoft. Sobald sie da ist, kommt sie mit einem Update.",
        style = MaterialTheme.typography.bodyLarge,
        color = Farben.TextLeise,
        modifier = Modifier.padding(20.dp),
    )
}

@Composable
private fun Anmeldung(vm: TodoViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Mit Microsoft To Do verbinden", style = MaterialTheme.typography.titleLarge)
        Text(
            "Melde dich einmal mit deinem Microsoft-Konto an. Danach siehst du hier deine Listen und was fällig ist, und kannst Aufgaben abhaken.",
            style = MaterialTheme.typography.bodyLarge,
            color = Farben.TextLeise,
        )
        Button(
            onClick = {
                scope.launch {
                    val adresse = vm.anmeldeAdresse()
                    CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, Uri.parse(adresse))
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Farben.Todo),
        ) { Text("Mit Microsoft anmelden") }
    }
}

@Composable
private fun Listen(z: TodoZustand, faellig: List<Aufgabe>, heute: LocalDate, vm: TodoViewModel) {
    val namen = z.listen.associate { it.id to it.name }
    val auswahl = z.auswahl
    val gezeigt = when (auswahl) {
        Auswahl.Faellig -> faellig
        is Auswahl.Liste -> TodoLogik.sortiert(z.aufgaben.filter { it.liste == auswahl.id })
    }
    Column(Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { Chip("Fällig (${faellig.size})", auswahl == Auswahl.Faellig) { vm.waehlen(Auswahl.Faellig) } }
            items(z.listen, key = { it.id }) { l ->
                val offen = z.aufgaben.count { it.liste == l.id }
                Chip("${l.name} ($offen)", auswahl == Auswahl.Liste(l.id)) { vm.waehlen(Auswahl.Liste(l.id)) }
            }
        }
        HorizontalDivider(color = Farben.Linie)
        Box(Modifier.weight(1f)) {
            if (gezeigt.isEmpty() && !z.laedt) {
                Text(
                    if (auswahl == Auswahl.Faellig) "Nichts fällig. Schönen Tag!" else "Keine offenen Aufgaben in dieser Liste.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Farben.TextLeise,
                    modifier = Modifier.padding(20.dp),
                )
            }
            LazyColumn(Modifier.fillMaxSize()) {
                items(gezeigt, key = { it.liste + "/" + it.id }) { a ->
                    AufgabeZeile(a, heute, listenName = if (auswahl == Auswahl.Faellig) namen[a.liste] else null) { vm.abhaken(a) }
                    HorizontalDivider(color = Farben.Linie)
                }
            }
        }
        z.zuletztErledigt?.let { ErledigtLeiste(it, vm::rueckgaengig, vm::hinweisWeg) }
        NeueAufgabe(if (auswahl == Auswahl.Faellig) "Neue Aufgabe für heute" else "Neue Aufgabe", vm::anlegen)
    }
}

@Composable
private fun Chip(text: String, gewaehlt: Boolean, klick: () -> Unit) {
    FilterChip(
        selected = gewaehlt,
        onClick = klick,
        label = { Text(text, maxLines = 1) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Farben.Todo, selectedLabelColor = Farben.Weiss),
    )
}

@Composable
private fun AufgabeZeile(a: Aufgabe, heute: LocalDate, listenName: String?, abhaken: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(28.dp)
                .border(2.dp, Farben.Todo, CircleShape)
                .clickable(onClickLabel = "Erledigt", onClick = abhaken),
        )
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(a.titel, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val teile = listOfNotNull(
                a.faellig?.let { TodoLogik.faelligText(it, heute) },
                listenName,
            )
            if (teile.isNotEmpty()) {
                val ueberfaellig = a.faellig?.isBefore(heute) == true
                Text(
                    teile.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (ueberfaellig) Farben.Kalender else Farben.TextLeise,
                )
            }
        }
        if (a.wichtig) Text("★", color = Farben.Todo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun ErledigtLeiste(a: Aufgabe, rueckgaengig: () -> Unit, weg: () -> Unit) {
    LaunchedEffect(a) {
        delay(5000)
        weg()
    }
    Row(
        Modifier.fillMaxWidth().background(Farben.Tinte).padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("„${a.titel}“ erledigt", color = Farben.Weiss, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        TextButton(onClick = rueckgaengig) { Text("Rückgängig", color = Farben.TodoHell) }
    }
}

@Composable
private fun NeueAufgabe(platzhalter: String, anlegen: (String) -> Unit) {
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
            placeholder = { Text(platzhalter) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { senden() }),
            modifier = Modifier.weight(1f),
        )
        Button(
            onClick = senden,
            enabled = text.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = Farben.Todo),
        ) { Text("Dazu") }
    }
}
