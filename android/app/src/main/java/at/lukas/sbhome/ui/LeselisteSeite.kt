package at.lukas.sbhome.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import at.lukas.sbhome.leseliste.Eintrag
import at.lukas.sbhome.leseliste.LeseLogik
import at.lukas.sbhome.leseliste.Profil
import at.lukas.sbhome.leseliste.Status

/** Das Modul Leseliste: Anmeldung beim ersten Mal, danach die Liste mit Reitern. */
@Composable
fun LeselisteSeite(modifier: Modifier, vm: LeselisteViewModel, zurueck: () -> Unit) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize().background(Farben.Weiss)) {
        LeseKopf(z, zurueck, vm::abmelden)
        if (z.laedt) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Farben.Leseliste)
        z.fehler?.let { Hinweis(it, if (z.profil != null) vm::laden else null) }
        when {
            !z.kontoGeprueft -> Unit
            z.profil == null -> Anmeldung(z.laedt, vm::anmelden)
            else -> Liste(z, vm)
        }
    }
}

@Composable
private fun LeseKopf(z: LeseZustand, zurueck: () -> Unit, abmelden: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Farben.Tinte)
            .statusBarsPadding()
            .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = zurueck) {
                Icon(Symbole.Zurueck, contentDescription = "Zurück", tint = Farben.Weiss)
            }
            Spacer(Modifier.weight(1f))
            if (z.profil != null) {
                TextButton(onClick = abmelden) {
                    Text("Abmelden", color = Farben.TinteGedaempft, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Column(Modifier.padding(horizontal = 12.dp)) {
            Text("Leseliste", color = Farben.Weiss, style = MaterialTheme.typography.headlineLarge)
            if (z.profil != null && z.eintraege.isNotEmpty()) {
                Text(
                    "${z.eintraege.size} Einträge von ${z.profil.anzeige}",
                    color = Farben.TinteGedaempft,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun Hinweis(text: String, nochmal: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().background(Farben.Warnung).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Farben.Tinte, modifier = Modifier.weight(1f))
        if (nochmal != null) TextButton(onClick = nochmal) { Text("Nochmal", color = Farben.Tinte) }
    }
}

@Composable
private fun Anmeldung(laedt: Boolean, anmelden: (Profil, String) -> Unit) {
    var profil by rememberSaveable { mutableStateOf(Profil.Lukas) }
    var passwort by remember { mutableStateOf("") }
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Wessen Handy ist das?", style = MaterialTheme.typography.titleLarge)
        Text(
            "Die Leseliste liegt am Heimserver. Gib das Passwort deines Profils einmal ein, die App merkt es sich verschlüsselt.",
            style = MaterialTheme.typography.bodyLarge,
            color = Farben.TextLeise,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Profil.entries.forEach { p ->
                FilterChip(
                    selected = p == profil,
                    onClick = { profil = p },
                    label = { Text(p.anzeige) },
                    colors = chipFarben(),
                )
            }
        }
        OutlinedTextField(
            value = passwort,
            onValueChange = { passwort = it },
            label = { Text("Passwort") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        Button(
            onClick = { anmelden(profil, passwort.trim()) },
            enabled = passwort.isNotBlank() && !laedt,
            colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte),
        ) { Text("Anmelden") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Liste(z: LeseZustand, vm: LeselisteViewModel) {
    val anzahl = LeseLogik.anzahlJeStatus(z.eintraege, z.kategorie)
    val sichtbar = LeseLogik.filtern(z.eintraege, z.status, z.kategorie)

    PrimaryScrollableTabRow(
        selectedTabIndex = z.status.ordinal,
        containerColor = Farben.Weiss,
        contentColor = Farben.Tinte,
        edgePadding = 12.dp,
    ) {
        Status.entries.forEach { s ->
            Tab(
                selected = s == z.status,
                onClick = { vm.reiter(s) },
                text = { Text("${s.text} ${anzahl[s] ?: 0}", style = MaterialTheme.typography.titleMedium) },
                unselectedContentColor = Farben.TextLeise,
            )
        }
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(selected = z.kategorie == null, onClick = { vm.kategorie(null) }, label = { Text("Alle") }, colors = chipFarben())
        }
        items(LeseLogik.KATEGORIEN) { k ->
            FilterChip(
                selected = z.kategorie == k,
                onClick = { vm.kategorie(if (z.kategorie == k) null else k) },
                label = { Text(k) },
                colors = chipFarben(),
            )
        }
    }
    HorizontalDivider(color = Farben.Linie)
    if (sichtbar.isEmpty() && !z.laedt) {
        Text(
            if (z.status == Status.Neu) "Alles gesichtet. Neue Links kommen bald über „Teilen“ dazu."
            else "Hier liegt gerade nichts.",
            style = MaterialTheme.typography.bodyLarge,
            color = Farben.TextLeise,
            modifier = Modifier.padding(20.dp),
        )
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(sichtbar, key = { it.id }) { e ->
            EintragZeile(e, vm::statusAendern)
            HorizontalDivider(color = Farben.Linie, modifier = Modifier.padding(start = 20.dp))
        }
    }
}

@Composable
private fun EintragZeile(e: Eintrag, statusAendern: (Eintrag, Status) -> Unit) {
    val uri = LocalUriHandler.current
    var menu by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable { menu = true }
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                Modifier.padding(top = 7.dp, end = 12.dp).size(8.dp).background(
                    if (e.art == "Video") Farben.Kalender else if (e.art == "Rezept") Farben.Todo else Farben.Leseliste,
                    CircleShape,
                ),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    LeseLogik.anzeigeTitel(e),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    LeseLogik.unterzeile(e),
                    style = MaterialTheme.typography.bodySmall,
                    color = Farben.TextLeise,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(
                text = { Text("Original öffnen") },
                onClick = { menu = false; runCatching { uri.openUri(e.url) } },
            )
            HorizontalDivider(color = Farben.Linie)
            Status.entries.filter { it.text != e.status }.forEach { s ->
                DropdownMenuItem(
                    text = { Text("Nach „${s.text}“") },
                    onClick = { menu = false; statusAendern(e, s) },
                )
            }
        }
    }
}

@Composable
private fun chipFarben() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = Farben.Leseliste,
    selectedLabelColor = Farben.Weiss,
    labelColor = Farben.Tinte,
)
