package at.lukas.sbhome.ui

import at.lukas.sbhome.core.daten.SammlungSpeicher
import at.lukas.sbhome.core.daten.SammlungLogik
import at.lukas.sbhome.core.daten.Sammlung
import at.lukas.sbhome.core.ui.ZIEL_SUCHE
import at.lukas.sbhome.core.ui.NeuKnopf
import java.time.LocalDate
import kotlinx.coroutines.delay
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import at.lukas.sbhome.core.daten.PinnwandSpeicher
import at.lukas.sbhome.core.ui.PinnwandZugang
import at.lukas.sbhome.core.ui.LocalPinnwand
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.heightIn
import at.lukas.sbhome.alleModule
import at.lukas.sbhome.alleZeitquellen
import at.lukas.sbhome.core.daten.ZeitQuellen
import at.lukas.sbhome.core.ui.LocalModulOeffnen
import androidx.compose.runtime.remember
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.SbHomeTheme
import at.lukas.sbhome.core.ui.ThemaWahl
import at.lukas.sbhome.core.ui.UmschlagWahl
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.core.ui.Kopf
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import at.lukas.sbhome.core.ui.LocalGanzeBreite
import at.lukas.sbhome.core.ui.LocalSticker
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.ui.semantics.Role
import at.lukas.sbhome.core.ui.PasswortFalschStreifen
import at.lukas.sbhome.core.daten.AnmeldeStand
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.launch
import at.lukas.sbhome.core.daten.Profil
import at.lukas.sbhome.core.daten.anordnen

/** Ein Modul und optional eine Stelle darin, z. B. aus einer Benachrichtigung. */
data class Ziel(val modul: String, val seite: String? = null)

private const val HEUTE = "heute"
private const val PINNWAND_BLATT = "pinnwand"
private const val SUCHE = "suche"
private const val SAMMLUNG = "sammlung"
private const val EINSTELLUNGEN = "einstellungen"
private const val ANPASSEN = "anpassen"
private const val KALENDER = "kalender"
private const val ANMELDEN = "anmelden"

/** Wurzel der App: das Heft mit einem Blatt für Heute und jedes Modul, erreichbar über die Laschen rechts. */
@Composable
fun SbHomeApp(ziel: Ziel? = null, zielErledigt: () -> Unit = {}) {
    val updates: UpdateViewModel = viewModel()
    LaunchedEffect(Unit) { updates.beimStart() }
    val profile: ProfilViewModel = viewModel()
    val profilStand by profile.stand.collectAsStateWithLifecycle()
    val auswahl by profile.auswahl.collectAsStateWithLifecycle()
    val anmeldung by profile.anmeldung.collectAsStateWithLifecycle()
    val anmeldungFragen by profile.anmeldungFragen.collectAsStateWithLifecycle()
    val sticker by profile.sticker.collectAsStateWithLifecycle()
    val versuch by profile.versuch.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val heimserver by HeimserverAbgleich.zustand.collectAsStateWithLifecycle()
    val wartend by Warteschlange.von(context).anzahl.collectAsStateWithLifecycle()
    // Wartet noch etwas vom letzten Mal, gleich beim Start versuchen.
    LaunchedEffect(Unit) { if (Warteschlange.von(context).anzahl.value > 0) HeimserverAbgleich.abgleichen(context) }
    // Alle eingebauten Module; was davon zu sehen ist, bestimmt die Auswahl des Profils.
    val module = alleModule.filter { it.sichtbar }
    val anordnung = (auswahl ?: ModulAuswahl()).anordnen(module.map { it.id })
    val laschen = anordnung.laschen.mapNotNull { id -> module.firstOrNull { it.id == id } }
    // Einträge mit Datum (z. B. To-dos im Kalender) nur von Modulen, die das Profil zeigt.
    val zeitquellen = remember { alleZeitquellen(context.applicationContext) }
    val eingeblendet = anordnung.laschen.toSet()
    LaunchedEffect(eingeblendet) { ZeitQuellen.setzen(zeitquellen.filter { it.modul in eingeblendet }) }
    // Das aufgeschlagene Blatt: Heute oder ein Modul. Ein Sprung darf auch zu einem ausgeblendeten führen.
    var bereich by rememberSaveable { mutableStateOf(HEUTE) }
    var bereichZiel by rememberSaveable { mutableStateOf<String?>(null) }
    // Eine Seite der Hülle über dem Blatt (Einstellungen, Module anordnen, Anmeldung)
    var seite by rememberSaveable { mutableStateOf<String?>(null) }
    var modulEinstellungen by rememberSaveable { mutableStateOf(false) }
    var laschenOffen by rememberSaveable { mutableStateOf(true) }
    val modul = module.firstOrNull { it.id == bereich }
    var ganzeBreite by remember { mutableStateOf(false) }
    val setzeBreite: (Boolean) -> Unit = remember { { ganzeBreite = it } }
    var suchtext by rememberSaveable { mutableStateOf("") }
    var offeneSammlung by rememberSaveable { mutableStateOf<String?>(null) }
    var neuOffen by rememberSaveable { mutableStateOf(false) }
    // Wo man vor den Sprüngen war; „Zurück“ geht Schritt für Schritt wieder dorthin.
    var weg by rememberSaveable { mutableStateOf(emptyList<String>()) }
    fun zeigen(id: String, stelle: String?) {
        bereich = id
        bereichZiel = stelle
        seite = null
        modulEinstellungen = false
        neuOffen = false
    }
    // Eine Lasche ist ein neuer Anfang, ein Sprung merkt sich, woher er kam.
    val aufschlagen: (String) -> Unit = { weg = emptyList(); zeigen(it, null) }
    val oeffnen: (String, String?) -> Unit = { id, stelle ->
        if (id != bereich) weg = weg + bereich
        zeigen(id, stelle)
    }
    val zurueck = {
        val ziel = weg.lastOrNull() ?: HEUTE
        weg = weg.dropLast(1)
        zeigen(ziel, null)
    }
    val schliessen = { seite = if (seite == ANPASSEN) EINSTELLUNGEN else null }
    // Zurück führt nach einem Sprung dorthin, wo man war, sonst nach Heute und von dort aus der App. Was tiefer liegt, meldet sich später an und gewinnt.
    BackHandler(enabled = bereich != HEUTE) { zurueck() }
    BackHandler(enabled = modulEinstellungen) { modulEinstellungen = false }
    LaunchedEffect(ziel) {
        if (ziel != null && module.any { it.id == ziel.modul }) {
            oeffnen(ziel.modul, ziel.seite)
            zielErledigt()
        }
    }

    SbHomeTheme {
        val profil = when (val p = profilStand) {
            ProfilStand.Laedt -> return@SbHomeTheme
            ProfilStand.Offen -> {
                Umschlag { ProfilFrage(profile::waehlen) }
                return@SbHomeTheme
            }
            is ProfilStand.Gewaehlt -> p.profil
        }
        val stand = anmeldung
        if (auswahl == null || stand == null) return@SbHomeTheme
        val passwortFalsch = stand is AnmeldeStand.PasswortFalsch
        // Einmal nach der Profilfrage: das Passwort für den Heimserver, überspringbar.
        if (anmeldungFragen) {
            Umschlag {
                AnmeldeSeite(Modifier, profil, versuch.laeuft, versuch.fehler, erneut = false, anmelden = { profile.anmelden(it) {} }, spaeter = profile::ueberspringen, zurueck = null)
            }
            return@SbHomeTheme
        }
        val pinnwand = remember { PinnwandSpeicher.von(context) }
        val pins by pinnwand.pins.collectAsStateWithLifecycle()
        val sammlungSpeicher = remember { SammlungSpeicher.von(context) }
        val sammlungen by sammlungSpeicher.alle.collectAsStateWithLifecycle()
        LaunchedEffect(Unit) { pinnwand.laden(); sammlungSpeicher.laden() }
        var rueckgaengig by remember { mutableStateOf<Ruecknahme?>(null) }
        val partner = Profil.entries.first { it != profil }.anzeige
        val zeigeSammlung: (Sammlung) -> Unit = { offeneSammlung = it.id; oeffnen(SAMMLUNG, null) }
        val sammlungWeg: (Sammlung) -> Unit = { s ->
            scope.launch { sammlungSpeicher.abnehmen(s.id) }
            rueckgaengig = Ruecknahme("Sammlung abgenommen") { scope.launch { sammlungSpeicher.zurueckholen(s) } }
        }
        CompositionLocalProvider(
            LocalPinnwand provides PinnwandZugang(
                haengt = { m, e -> pins.any { it.modul == m && it.eintrag == e } },
                setzen = { m, e, an -> scope.launch { pinnwand.setzen(m, e, an) } },
            ),
            LocalSticker provides sticker,
            LocalGanzeBreite provides setzeBreite,
            LocalAnmelden provides { seite = ANMELDEN },
            LocalModulOeffnen provides { id, stelle -> if (module.any { it.id == id }) oeffnen(id, stelle) },
        ) {
            // Karten aller Module für „Heute“; das hält auch ihre ViewModels ab dem Start bereit.
            // Ausgeblendete Module zeigen keine Karten.
            val karten = laschen.flatMap { key(it.id) { it.heuteKarten() } }
            HeftRahmen(
                laschen = listOf(Lasche(HEUTE, "Heute", Symbole.Sonne, Farben.LascheAllgemein), Lasche(PINNWAND_BLATT, "Pinnwand", Symbole.Pin, Farben.LascheAllgemein)) +
                    laschen.map { key(it.id) { Lasche(it.id, it.titel, it.symbol, it.flaeche, it.laschenZahl()) } },
                allgemein = 2,
                aktiv = bereich,
                offen = laschenOffen,
                klappen = { laschenOffen = it },
                waehlen = aufschlagen,
                // Im Modul dessen Einstellungen, sonst die der App.
                einstellungen = { if (seite == null && modul?.hatEinstellungen == true) modulEinstellungen = true else seite = seite ?: EINSTELLUNGEN },
                suche = if (bereich == SUCHE && seite == null) null else ({ suchtext = ""; oeffnen(SUCHE, null) }),
                ganz = ganzeBreite,
            ) {
                Box(Modifier.fillMaxSize()) {
                    BackHandler(enabled = seite != null, onBack = schliessen)
                    when {
                        seite == ANMELDEN -> AnmeldeSeite(
                            Modifier, profil, versuch.laeuft, versuch.fehler, erneut = passwortFalsch,
                            anmelden = { profile.anmelden(it) { seite = null } },
                            spaeter = { seite = null },
                            zurueck = { seite = null },
                        )
                        seite == ANPASSEN -> ModuleAnpassenSeite(
                            Modifier, profil, module, anordnung,
                            aendern = {
                                if (bereich in it.aus) { bereich = HEUTE; bereichZiel = null }
                                profile.modulAuswahl(it)
                            },
                            fertig = schliessen,
                        )
                        seite == EINSTELLUNGEN -> EinstellungenSeite(
                            Modifier, updates, profil, wartend, profile::waehlen, stand, profile::abmelden, sticker, profile::stickerSetzen, profile::aussehen,
                            anordnen = { seite = ANPASSEN }, zurueck = schliessen,
                        )
                        modul != null && modulEinstellungen -> modul.Einstellungen(Modifier) { modulEinstellungen = false }
                        modul != null -> key(modul.id) { modul.Seite(Modifier, bereichZiel, zurueck) }
                        bereich == SUCHE -> SuchSeite(
                            // Wer aus einem Modul kommt, sieht dessen Treffer zuerst.
                            module = laschen.sortedByDescending { it.id == weg.lastOrNull() },
                            text = suchtext,
                            schreiben = { suchtext = it },
                            sammlungen = sammlungen,
                            aufhaengen = { frage -> scope.launch { zeigeSammlung(sammlungSpeicher.anlegen(frage)) } },
                            sammlungOeffnen = zeigeSammlung,
                            oeffne = { id, stelle -> oeffnen(id, stelle) },
                            genauer = { oeffnen(it.id, ZIEL_SUCHE + suchtext.trim()) },
                            zurueck = zurueck,
                        )
                        bereich == SAMMLUNG -> {
                            val s = sammlungen.firstOrNull { it.id == offeneSammlung }
                            // Abgenommen, vielleicht am anderen Handy: weiter zur Pinnwand
                            if (s == null) LaunchedEffect(Unit) { aufschlagen(PINNWAND_BLATT) }
                            else SammlungSeite(
                                s, ueberallSuchen(laschen, s.frage, s.aus), partner,
                                oeffne = { id, stelle -> oeffnen(id, stelle) },
                                herausnehmen = { id, t ->
                                    val k = SammlungLogik.schluessel(id, t.eintrag)
                                    scope.launch { sammlungSpeicher.aendern(s.id) { it.copy(aus = it.aus + k) } }
                                    rueckgaengig = Ruecknahme("Aus der Sammlung genommen") { scope.launch { sammlungSpeicher.aendern(s.id) { it.copy(aus = it.aus - k) } } }
                                },
                                umbenennen = { n -> scope.launch { sammlungSpeicher.aendern(s.id) { it.copy(name = n) } } },
                                teilen = { an -> scope.launch { sammlungSpeicher.aendern(s.id) { it.copy(geteilt = an) } } },
                                abnehmen = { sammlungWeg(s) },
                                zurueck = zurueck,
                            )
                        }
                        bereich == PINNWAND_BLATT -> {
                            val platz = pins.withIndex().associate { (i, p) -> (p.modul to p.eintrag) to i }
                            PinnwandSeite(
                                karten = laschen.flatMap { m -> key(m.id) { m.pinnKarten().map { AnDerWand(m, it) } } },
                                zettel = laschen.flatMap { m ->
                                    key(m.id) { m.pinnZettel(pins.filter { it.modul == m.id }.map { it.eintrag }.toSet()).map { AnDerWand(m, it) } }
                                }.sortedBy { platz[it.modul.id to it.was.eintrag] },
                                oeffne = { id, stelle -> oeffnen(id, stelle) },
                                abnehmen = { id, eintrag ->
                                    scope.launch { pinnwand.setzen(id, eintrag, false) }
                                    rueckgaengig = Ruecknahme("Von der Pinnwand genommen") { scope.launch { pinnwand.setzen(id, eintrag, true) } }
                                },
                                sammlungen = sammlungen.map { s -> key(s.id) { s to ueberallSuchen(laschen, s.frage, s.aus) } },
                                sammlungOeffnen = zeigeSammlung,
                                sammlungAbnehmen = sammlungWeg,
                            )
                        }
                        else -> HeuteSeite(
                            karten = karten,
                            oeffne = { oeffnen(it.modul, it.ziel) },
                            kalenderAn = KALENDER in eingeblendet,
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
                            },
                        )
                    }
                    val anWand = bereich == PINNWAND_BLATT
                    if (seite == null && (bereich == HEUTE || anWand)) {
                        val arten = laschen.mapNotNull { m -> key(m.id) { m.neuArt() }?.let { m to it } }
                        if (arten.isNotEmpty()) NeuKnopf("Neu", Farben.TodoHell) { neuOffen = true }
                        if (neuOffen) {
                            NeuBlatt(
                                arten, tag = if (anWand) null else LocalDate.now(),
                                speichern = { m, art, text, ort, angelegt ->
                                    scope.launch {
                                        val e = art.anlegen(text, ort)
                                        if (e.angelegt) angelegt()
                                        val eintrag = e.eintrag
                                        if (anWand && eintrag != null) pinnwand.setzen(m.id, eintrag, true)
                                        if (e.oeffnen) oeffnen(m.id, null)
                                    }
                                },
                                schliessen = { neuOffen = false },
                            )
                        }
                    }
                    rueckgaengig?.let { r -> RueckgaengigLeiste(r, Modifier.align(Alignment.BottomStart)) { rueckgaengig = null } }
                }
            }
        }
        UpdateDialoge(updates)
    }
}

/** Was sich gerade noch zurücknehmen lässt. */
private class Ruecknahme(val text: String, val zurueck: () -> Unit)

/** Kurz unten auf dem Blatt, neben dem Platz für „Neu“. */
@Composable
private fun RueckgaengigLeiste(r: Ruecknahme, modifier: Modifier, weg: () -> Unit) {
    LaunchedEffect(r) { delay(6000); weg() }
    Row(
        modifier.padding(start = 12.dp, end = 88.dp, bottom = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Farben.Leiste).heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(r.text, color = Farben.AufDunkel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = { r.zurueck(); weg() }) { Text("Rückgängig", color = Farben.TodoHell) }
    }
}

/** Einstellungen der ganzen App. Was nur ein Modul betrifft, steht in dessen eigenen Einstellungen. */
@Composable
private fun EinstellungenSeite(
    modifier: Modifier,
    updates: UpdateViewModel,
    profil: Profil,
    wartend: Int,
    profilWaehlen: (Profil) -> Unit,
    anmeldung: AnmeldeStand,
    abmelden: () -> Unit,
    sticker: Boolean,
    stickerSetzen: (Boolean) -> Unit,
    aussehen: (ThemaWahl, UmschlagWahl) -> Unit,
    anordnen: () -> Unit,
    zurueck: () -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        Kopf("Einstellungen", zurueck = zurueck)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ProfilBereich(profil, wartend, profilWaehlen)
            HorizontalDivider(color = Farben.Linie)
            Row(
                Modifier.fillMaxWidth().clickable(onClickLabel = "Öffnen", onClick = anordnen).heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Module anordnen", style = MaterialTheme.typography.titleMedium)
                    Text("Reihenfolge der Laschen, ein- und ausblenden", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
                }
                Icon(Symbole.Zurueck, contentDescription = null, tint = Farben.TextLeise, modifier = Modifier.rotate(180f))
            }
            HorizontalDivider(color = Farben.Linie)
            AussehenBereich(profil, aussehen)
            Row(
                Modifier.fillMaxWidth().toggleable(sticker, role = Role.Switch, onValueChange = stickerSetzen).heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Sticker beim Abhaken", style = MaterialTheme.typography.titleMedium)
                    Text("Aus zeigt ein einfaches Häkchen", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
                }
                Switch(checked = sticker, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = Farben.Tinte))
            }
            HorizontalDivider(color = Farben.Linie)
            HeimserverBereich(anmeldung, wartend, abmelden)
            HorizontalDivider(color = Farben.Linie)
            UpdateBereich(updates)
        }
    }
}
