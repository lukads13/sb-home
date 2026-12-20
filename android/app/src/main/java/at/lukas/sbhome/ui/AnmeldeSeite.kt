package at.lukas.sbhome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.daten.Profil
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf

/**
 * Gemeinsame Anmeldung am Heimserver: das Profil steht fest, nur das Passwort fehlt.
 * Kommt einmal nach der Profilfrage (überspringbar) und auf Wunsch aus Mehr oder einem Modul.
 */
@Composable
fun AnmeldeSeite(
    modifier: Modifier,
    profil: Profil,
    laeuft: Boolean,
    fehler: String?,
    erneut: Boolean,
    anmelden: (String) -> Unit,
    spaeter: () -> Unit,
    zurueck: (() -> Unit)?,
) {
    var passwort by rememberSaveable { mutableStateOf("") }
    val los = { if (passwort.isNotBlank() && !laeuft) anmelden(passwort.trim()) }
    Column(modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
        Kopf("Heimserver", zurueck = zurueck)
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                if (erneut) "Passwort neu eingeben" else "Anmelden als ${profil.anzeige}",
                style = MaterialTheme.typography.titleLarge,
                color = Farben.Tinte,
            )
            Text(
                if (erneut) "Der Heimserver nimmt das gespeicherte Passwort von ${profil.anzeige} nicht mehr an. Deine Änderungen bleiben am Handy und gehen nach der Anmeldung raus."
                else "Einmal das Heimserver-Passwort eingeben, dann gleichen Bibliothek, To-do und alle anderen Module ab. Dafür muss Tailscale am Handy an sein.",
                style = MaterialTheme.typography.bodyLarge,
                color = Farben.TextLeise,
            )
            OutlinedTextField(
                value = passwort,
                onValueChange = { passwort = it },
                label = { Text("Passwort") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { los() }),
                isError = fehler != null,
                supportingText = if (fehler != null) { { Text(fehler) } } else null,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = los,
                enabled = passwort.isNotBlank() && !laeuft,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte),
            ) { Text(if (laeuft) "Prüfe …" else "Anmelden", style = MaterialTheme.typography.titleMedium) }
            TextButton(onClick = spaeter, modifier = Modifier.fillMaxWidth()) { Text("Später") }
        }
    }
}
