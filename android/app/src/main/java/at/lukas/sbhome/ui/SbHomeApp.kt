package at.lukas.sbhome.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

/** Die Bereiche der unteren Leiste. Weitere Module kommen später unter „Mehr“. */
enum class Bereich(val titel: String, val symbol: ImageVector) {
    Heute("Heute", Symbole.Haus),
    Fotos("Fotos", Symbole.Bild),
    Todo("To-do", Symbole.Haken),
    Kalender("Kalender", Symbole.Kalender),
    Mehr("Mehr", Symbole.Raster),
}

/** Wurzel der App: untere Leiste und je Bereich eine Seite. */
@Composable
fun SbHomeApp() {
    val updates: UpdateViewModel = viewModel()
    LaunchedEffect(Unit) { updates.beimStart() }
    var bereich by rememberSaveable { mutableStateOf(Bereich.Heute) }
    // Ein Modul aus „Mehr“, das gerade offen ist (vorerst nur die Leseliste).
    var leselisteOffen by rememberSaveable { mutableStateOf(false) }
    val leseliste: LeselisteViewModel = viewModel()
    BackHandler(enabled = leselisteOffen) { leselisteOffen = false }

    SbHomeTheme {
        Scaffold(
            containerColor = Farben.Weiss,
            bottomBar = {
                NavigationBar(containerColor = Farben.Weiss) {
                    Bereich.entries.forEach { b ->
                        NavigationBarItem(
                            selected = b == bereich && !leselisteOffen || b == Bereich.Mehr && leselisteOffen,
                            onClick = { bereich = b; leselisteOffen = false },
                            icon = { Icon(b.symbol, contentDescription = null) },
                            label = { Text(b.titel, style = MaterialTheme.typography.labelMedium) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Farben.Tinte,
                                selectedTextColor = Farben.Tinte,
                                indicatorColor = Farben.Auswahl,
                                unselectedIconColor = Farben.TextLeise,
                                unselectedTextColor = Farben.TextLeise,
                            ),
                        )
                    }
                }
            },
        ) { innen ->
            val m = Modifier.padding(bottom = innen.calculateBottomPadding())
            if (leselisteOffen) {
                LeselisteSeite(m, leseliste, zurueck = { leselisteOffen = false })
            } else when (bereich) {
                Bereich.Heute -> HeuteSeite(m)
                Bereich.Fotos -> Platzhalter(m, "Fotos", "Die Foto-App bleibt vorerst eigenständig. Später zieht sie hier als Modul ein.")
                Bereich.Todo -> Platzhalter(m, "To-do", "Hier kommen deine Listen aus Microsoft To Do hin. Das ist der nächste Schritt.")
                Bereich.Kalender -> Platzhalter(m, "Kalender", "Die Wochenansicht folgt. Die nächsten Termine stehen schon auf „Heute“.")
                Bereich.Mehr -> MehrSeite(m, updates, oeffneLeseliste = { leselisteOffen = true })
            }
        }
        UpdateDialoge(updates)
    }
}

@Composable
private fun Platzhalter(modifier: Modifier, titel: String, text: String) {
    Column(modifier.fillMaxSize()) {
        Kopf(titel)
        Text(text, style = MaterialTheme.typography.bodyLarge, color = Farben.TextLeise, modifier = Modifier.padding(20.dp))
    }
}

@Composable
private fun MehrSeite(modifier: Modifier, updates: UpdateViewModel, oeffneLeseliste: () -> Unit) {
    Column(modifier.fillMaxSize()) {
        Kopf("Mehr")
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Module", style = MaterialTheme.typography.titleLarge)
            ModulZeile("Leseliste", "Gespeicherte Links sichten und sortieren", Symbole.Buch, Farben.Leseliste, oeffneLeseliste)
            Text("Einstellungen und Updates", style = MaterialTheme.typography.titleLarge)
            UpdateBereich(updates)
        }
    }
}

@Composable
private fun Kopf(titel: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Farben.Tinte)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 20.dp),
    ) {
        Text(titel, color = Farben.Weiss, style = MaterialTheme.typography.headlineLarge)
    }
}

@Composable
private fun ModulZeile(titel: String, text: String, symbol: ImageVector, farbe: androidx.compose.ui.graphics.Color, oeffnen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Farben.Nebel)
            .clickable(onClick = oeffnen)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(symbol, contentDescription = null, tint = farbe, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f)) {
            Text(titel, style = MaterialTheme.typography.titleMedium, color = Farben.Tinte)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
        }
    }
}
