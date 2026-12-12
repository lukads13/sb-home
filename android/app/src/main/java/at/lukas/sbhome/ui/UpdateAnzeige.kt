package at.lukas.sbhome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import at.lukas.sbhome.BuildConfig

/** Version und Knopf "Nach Updates suchen". */
@Composable
fun UpdateBereich(vm: UpdateViewModel) {
    val zustand by vm.zustand.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Version ${BuildConfig.VERSION_NAME}")
        OutlinedButton(onClick = vm::manuellSuchen, enabled = zustand !is UpdateZustand.Laeuft) {
            Text("Nach Updates suchen")
        }
        when (val z = zustand) {
            is UpdateZustand.Laeuft -> Text(z.text)
            is UpdateZustand.Aktuell -> Text("Die App ist aktuell.")
            is UpdateZustand.Fehler -> Text("Update-Suche fehlgeschlagen: ${z.text}")
            else -> {}
        }
    }
}

/** Dialoge für ein gefundenes Update und die einmalige Installationsfreigabe. */
@Composable
fun UpdateDialoge(vm: UpdateViewModel) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    when (val zustand = z) {
        is UpdateZustand.Verfuegbar -> AlertDialog(
            onDismissRequest = vm::spaeter,
            title = { Text("Update ${zustand.update.versionName}") },
            text = { Text(zustand.update.hinweise.ifBlank { "Eine neue Version ist verfügbar." }) },
            confirmButton = { TextButton(onClick = vm::installieren) { Text("Installieren") } },
            dismissButton = { TextButton(onClick = vm::spaeter) { Text("Später") } },
        )
        is UpdateZustand.FreigabeNoetig -> AlertDialog(
            onDismissRequest = vm::spaeter,
            title = { Text("Freigabe nötig") },
            text = { Text("Erlaube einmalig, dass diese App Updates installieren darf. Danach erneut auf Installieren tippen.") },
            confirmButton = { TextButton(onClick = vm::freigabeOeffnen) { Text("Einstellungen öffnen") } },
            dismissButton = { TextButton(onClick = vm::spaeter) { Text("Später") } },
        )
        else -> {}
    }
}
