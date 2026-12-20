package at.lukas.sbhome.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.daten.AnmeldeStand
import at.lukas.sbhome.core.daten.Profil
import at.lukas.sbhome.core.ui.LocalAnmelden
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Kopf

/** Einmalige Frage beim ersten Start: Wem gehört dieses Handy? */
@Composable
fun ProfilFrage(waehlen: (Profil) -> Unit) {
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        Kopf("Willkommen")
        Column(
            Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Wer nutzt dieses Handy?", style = MaterialTheme.typography.titleLarge, color = Farben.Tinte)
            Text(
                "SB Home merkt sich das fest für dieses Handy. Ändern kannst du es später unter Mehr.",
                style = MaterialTheme.typography.bodyLarge,
                color = Farben.TextLeise,
            )
            Profil.entries.forEach { p ->
                Button(
                    onClick = { waehlen(p) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte),
                ) { Text(p.anzeige, style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

/** Zeile unter Mehr: aktuelles Profil und Wechsel mit Rückfrage. */
@Composable
fun ProfilBereich(profil: Profil, wartend: Int, waehlen: (Profil) -> Unit) {
    var neu by rememberSaveable { mutableStateOf<Profil?>(null) }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text("Profil: ${profil.anzeige}", style = MaterialTheme.typography.bodyLarge)
        Profil.entries.filter { it != profil }.forEach { p ->
            OutlinedButton(onClick = { neu = p }) { Text("Zu ${p.anzeige} wechseln") }
        }
    }
    neu?.let { p ->
        AlertDialog(
            onDismissRequest = { neu = null },
            title = { Text("Profil wechseln?") },
            text = {
                val verlust = when (wartend) {
                    0 -> ""
                    1 -> " 1 Änderung ist noch nicht beim Heimserver und geht verloren."
                    else -> " $wartend Änderungen sind noch nicht beim Heimserver und gehen verloren."
                }
                Text("Dieses Handy gehört dann ${p.anzeige}. Die Anmeldung am Heimserver wird gelöscht, weil sie zum Konto von ${profil.anzeige} gehört.$verlust")
            },
            confirmButton = { TextButton(onClick = { waehlen(p); neu = null }) { Text("Wechseln") } },
            dismissButton = { TextButton(onClick = { neu = null }) { Text("Abbrechen") } },
        )
    }
}

/** Zeile unter Mehr: Anmeldung am Heimserver, gilt für alle Module. */
@Composable
fun HeimserverBereich(stand: AnmeldeStand, wartend: Int, abmelden: () -> Unit) {
    val anmelden = LocalAnmelden.current
    var fragen by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Heimserver", style = MaterialTheme.typography.bodyLarge)
            Text(
                when (stand) {
                    AnmeldeStand.Abgemeldet -> "Nicht angemeldet"
                    is AnmeldeStand.Angemeldet -> "Angemeldet als ${stand.profil.anzeige}"
                    is AnmeldeStand.PasswortFalsch -> "Passwort wird abgelehnt"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Farben.TextLeise,
            )
        }
        when (stand) {
            is AnmeldeStand.Angemeldet -> OutlinedButton(onClick = { fragen = true }) { Text("Abmelden") }
            else -> if (anmelden != null) OutlinedButton(onClick = anmelden) {
                Text(if (stand is AnmeldeStand.PasswortFalsch) "Neu eingeben" else "Anmelden")
            }
        }
    }
    if (fragen) {
        AlertDialog(
            onDismissRequest = { fragen = false },
            title = { Text("Vom Heimserver abmelden?") },
            text = {
                val verlust = when (wartend) {
                    0 -> ""
                    1 -> " 1 Änderung ist noch nicht beim Heimserver und geht verloren."
                    else -> " $wartend Änderungen sind noch nicht beim Heimserver und gehen verloren."
                }
                Text("Alle Module gleichen dann nicht mehr ab. Was am Handy liegt, bleibt.$verlust")
            },
            confirmButton = { TextButton(onClick = { abmelden(); fragen = false }) { Text("Abmelden") } },
            dismissButton = { TextButton(onClick = { fragen = false }) { Text("Abbrechen") } },
        )
    }
}
