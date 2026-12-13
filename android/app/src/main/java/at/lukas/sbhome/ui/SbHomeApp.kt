package at.lukas.sbhome.ui

import at.lukas.sbhome.alleModule
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Platz
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.SbHomeTheme
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.core.ui.Kopf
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.lukas.sbhome.core.daten.Profil

/** Ein Modul und optional eine Stelle darin, z. B. aus einer Benachrichtigung. */
data class Ziel(val modul: String, val seite: String? = null)

private const val HEUTE = "heute"
private const val MEHR = "mehr"

/** Wurzel der App: untere Leiste aus Heute, den Modulen der Leiste und Mehr. */
@Composable
fun SbHomeApp(ziel: Ziel? = null, zielErledigt: () -> Unit = {}) {
    val updates: UpdateViewModel = viewModel()
    LaunchedEffect(Unit) { updates.beimStart() }
    val profile: ProfilViewModel = viewModel()
    val profilStand by profile.stand.collectAsStateWithLifecycle()
    val module = alleModule.filter { it.sichtbar }
    val leiste = module.filter { it.platz == Platz.Leiste }
    // Gewählter Eintrag der Leiste
    var bereich by rememberSaveable { mutableStateOf(HEUTE) }
    // Ein Modul aus „Mehr“ oder von einer Heute-Karte, das gerade offen ist, samt Stelle darin
    var offen by rememberSaveable { mutableStateOf<String?>(null) }
    var offenZiel by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = offen != null) { offen = null; offenZiel = null }
    LaunchedEffect(ziel) {
        if (ziel != null && module.any { it.id == ziel.modul }) {
            offen = ziel.modul
            offenZiel = ziel.seite
            zielErledigt()
        }
    }
    val oeffnen: (String, String?) -> Unit = { id, seite ->
        if (leiste.any { it.id == id }) { bereich = id; offen = null } else offen = id
        offenZiel = seite
    }

    SbHomeTheme {
        val profil = when (val p = profilStand) {
            ProfilStand.Laedt -> return@SbHomeTheme
            ProfilStand.Offen -> {
                ProfilFrage(profile::waehlen)
                return@SbHomeTheme
            }
            is ProfilStand.Gewaehlt -> p.profil
        }
        Scaffold(
            containerColor = Farben.Weiss,
            bottomBar = {
                NavigationBar(containerColor = Farben.Weiss) {
                    val eintraege = listOf(Triple(HEUTE, "Heute", Symbole.Haus)) +
                        leiste.map { Triple(it.id, it.titel, it.symbol) } +
                        listOf(Triple(MEHR, "Mehr", Symbole.Raster))
                    eintraege.forEach { (id, titel, symbol) ->
                        NavigationBarItem(
                            selected = if (offen != null) id == MEHR else id == bereich,
                            onClick = { bereich = id; offen = null; offenZiel = null },
                            icon = { Icon(symbol, contentDescription = null) },
                            label = { Text(titel, style = MaterialTheme.typography.labelMedium) },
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
            // Karten aller Module für „Heute“; das hält auch ihre ViewModels ab dem Start bereit.
            val karten = module.flatMap { it.heuteKarten() }
            val offenesModul = offen?.let { id -> module.firstOrNull { it.id == id } }
            when {
                offenesModul != null -> offenesModul.Seite(m, offenZiel) { offen = null; offenZiel = null }
                bereich == HEUTE -> HeuteSeite(m, karten = karten, oeffne = { oeffnen(it.modul, it.ziel) })
                bereich == MEHR -> MehrSeite(m, updates, profil, profile::waehlen, module.filter { it.platz == Platz.Mehr }) { oeffnen(it, null) }
                else -> leiste.firstOrNull { it.id == bereich }?.Seite(m, offenZiel) { bereich = HEUTE }
            }
        }
        UpdateDialoge(updates)
    }
}

@Composable
private fun MehrSeite(
    modifier: Modifier,
    updates: UpdateViewModel,
    profil: Profil,
    profilWaehlen: (Profil) -> Unit,
    module: List<SbModul>,
    oeffnen: (String) -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        Kopf("Mehr")
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (module.isNotEmpty()) Text("Module", style = MaterialTheme.typography.titleLarge)
            module.forEach { ModulZeile(it.titel, it.beschreibung, it.symbol, it.farbe) { oeffnen(it.id) } }
            Text("Einstellungen und Updates", style = MaterialTheme.typography.titleLarge)
            ProfilBereich(profil, profilWaehlen)
            UpdateBereich(updates)
        }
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
