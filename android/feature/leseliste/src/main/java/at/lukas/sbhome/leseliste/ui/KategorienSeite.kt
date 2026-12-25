package at.lukas.sbhome.leseliste.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.leseliste.LeseLogik

private val Rot = Color(0xFFA8302A)
private val Gesperrt = Farben.Linie

/** Einstellungen der Leseliste: Kategorien umbenennen, neu anlegen und leere löschen. */
@Composable
internal fun KategorienSeite(modifier: Modifier, vm: LeselisteViewModel, zurueck: () -> Unit) {
    val z = vm.zustand.collectAsStateWithLifecycle().value
    // null = kein Dialog, "" = neue Kategorie, sonst der alte Name beim Umbenennen
    var bearbeiten by remember { mutableStateOf<String?>(null) }
    var loeschen by remember { mutableStateOf<String?>(null) }
    val anzahl = LeseLogik.anzahlJeKategorie(z.eintraege)

    Column(modifier.fillMaxSize().background(Farben.Weiss)) {
        Kopf(titel = "Kategorien", unter = "Einstellungen der Bibliothek", zurueck = zurueck)
        if (z.profil == null) {
            Text(
                "Melde dich zuerst in der Bibliothek an.",
                style = MaterialTheme.typography.bodyLarge, color = Farben.TextLeise, modifier = Modifier.padding(20.dp),
            )
            return
        }
        Text(
            "Umbenennen ändert alle Einträge der Kategorie mit. Löschen geht nur, wenn kein Eintrag mehr darin ist.",
            style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 8.dp),
        )
        HorizontalDivider(color = Farben.Linie)
        LazyColumn(Modifier.weight(1f)) {
            items(z.kategorien, key = { it }) { k ->
                val n = anzahl[k] ?: 0
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(k, style = MaterialTheme.typography.titleMedium)
                        Text(
                            when (n) { 0 -> "Keine Einträge, kann gelöscht werden"; 1 -> "1 Eintrag"; else -> "$n Einträge" },
                            style = MaterialTheme.typography.bodySmall, color = Farben.TextLeise,
                        )
                    }
                    TextButton(onClick = { bearbeiten = k }) { Text("Umbenennen", color = Farben.Tinte) }
                    TextButton(
                        onClick = { loeschen = k },
                        enabled = n == 0,
                        modifier = Modifier.semantics {
                            if (n > 0) contentDescription = "$k löschen geht nicht, es sind noch Einträge darin"
                        },
                    ) { Text("Löschen", color = if (n == 0) Rot else Gesperrt) }
                }
                HorizontalDivider(color = Farben.Linie, modifier = Modifier.padding(start = 20.dp))
            }
        }
        z.kategorieMeldung?.let { text ->
            LaunchedEffect(text) {
                kotlinx.coroutines.delay(4000)
                vm.kategorieMeldungWeg()
            }
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Farben.Leseliste, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        }
        Button(
            onClick = { bearbeiten = "" },
            colors = ButtonDefaults.buttonColors(containerColor = Farben.LeselisteHell, contentColor = Farben.Tinte),
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
        ) { Text("Neue Kategorie") }
    }

    bearbeiten?.let { alt ->
        NameDialog(
            alt = alt.ifEmpty { null },
            anzahl = anzahl[alt] ?: 0,
            fehler = { name -> vm.kategorieFehler(name, alt.ifEmpty { null }) },
            speichern = { name ->
                if (alt.isEmpty()) vm.kategorieAnlegen(name) else vm.kategorieUmbenennen(alt, name)
                bearbeiten = null
            },
            abbrechen = { bearbeiten = null },
        )
    }
    loeschen?.let { k ->
        AlertDialog(
            onDismissRequest = { loeschen = null },
            title = { Text("„$k“ löschen?") },
            text = { Text("Die Kategorie ist leer. Sie verschwindet aus allen Auswahllisten.") },
            confirmButton = { TextButton(onClick = { loeschen = null; vm.kategorieLoeschen(k) }) { Text("Löschen", color = Rot) } },
            dismissButton = { TextButton(onClick = { loeschen = null }) { Text("Abbrechen") } },
        )
    }
}

@Composable
private fun NameDialog(alt: String?, anzahl: Int, fehler: (String) -> String?, speichern: (String) -> Unit, abbrechen: () -> Unit) {
    var name by remember { mutableStateOf(alt.orEmpty()) }
    val meldung = if (name.isBlank() && alt == null) null else fehler(name)
    AlertDialog(
        onDismissRequest = abbrechen,
        title = { Text(if (alt == null) "Neue Kategorie" else "Kategorie umbenennen") },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, isError = meldung != null)
                Spacer(Modifier.height(8.dp))
                Text(
                    meldung ?: when {
                        alt == null -> "Einträge ordnest du in der Liste oder über die Mehrfachauswahl zu."
                        anzahl == 1 -> "1 Eintrag bekommt den neuen Namen, auch am Heimserver."
                        else -> "$anzahl Einträge bekommen den neuen Namen, auch am Heimserver."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (meldung != null) Rot else Farben.TextLeise,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { speichern(name.trim()) }, enabled = name.isNotBlank() && meldung == null) { Text("Speichern") }
        },
        dismissButton = { TextButton(onClick = abbrechen) { Text("Abbrechen") } },
    )
}
