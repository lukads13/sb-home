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
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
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

    PrimaryTabRow(
        selectedTabIndex = z.status.ordinal,
        containerColor = Farben.Weiss,
        contentColor = Farben.Tinte,
    ) {
        Status.entries.forEach { s ->
            Tab(
                selected = s == z.status,
                onClick = { vm.reiter(s) },
                text = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(s.text, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                        Text("${anzahl[s] ?: 0}", style = MaterialTheme.typography.titleMedium)
                    }
                },
                unselectedContentColor = Farben.TextLeise,
            )
        }
    }
    Text(
        z.status.erklaerung,
        style = MaterialTheme.typography.bodySmall,
        color = Farben.TextLeise,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp),
    )
    var auswahlOffen by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(onClick = { auswahlOffen = true }) {
            Text("Kategorie: ${z.kategorie ?: "Alle"}", color = Farben.Tinte)
            Icon(Symbole.Runter, contentDescription = null, tint = Farben.Tinte, modifier = Modifier.padding(start = 6.dp).size(18.dp))
        }
        if (z.kategorie != null) {
            TextButton(onClick = { vm.kategorie(null) }) { Text("Alle zeigen", color = Farben.Leseliste) }
        }
    }
    if (auswahlOffen) {
        KategorieAuswahl(
            eintraege = z.eintraege.filter { it.status == z.status.text },
            gewaehlt = z.kategorie,
            waehlen = { vm.kategorie(it); auswahlOffen = false },
            schliessen = { auswahlOffen = false },
        )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KategorieAuswahl(
    eintraege: List<Eintrag>,
    gewaehlt: String?,
    waehlen: (String?) -> Unit,
    schliessen: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = schliessen, containerColor = Farben.Weiss) {
        Text(
            "Kategorie wählen",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
        )
        val zeilen = listOf<String?>(null) + LeseLogik.KATEGORIEN
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            items(zeilen) { k ->
                val anzahl = if (k == null) eintraege.size else eintraege.count { it.kategorie == k }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { waehlen(k) }
                        .background(if (k == gewaehlt) Farben.Auswahl else Farben.Weiss)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(k ?: "Alle", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("$anzahl", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
                }
            }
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
