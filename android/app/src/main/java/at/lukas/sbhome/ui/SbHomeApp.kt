package at.lukas.sbhome.ui

import at.lukas.sbhome.alleModule
import at.lukas.sbhome.alleZeitquellen
import at.lukas.sbhome.core.daten.ZeitQuellen
import at.lukas.sbhome.core.ui.LocalModulOeffnen
import androidx.compose.runtime.remember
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import at.lukas.sbhome.core.daten.HeimserverAbgleich
import at.lukas.sbhome.core.daten.HeimserverZustand
import at.lukas.sbhome.core.daten.ModulAuswahl
import at.lukas.sbhome.core.daten.Warteschlange
import at.lukas.sbhome.core.ui.HeimserverLeiste
import at.lukas.sbhome.core.ui.LocalAnmelden
import at.lukas.sbhome.core.ui.LocalEinstellungen
import at.lukas.sbhome.core.ui.PasswortFalschStreifen
import at.lukas.sbhome.core.daten.AnmeldeStand
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.launch
import at.lukas.sbhome.core.daten.Profil
import at.lukas.sbhome.core.daten.anordnen

/** Ein Modul und optional eine Stelle darin, z. B. aus einer Benachrichtigung. */
data class Ziel(val modul: String, val seite: String? = null)

private const val HEUTE = "heute"
private const val MEHR = "mehr"
private const val ANPASSEN = "anpassen"
private const val KALENDER = "kalender"
private const val ANMELDEN = "anmelden"

/** Wurzel der App: untere Leiste aus Heute, den Modulen der Leiste und Mehr. */
@Composable
fun SbHomeApp(ziel: Ziel? = null, zielErledigt: () -> Unit = {}) {
    val updates: UpdateViewModel = viewModel()
    LaunchedEffect(Unit) { updates.beimStart() }
    val profile: ProfilViewModel = viewModel()
    val profilStand by profile.stand.collectAsStateWithLifecycle()
    val auswahl by profile.auswahl.collectAsStateWithLifecycle()
    val anmeldung by profile.anmeldung.collectAsStateWithLifecycle()
    val anmeldungFragen by profile.anmeldungFragen.collectAsStateWithLifecycle()
    val versuch by profile.versuch.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val heimserver by HeimserverAbgleich.zustand.collectAsStateWithLifecycle()
    val wartend by Warteschlange.von(context).anzahl.collectAsStateWithLifecycle()
    // Wartet noch etwas vom letzten Mal, gleich beim Start versuchen.
    LaunchedEffect(Unit) { if (Warteschlange.von(context).anzahl.value > 0) HeimserverAbgleich.abgleichen(context) }
    // Alle eingebauten Module; was davon zu sehen ist, bestimmt die Auswahl des Profils.
    val module = alleModule.filter { it.sichtbar }
    val nachId = module.associateBy { it.id }
    val anordnung = (auswahl ?: ModulAuswahl()).anordnen(
        alle = module.map { it.id },
        vorgabeLeiste = module.filter { it.platz == Platz.Leiste }.map { it.id }.toSet(),
    )
    val leiste = anordnung.leiste.mapNotNull(nachId::get)
    val unterMehr = anordnung.mehr.mapNotNull(nachId::get)
    // Einträge mit Datum (z. B. To-dos im Kalender) nur von Modulen, die das Profil zeigt.
    val zeitquellen = remember { alleZeitquellen(context.applicationContext) }
    val eingeblendet = (leiste + unterMehr).map { it.id }.toSet()
    LaunchedEffect(eingeblendet) { ZeitQuellen.setzen(zeitquellen.filter { it.modul in eingeblendet }) }
    // Gewählter Eintrag der Leiste; fällt auf Heute zurück, wenn das Modul die Leiste verlassen hat.
    var bereich by rememberSaveable { mutableStateOf(HEUTE) }
    val aktuell = if (bereich == HEUTE || bereich == MEHR || leiste.any { it.id == bereich }) bereich else HEUTE
    // Ein Modul aus „Mehr“ oder von einer Heute-Karte, das gerade offen ist, samt Stelle darin
    var offen by rememberSaveable { mutableStateOf<String?>(null) }
    var offenZiel by rememberSaveable { mutableStateOf<String?>(null) }
    // Modul, dessen Einstellungen gerade offen sind (über der Seite des Moduls)
    var einstellungenVon by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler(enabled = einstellungenVon != null) { einstellungenVon = null }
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
        val stand = anmeldung
        if (auswahl == null || stand == null) return@SbHomeTheme
        val passwortFalsch = stand is AnmeldeStand.PasswortFalsch
        // Einmal nach der Profilfrage: das Passwort für den Heimserver, überspringbar.
        if (anmeldungFragen) {
            AnmeldeSeite(Modifier, profil, versuch.laeuft, versuch.fehler, erneut = false, anmelden = { profile.anmelden(it) {} }, spaeter = profile::ueberspringen, zurueck = null)
            return@SbHomeTheme
        }
        CompositionLocalProvider(LocalAnmelden provides { offen = ANMELDEN; offenZiel = null; einstellungenVon = null }) {
        Scaffold(
            containerColor = Farben.Weiss,
            bottomBar = {
                NavigationBar(containerColor = Farben.Weiss) {
                    val eintraege = listOf(Triple(HEUTE, "Heute", Symbole.Haus)) +
                        leiste.map { Triple(it.id, it.titel, it.symbol) } +
                        listOf(Triple(MEHR, "Mehr", Symbole.Raster))
                    eintraege.forEach { (id, titel, symbol) ->
                        NavigationBarItem(
                            selected = if (offen != null) id == MEHR else id == aktuell,
                            onClick = { bereich = id; offen = null; offenZiel = null; einstellungenVon = null },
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
            // Ausgeblendete Module zeigen keine Karten.
            val karten = (leiste + unterMehr).flatMap { key(it.id) { it.heuteKarten() } }
            val offenesModul = offen?.let { id -> module.firstOrNull { it.id == id } }
            val einstellungenModul = einstellungenVon?.let { id -> module.firstOrNull { it.id == id && it.hatEinstellungen } }
            // Jedes Modul bekommt, falls es Einstellungen hat, das Zahnrad in seinem Kopf.
            @Composable
            fun SbModul.SeiteMitKopf(ziel: String?, zurueck: () -> Unit) {
                val zahnrad: (() -> Unit)? = if (hatEinstellungen) ({ einstellungenVon = id }) else null
                CompositionLocalProvider(
                    LocalEinstellungen provides zahnrad,
                    LocalModulOeffnen provides { modul, stelle -> if (module.any { it.id == modul }) oeffnen(modul, stelle) },
                ) { Seite(m, ziel, zurueck) }
            }
            when {
                einstellungenModul != null -> einstellungenModul.Einstellungen(m) { einstellungenVon = null }
                offen == ANMELDEN -> AnmeldeSeite(
                    m, profil, versuch.laeuft, versuch.fehler, erneut = passwortFalsch,
                    anmelden = { profile.anmelden(it) { offen = null } },
                    spaeter = { offen = null },
                    zurueck = { offen = null },
                )
                offen == ANPASSEN -> ModuleAnpassenSeite(m, profil, module, anordnung, profile::modulAuswahl, einstellungen = { einstellungenVon = it }) { offen = null }
                offenesModul != null -> offenesModul.SeiteMitKopf(offenZiel) { offen = null; offenZiel = null }
                aktuell == HEUTE -> HeuteSeite(
                    m,
                    karten = karten,
                    oeffne = { oeffnen(it.modul, it.ziel) },
                    kalenderAn = (leiste + unterMehr).any { it.id == KALENDER },
                    kalenderOeffnen = { oeffnen(KALENDER, it) },
                    hinweis = {
                    if (passwortFalsch) PasswortFalschStreifen(Modifier.clip(RoundedCornerShape(14.dp)))
                    // Auf „Heute“ nur der Hinweis, wenn etwas wartet; den Ladebalken zeigen die Module.
                    if (heimserver == HeimserverZustand.NichtErreichbar && wartend > 0) {
                        HeimserverLeiste(
                            laeuft = false,
                            nichtErreichbar = true,
                            wartend = wartend,
                            nochmal = { scope.launch { HeimserverAbgleich.abgleichen(context) } },
                            modifier = Modifier.clip(RoundedCornerShape(14.dp)),
                        )
                    }
                })
                aktuell == MEHR -> MehrSeite(m, updates, profil, wartend, profile::waehlen, stand, profile::abmelden, unterMehr, anpassen = { offen = ANPASSEN }) { oeffnen(it, null) }
                else -> leiste.firstOrNull { it.id == aktuell }?.SeiteMitKopf(offenZiel) { bereich = HEUTE }
            }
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
    wartend: Int,
    profilWaehlen: (Profil) -> Unit,
    anmeldung: AnmeldeStand,
    abmelden: () -> Unit,
    module: List<SbModul>,
    anpassen: () -> Unit,
    oeffnen: (String) -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        Kopf("Mehr")
        Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (module.isNotEmpty()) Text("Module", style = MaterialTheme.typography.titleLarge)
            module.forEach { ModulZeile(it.titel, it.beschreibung, it.symbol, it.farbe) { oeffnen(it.id) } }
            ModulZeile("Module anpassen", "Was du siehst und was in der Leiste steht", Symbole.Raster, Farben.Tinte, anpassen)
            Text("Einstellungen und Updates", style = MaterialTheme.typography.titleLarge)
            ProfilBereich(profil, wartend, profilWaehlen)
            HeimserverBereich(anmeldung, wartend, abmelden)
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
