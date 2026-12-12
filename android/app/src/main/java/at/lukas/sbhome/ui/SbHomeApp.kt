package at.lukas.sbhome.ui

import androidx.compose.foundation.background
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

    SbHomeTheme {
        Scaffold(
            containerColor = Farben.Weiss,
            bottomBar = {
                NavigationBar(containerColor = Farben.Weiss) {
                    Bereich.entries.forEach { b ->
                        NavigationBarItem(
                            selected = b == bereich,
                            onClick = { bereich = b },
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
            when (bereich) {
                Bereich.Heute -> HeuteSeite(m)
                Bereich.Fotos -> Platzhalter(m, "Fotos", "Die Foto-App bleibt vorerst eigenständig. Später zieht sie hier als Modul ein.")
                Bereich.Todo -> Platzhalter(m, "To-do", "Hier kommen deine Listen aus Microsoft To Do hin. Das ist der nächste Schritt.")
                Bereich.Kalender -> Platzhalter(m, "Kalender", "Die Wochenansicht folgt. Die nächsten Termine stehen schon auf „Heute“.")
                Bereich.Mehr -> MehrSeite(m, updates)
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
private fun MehrSeite(modifier: Modifier, updates: UpdateViewModel) {
    Column(modifier.fillMaxSize()) {
        Kopf("Mehr")
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
