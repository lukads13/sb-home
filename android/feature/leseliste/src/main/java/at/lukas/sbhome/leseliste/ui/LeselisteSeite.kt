package at.lukas.sbhome.leseliste.ui

import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.HeimserverLeiste
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.MenueEintrag
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.core.daten.Profil
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import at.lukas.sbhome.leseliste.ArtikelInfo
import at.lukas.sbhome.leseliste.Bereich
import at.lukas.sbhome.leseliste.VideoLogik
import at.lukas.sbhome.leseliste.VideoQuelle
import at.lukas.sbhome.leseliste.VideoStand
import at.lukas.sbhome.leseliste.Eintrag
import at.lukas.sbhome.leseliste.LeseLogik
import at.lukas.sbhome.leseliste.Notiz
import at.lukas.sbhome.leseliste.Sortierung
import at.lukas.sbhome.leseliste.Status
import at.lukas.sbhome.leseliste.Treffer
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import at.lukas.sbhome.leseliste.Wann
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.TextFieldValue

/** Das Modul Bibliothek: Anmeldung beim ersten Mal, danach Lesen und Videos, Leseansicht und Notizen. */
@Composable
fun LeselisteSeite(modifier: Modifier, vm: LeselisteViewModel, zurueck: () -> Unit) {
    val z = vm.zustand.collectAsStateWithLifecycle().value
    var abmeldenFragen by remember { mutableStateOf(false) }
    if (abmeldenFragen) {
        AbmeldenFrage(z.wartend, ja = { abmeldenFragen = false; vm.abmelden() }, nein = { abmeldenFragen = false })
    }
    val video = z.offenesVideo?.let { id -> z.eintraege.firstOrNull { it.id == id } }
    if (video != null) {
        val context = LocalContext.current
        VideoSeite(
            modifier = modifier,
            e = video,
            start = z.videoStart,
            notiz = z.notizen[video.id],
            standMerken = { s -> vm.videoStandMerken(video.id, s) },
            notizSpeichern = { zitate, gedanke -> vm.notizSpeichern(video.id, zitate, gedanke) },
            notizTeilen = { n -> teilen(context, LeseLogik.alsMarkdown(video, n)) },
            fertigGeschaut = { vm.fertigGeschaut(video) },
            schliessen = vm::videoSchliessen,
        )
        return
    }
    val offen = z.offenerEintrag?.let { id -> z.eintraege.firstOrNull { it.id == id } }
    if (offen != null) {
        BackHandler { vm.lesenSchliessen() }
        LeseAnsicht(modifier, z, offen, vm)
        return
    }
    BackHandler(enabled = z.ansicht == LeseAnsichtArt.Notizen) { vm.ansicht(LeseAnsichtArt.Liste) }
    BackHandler(enabled = z.suche != null) { vm.sucheSchliessen() }
    BackHandler(enabled = z.auswahl != null) { vm.auswahlEnde() }
    Column(modifier.fillMaxSize().background(Farben.Weiss)) {
        when {
            z.auswahl != null -> AuswahlKopf(
                anzahl = z.auswahl.size,
                alleGewaehlt = LeseLogik.filtern(z.eintraege, z.status, z.kategorie, z.sortierung, z.bereich).let { l -> l.isNotEmpty() && z.auswahl.containsAll(l.map { it.id }) },
                alle = { vm.auswahlAlle(LeseLogik.filtern(z.eintraege, z.status, z.kategorie, z.sortierung, z.bereich).map { it.id }) },
                schliessen = vm::auswahlEnde,
            )
            z.suche != null -> SuchKopf(z.suche, vm::suchen, vm::sucheSchliessen)
            else -> LeseKopf(z, zurueck, vm::ansicht, vm::sortierung, vm::sucheOeffnen, vm::auswahlStarten, abmelden = { abmeldenFragen = true })
        }
        AbgleichLeiste(z, vm::abgleichen)
        Box(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize()) {
                when {
                    !z.kontoGeprueft -> Unit
                    z.profil == null -> Anmeldung(z, vm::anmelden)
                    z.suche != null -> SuchListe(z, vm)
                    z.ansicht == LeseAnsichtArt.Notizen -> NotizenSeite(z, vm)
                    else -> Liste(z, vm)
                }
            }
            z.rueckgaengig?.let { r ->
                RueckgaengigHinweis(r.text, vm::rueckgaengig, vm::hinweisWeg, Modifier.align(Alignment.BottomCenter))
            }
            val frage = z.fertigFrage?.let { id -> z.eintraege.firstOrNull { it.id == id } }
            if (frage != null && z.rueckgaengig == null) {
                FertigFrage(frage, ja = { vm.fertigGeschaut(frage) }, nein = vm::fertigFrageWeg, modifier = Modifier.align(Alignment.BottomCenter))
            }
        }
    }
    z.videoNotiz?.let { id -> z.eintraege.firstOrNull { it.id == id } }?.let { e ->
        val context = LocalContext.current
        NotizBearbeiten(
            e = e,
            notiz = z.notizen[e.id],
            video = true,
            zeitVorschlag = z.videoStaende[e.id]?.sekunden ?: 0.0,
            speichern = { zitate, gedanke -> vm.notizSpeichern(e.id, zitate, gedanke) },
            teilen = { n -> teilen(context, LeseLogik.alsMarkdown(e, n)) },
            schliessen = { vm.videoNotiz(null) },
        )
    }
}

/** Nach einem Video außerhalb der App: einmal fragen, ob es fertig ist. */
@Composable
private fun FertigFrage(e: Eintrag, ja: () -> Unit, nein: () -> Unit, modifier: Modifier) {
    Column(
        modifier
            .padding(12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Farben.Tinte)
            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
    ) {
        Text("Fertig geschaut?", color = Farben.Weiss, style = MaterialTheme.typography.titleMedium)
        Text(
            LeseLogik.anzeigeTitel(e),
            color = Farben.TinteGedaempft,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp, end = 8.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = nein) { Text("Noch nicht", color = Farben.TinteGedaempft) }
            TextButton(onClick = ja) { Text("Ja, fertig", color = Color(0xFFE7B8E1)) }
        }
    }
}

@Composable
private fun AuswahlKopf(anzahl: Int, alleGewaehlt: Boolean, alle: () -> Unit, schliessen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Farben.Tinte)
            .statusBarsPadding()
            .heightIn(min = 56.dp)
            .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = schliessen) { Icon(Symbole.Zurueck, contentDescription = "Auswahl beenden", tint = Farben.Weiss) }
        Text(
            if (anzahl == 1) "1 ausgewählt" else "$anzahl ausgewählt",
            style = MaterialTheme.typography.titleLarge,
            color = Farben.Weiss,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = alle) {
            Text(if (alleGewaehlt) "Keine" else "Alle", color = Farben.Weiss, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Schmaler Hinweis unten nach einer Sammeländerung, verschwindet nach ein paar Sekunden. */
@Composable
private fun RueckgaengigHinweis(text: String, rueckgaengig: () -> Unit, weg: () -> Unit, modifier: Modifier) {
    LaunchedEffect(text) {
        kotlinx.coroutines.delay(6000)
        weg()
    }
    Row(
        modifier
            .padding(12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Farben.Tinte)
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = Farben.Weiss, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = rueckgaengig) { Text("Rückgängig", color = Color(0xFFE7B8E1)) }
    }
}

@Composable
private fun LeseKopf(
    z: LeseZustand,
    zurueck: () -> Unit,
    ansicht: (LeseAnsichtArt) -> Unit,
    sortieren: (Sortierung) -> Unit,
    sucheOeffnen: () -> Unit,
    auswaehlen: () -> Unit,
    abmelden: () -> Unit,
) {
    val notizen = z.ansicht == LeseAnsichtArt.Notizen
    Kopf(
        titel = if (notizen) "Notizen" else "Bibliothek",
        unter = if (z.profil != null && z.eintraege.isNotEmpty()) "${z.eintraege.size} Einträge von ${z.profil.anzeige}" else null,
        zurueck = { if (notizen) ansicht(LeseAnsichtArt.Liste) else zurueck() },
        menue = if (z.profil != null && !notizen) {
            Sortierung.entries.map { s -> MenueEintrag(s.text, haken = s == z.sortierung) { sortieren(s) } } +
                MenueEintrag("Mehrere auswählen") { auswaehlen() }
        } else emptyList(),
    ) {
        if (z.profil != null && !notizen) {
            IconButton(onClick = sucheOeffnen) { Icon(Lupe, contentDescription = "Suchen", tint = Farben.Weiss) }
        }
        if (z.profil != null) {
            TextButton(onClick = { ansicht(if (notizen) LeseAnsichtArt.Liste else LeseAnsichtArt.Notizen) }) {
                Text(if (notizen) "Zur Liste" else "Notizen", color = Farben.Weiss, style = MaterialTheme.typography.labelLarge)
            }
            TextButton(onClick = abmelden) {
                Text("Abmelden", color = Farben.TinteGedaempft, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Lupe als Strich-Symbol wie in core (dort gibt es noch keine). */
private val Lupe: ImageVector = ImageVector.Builder("Lupe", 24.dp, 24.dp, 24f, 24f).apply {
    addPath(
        pathData = addPathNodes("M4.5 11a6.5 6.5 0 1 0 13 0a6.5 6.5 0 1 0-13 0M16 16l4.5 4.5"),
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round,
    )
}.build()

@Composable
private fun SuchKopf(text: String, suchen: (String) -> Unit, schliessen: () -> Unit) {
    val fokus = remember { FocusRequester() }
    LaunchedEffect(Unit) { fokus.requestFocus() }
    Row(
        Modifier
            .fillMaxWidth()
            .background(Farben.Tinte)
            .statusBarsPadding()
            .heightIn(min = 56.dp)
            .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = schliessen) { Icon(Symbole.Zurueck, contentDescription = "Suche schließen", tint = Farben.Weiss) }
        Row(
            Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(Color(0xFF24345A)).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Lupe, contentDescription = null, tint = Farben.TinteGedaempft, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Box(Modifier.weight(1f)) {
                if (text.isEmpty()) Text("Titel, Quelle, Notizen", color = Farben.TinteGedaempft, style = MaterialTheme.typography.bodyLarge)
                BasicTextField(
                    value = text,
                    onValueChange = suchen,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Farben.Weiss),
                    cursorBrush = SolidColor(Farben.Weiss),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {}),
                    modifier = Modifier.fillMaxWidth().focusRequester(fokus),
                )
            }
            if (text.isNotEmpty()) {
                TextButton(onClick = { suchen("") }) { Text("Leeren", color = Farben.TinteGedaempft) }
            }
        }
    }
}

@Composable
private fun SuchListe(z: LeseZustand, vm: LeselisteViewModel) {
    val frage = z.suche.orEmpty()
    val treffer = LeseLogik.suchen(z.eintraege, z.notizen, z.artikelTreffer, frage, z.sortierung)
    val erlaubnis = rememberErinnerungsErlaubnis()
    var kategorieFuer by remember { mutableStateOf<Eintrag?>(null) }
    var loeschenFuer by remember { mutableStateOf<Eintrag?>(null) }
    loeschenFuer?.let { e -> LoeschenFrage(e, ja = { loeschenFuer = null; vm.loeschen(e) }, nein = { loeschenFuer = null }) }
    kategorieFuer?.let { e ->
        KategorieAuswahl(
            kategorien = z.kategorien,
            titel = "Kategorie ändern", eintraege = emptyList(), mitAlle = false, gewaehlt = e.kategorie,
            waehlen = { k -> if (k != null) vm.kategorieAendern(e, k); kategorieFuer = null },
            schliessen = { kategorieFuer = null },
        )
    }
    if (frage.isBlank()) {
        Text(
            "Gesucht wird unter Lesen und Videos in allen Reitern: Titel, Quelle, Adresse, Kategorie, deine Notizen und gespeicherte Artikel.",
            style = MaterialTheme.typography.bodyLarge, color = Farben.TextLeise, modifier = Modifier.padding(20.dp),
        )
        return
    }
    Text(
        if (treffer.size == 1) "1 Treffer" else "${treffer.size} Treffer",
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 4.dp),
    )
    if (treffer.isEmpty()) {
        Text("Nichts gefunden.", style = MaterialTheme.typography.bodyLarge, color = Farben.TextLeise, modifier = Modifier.padding(20.dp))
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(treffer, key = { it.eintrag.id }) { t ->
            val e = t.eintrag
            EintragZeile(
                e = e,
                hatNotiz = z.notizen[e.id]?.let { it.zitate.isNotEmpty() || it.gedanke.isNotBlank() } == true,
                info = z.artikelInfos[e.id],
                videoStand = z.videoStaende[e.id],
                lesen = { vm.lesen(e) },
                status = { s, wann -> if (s == Status.Wiedervorlage) erlaubnis(); vm.statusAendern(e, s, wann) },
                kategorieAendern = { kategorieFuer = e },
                loeschen = { loeschenFuer = e },
                aktionen = zeilenAktionen(e, vm),
                zusatz = trefferHinweis(t),
            )
            HorizontalDivider(color = Farben.Linie, modifier = Modifier.padding(start = 20.dp))
        }
    }
}

private fun trefferHinweis(t: Treffer): String = buildString {
    append("in „").append(LeseLogik.bereichVon(t.eintrag).text).append(" › ").append(LeseLogik.anzeigeStatus(t.eintrag)).append("“")
    if (t.imArtikel) append(", Treffer im Artikel")
    t.notizAusschnitt?.let { append("\nNotiz: ").append(it) }
}

@Composable
private fun LoeschenFrage(e: Eintrag, ja: () -> Unit, nein: () -> Unit) {
    AlertDialog(
        onDismissRequest = nein,
        title = { Text("Eintrag löschen?") },
        text = { Text("„${LeseLogik.anzeigeTitel(e)}“ verschwindet aus der Bibliothek, am Handy und am Heimserver, mit seiner Notiz.") },
        confirmButton = { TextButton(onClick = ja) { Text("Löschen") } },
        dismissButton = { TextButton(onClick = nein) { Text("Abbrechen") } },
    )
}

@Composable
private fun AbmeldenFrage(wartend: Int, ja: () -> Unit, nein: () -> Unit) {
    AlertDialog(
        onDismissRequest = nein,
        title = { Text("Von der Bibliothek abmelden?") },
        text = {
            Text(
                if (wartend > 0) "$wartend Änderungen sind noch nicht beim Heimserver und gehen dabei verloren. Die Liste am Handy wird geleert."
                else "Die Liste am Handy wird geleert. Am Heimserver bleibt alles erhalten.",
            )
        },
        confirmButton = { TextButton(onClick = ja) { Text("Abmelden") } },
        dismissButton = { TextButton(onClick = nein) { Text("Abbrechen") } },
    )
}

@Composable
private fun AbgleichLeiste(z: LeseZustand, nochmal: () -> Unit) {
    if (z.profil == null) return
    HeimserverLeiste(
        laeuft = z.abgleich == Abgleich.Laeuft,
        nichtErreichbar = z.abgleich == Abgleich.Offline,
        wartend = z.wartend,
        nochmal = nochmal,
        farbe = Farben.Leseliste,
    )
}

@Composable
private fun Anmeldung(z: LeseZustand, anmelden: (Profil, String) -> Unit) {
    var profil by rememberSaveable { mutableStateOf(Profil.Lukas) }
    var passwort by remember { mutableStateOf("") }
    if (z.anmeldungLaeuft) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Farben.Leseliste)
    z.anmeldeFehler?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = Farben.Tinte, modifier = Modifier.fillMaxWidth().background(Farben.Warnung).padding(horizontal = 20.dp, vertical = 10.dp))
    }
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Wessen Handy ist das?", style = MaterialTheme.typography.titleLarge)
        Text(
            "Die Bibliothek liegt am Heimserver und als Kopie am Handy. Gib das Passwort deines Profils einmal ein, die App merkt es sich verschlüsselt.",
            style = MaterialTheme.typography.bodyLarge,
            color = Farben.TextLeise,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Profil.entries.forEach { p ->
                FilterChip(selected = p == profil, onClick = { profil = p }, label = { Text(p.anzeige) }, colors = chipFarben())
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
            enabled = passwort.isNotBlank() && !z.anmeldungLaeuft,
            colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte),
        ) { Text("Anmelden") }
    }
}

/** Fragt einmal nach der Erlaubnis für Benachrichtigungen (ab Android 13), damit Wiedervorlagen erinnern können. */
@Composable
private fun rememberErinnerungsErlaubnis(): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/** Auswahl oben in der Liste: Lesen oder Videos, mit der Anzahl je Bereich. */
@Composable
private fun BereichWahl(z: LeseZustand, waehlen: (Bereich) -> Unit) {
    var offen by remember { mutableStateOf(false) }
    val anzahl = z.eintraege.groupingBy { LeseLogik.bereichVon(it) }.eachCount()
    Box(Modifier.padding(start = 8.dp, top = 4.dp)) {
        TextButton(onClick = { offen = true }) {
            Text(z.bereich.text, style = MaterialTheme.typography.titleLarge, color = Farben.Tinte)
            Icon(Symbole.Runter, contentDescription = "Bereich wählen", tint = Farben.Tinte, modifier = Modifier.padding(start = 4.dp).size(20.dp))
        }
        DropdownMenu(expanded = offen, onDismissRequest = { offen = false }) {
            Bereich.entries.forEach { b ->
                DropdownMenuItem(
                    text = {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(b.text, fontWeight = if (b == z.bereich) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                            Text("${anzahl[b] ?: 0}", color = Farben.TextLeise, modifier = Modifier.padding(start = 24.dp))
                        }
                    },
                    onClick = { offen = false; waehlen(b) },
                )
            }
        }
    }
}

@Composable
private fun ColumnScope.Liste(z: LeseZustand, vm: LeselisteViewModel) {
    val anzahl = LeseLogik.anzahlJeStatus(z.eintraege, z.kategorie, z.bereich)
    val sichtbar = LeseLogik.filtern(z.eintraege, z.status, z.kategorie, z.sortierung, z.bereich)
    val erlaubnis = rememberErinnerungsErlaubnis()
    var kategorieFuer by remember { mutableStateOf<Eintrag?>(null) }
    var loeschenFuer by remember { mutableStateOf<Eintrag?>(null) }
    loeschenFuer?.let { e ->
        LoeschenFrage(e, ja = { loeschenFuer = null; vm.loeschen(e) }, nein = { loeschenFuer = null })
    }

    BereichWahl(z, vm::bereich)
    PrimaryTabRow(selectedTabIndex = z.bereich.reiter.indexOf(z.status).coerceAtLeast(0), containerColor = Farben.Weiss, contentColor = Farben.Tinte) {
        z.bereich.reiter.forEach { s ->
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
            kategorien = z.kategorien,
            titel = "Kategorie zeigen",
            eintraege = z.eintraege.filter { LeseLogik.bereichVon(it) == z.bereich && LeseLogik.anzeigeStatus(it) == z.status.text },
            mitAlle = true,
            gewaehlt = z.kategorie,
            waehlen = { vm.kategorie(it); auswahlOffen = false },
            schliessen = { auswahlOffen = false },
        )
    }
    kategorieFuer?.let { e ->
        KategorieAuswahl(
            kategorien = z.kategorien,
            titel = "Kategorie ändern",
            eintraege = emptyList(),
            mitAlle = false,
            gewaehlt = e.kategorie,
            waehlen = { k -> if (k != null) vm.kategorieAendern(e, k); kategorieFuer = null },
            schliessen = { kategorieFuer = null },
        )
    }
    HorizontalDivider(color = Farben.Linie)
    if (sichtbar.isEmpty()) {
        Text(
            when {
                z.status != Status.Neu -> "Hier liegt gerade nichts."
                z.bereich == Bereich.Videos -> "Alles gesichtet. Neue Videos kommen über „Teilen → Bibliothek“ aus YouTube, Instagram und anderen Apps dazu."
                else -> "Alles gesichtet. Neue Links kommen über „Teilen → Bibliothek“ aus jeder App dazu."
            },
            style = MaterialTheme.typography.bodyLarge,
            color = Farben.TextLeise,
            modifier = Modifier.padding(20.dp),
        )
    }
    LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
        items(sichtbar, key = { it.id }) { e ->
            EintragZeile(
                e = e,
                hatNotiz = z.notizen[e.id]?.let { it.zitate.isNotEmpty() || it.gedanke.isNotBlank() } == true,
                info = z.artikelInfos[e.id],
                videoStand = z.videoStaende[e.id],
                lesen = { vm.lesen(e) },
                status = { s, wann ->
                    if (s == Status.Wiedervorlage) erlaubnis()
                    vm.statusAendern(e, s, wann)
                },
                kategorieAendern = { kategorieFuer = e },
                loeschen = { loeschenFuer = e },
                aktionen = zeilenAktionen(e, vm),
                gewaehlt = z.auswahl?.let { e.id in it },
                umschalten = { vm.auswahlUmschalten(e.id) },
                auswahlStarten = { vm.auswahlStarten(e.id) },
            )
            HorizontalDivider(color = Farben.Linie, modifier = Modifier.padding(start = 20.dp))
        }
    }
    if (z.auswahl != null) {
        AuswahlLeiste(
            anzahl = z.auswahl.size,
            bereich = z.bereich,
            kategorien = z.kategorien,
            fertig = { vm.auswahlStatus(z.bereich.fertig) },
            status = { s, wann -> if (s == Status.Wiedervorlage) erlaubnis(); vm.auswahlStatus(s, wann) },
            kategorie = vm::auswahlKategorie,
            loeschen = vm::auswahlLoeschen,
        )
    }
}

/** Leiste unten in der Mehrfachauswahl: Gelesen bzw. Gesehen, Status, Kategorie, Löschen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuswahlLeiste(
    anzahl: Int,
    bereich: Bereich,
    kategorien: List<String>,
    fertig: () -> Unit,
    status: (Status, Wann?) -> Unit,
    kategorie: (String) -> Unit,
    loeschen: () -> Unit,
) {
    var blatt by remember { mutableStateOf<String?>(null) }
    var loeschenFragen by remember { mutableStateOf(false) }
    val an = anzahl > 0
    HorizontalDivider(color = Farben.Linie)
    Row(Modifier.fillMaxWidth().background(Farben.Weiss).navigationBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)) {
        listOf<Pair<String, () -> Unit>>(
            bereich.fertig.text to fertig,
            "Status" to { blatt = "status" },
            "Kategorie" to { blatt = "kategorie" },
            "Löschen" to { loeschenFragen = true },
        ).forEach { (text, aktion) ->
            TextButton(onClick = aktion, enabled = an, modifier = Modifier.weight(1f)) {
                Text(text, color = if (!an) Farben.Linie else if (text == "Löschen") Color(0xFFB3261E) else Farben.Tinte, maxLines = 1)
            }
        }
    }
    if (loeschenFragen) {
        AlertDialog(
            onDismissRequest = { loeschenFragen = false },
            title = { Text("${LeseLogik.anzahlText(anzahl)} löschen?") },
            text = { Text("Am Handy und am Heimserver, samt Notizen. Das lässt sich nicht rückgängig machen.") },
            confirmButton = { TextButton(onClick = { loeschenFragen = false; loeschen() }) { Text("Löschen") } },
            dismissButton = { TextButton(onClick = { loeschenFragen = false }) { Text("Abbrechen") } },
        )
    }
    when (blatt) {
        "kategorie" -> KategorieAuswahl(
            kategorien = kategorien,
            titel = "Kategorie für ${LeseLogik.anzahlText(anzahl)}",
            eintraege = emptyList(), mitAlle = false, gewaehlt = null,
            waehlen = { k -> blatt = null; if (k != null) kategorie(k) },
            schliessen = { blatt = null },
        )
        "status" -> ModalBottomSheet(onDismissRequest = { blatt = null }, containerColor = Farben.Weiss) {
            Text(
                "Status für ${LeseLogik.anzahlText(anzahl)}",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp),
            )
            val zeilen = bereich.reiter.flatMap<Status, Pair<String, () -> Unit>> { s ->
                if (s == Status.Wiedervorlage) Wann.entries.map { w -> "Wiedervorlage: ${w.text}" to { status(Status.Wiedervorlage, w) } }
                else listOf(s.text to { status(s, null) })
            }
            Column(Modifier.padding(bottom = 24.dp)) {
                zeilen.forEach { (text, aktion) ->
                    Text(
                        text,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.fillMaxWidth().clickable { blatt = null; aktion() }.padding(horizontal = 20.dp, vertical = 14.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KategorieAuswahl(
    titel: String,
    kategorien: List<String>,
    eintraege: List<Eintrag>,
    mitAlle: Boolean,
    gewaehlt: String?,
    waehlen: (String?) -> Unit,
    schliessen: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = schliessen, containerColor = Farben.Weiss) {
        Text(titel, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp))
        val zeilen = (if (mitAlle) listOf<String?>(null) else emptyList()) + kategorien
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            items(zeilen) { k ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { waehlen(k) }
                        .background(if (k == gewaehlt) Farben.Auswahl else Farben.Weiss)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(k ?: "Alle", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (mitAlle) {
                        val anzahl = if (k == null) eintraege.size else eintraege.count { it.kategorie == k }
                        Text("$anzahl", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
                    }
                }
            }
        }
    }
}

/** Was eine Zeile zusätzlich zum Status kann: Video öffnen, fertig melden, Notiz, Bereich wechseln. */
private class ZeilenAktionen(
    val ansehen: () -> Unit,
    val videoGeoeffnet: () -> Unit,
    val fertigGeschaut: () -> Unit,
    val notiz: () -> Unit,
    val verschieben: (Bereich) -> Unit,
)

private fun zeilenAktionen(e: Eintrag, vm: LeselisteViewModel) = ZeilenAktionen(
    ansehen = { vm.videoAnsehen(e) },
    videoGeoeffnet = { vm.videoGeoeffnet(e) },
    fertigGeschaut = { vm.fertigGeschaut(e) },
    notiz = { vm.videoNotiz(e.id) },
    verschieben = { b -> vm.verschieben(e, b) },
)

private fun unterzeileMitStand(e: Eintrag): String {
    val teile = mutableListOf(LeseLogik.unterzeile(e))
    if (e.status == Status.Wiedervorlage.text && e.wiedervorlage.isNotBlank()) teile += "wieder am ${LeseLogik.datumText(e.wiedervorlage)}"
    if (e.offen || e.neu) teile += "wartet auf Abgleich"
    return teile.filter { it.isNotEmpty() }.joinToString(", ")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EintragZeile(
    e: Eintrag,
    hatNotiz: Boolean,
    lesen: () -> Unit,
    status: (Status, Wann?) -> Unit,
    kategorieAendern: () -> Unit,
    loeschen: () -> Unit,
    aktionen: ZeilenAktionen,
    zusatz: String? = null,
    info: ArtikelInfo? = null,
    videoStand: VideoStand? = null,
    /** null = keine Auswahl, sonst ob dieser Eintrag gewählt ist. */
    gewaehlt: Boolean? = null,
    umschalten: () -> Unit = {},
    auswahlStarten: (() -> Unit)? = null,
) {
    val uri = LocalUriHandler.current
    val zwischenablage = LocalClipboardManager.current
    var menu by remember { mutableStateOf(false) }
    val video = LeseLogik.bereichVon(e) == Bereich.Videos
    val stand = LeseLogik.anzeigeStatus(e)
    val context = LocalContext.current
    val aussen = { runCatching { uri.openUri(e.url) }; aktionen.videoGeoeffnet() }
    // YouTube, Vimeo und Seiten wie TED laufen in der App; Instagram und TikTok in ihrer eigenen App.
    val videoOeffnen = { if (VideoLogik.quelle(e.url) == VideoQuelle.Extern) aussen() else aktionen.ansehen() }
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (gewaehlt == true) Color(0xFFF3E3F1) else Farben.Weiss)
                .combinedClickable(
                    onClick = {
                        when {
                            gewaehlt != null -> umschalten()
                            video -> videoOeffnen()
                            // Ein Link, der eigentlich ein Video ist, öffnet weiter außerhalb.
                            LeseLogik.istVideo(e.url) -> runCatching { uri.openUri(e.url) }
                            else -> lesen()
                        }
                    },
                    onLongClick = {
                        when {
                            gewaehlt != null -> umschalten()
                            auswahlStarten != null -> auswahlStarten()
                            else -> menu = true
                        }
                    },
                )
                .padding(start = 20.dp, top = 12.dp, bottom = 12.dp, end = if (gewaehlt != null) 20.dp else 0.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (gewaehlt != null) {
                Box(
                    Modifier
                        .padding(top = 2.dp, end = 12.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(if (gewaehlt) Farben.Leseliste else Color.Transparent)
                        .border(2.dp, if (gewaehlt) Farben.Leseliste else Color(0xFF8A94A8), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (gewaehlt) Text("✓", color = Farben.Weiss, style = MaterialTheme.typography.labelMedium)
                }
            } else Box(
                Modifier.padding(top = 7.dp, end = 12.dp).size(8.dp).background(
                    if (video) Farben.Kalender else if (e.art == "Rezept") Farben.Todo else Farben.Leseliste,
                    CircleShape,
                ),
            )
            Column(Modifier.weight(1f)) {
                Text(LeseLogik.anzeigeTitel(e), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(
                    listOfNotNull(unterzeileMitStand(e).ifEmpty { null }, LeseLogik.leseHinweis(info), if (video) VideoLogik.standText(videoStand) else null).joinToString(", ") +
                        (if (hatNotiz) ", mit Notiz" else "") + (zusatz?.let { ", $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = Farben.TextLeise,
                    maxLines = if (zusatz != null) 4 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val anteil = if (video) videoStand?.anteil ?: 0f else info?.fortschritt ?: 0f
                if (anteil > 0.01f) {
                    // dünner Balken: so weit ist der Artikel gelesen
                    Box(Modifier.padding(top = 6.dp).fillMaxWidth(0.5f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Farben.Linie)) {
                        Box(Modifier.fillMaxWidth(anteil.coerceIn(0f, 1f)).height(3.dp).background(Farben.Leseliste))
                    }
                }
            }
            if (gewaehlt == null) {
                TextButton(onClick = { menu = true }) {
                    Text("⋯", style = MaterialTheme.typography.titleLarge, color = Farben.TextLeise)
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (video) {
                DropdownMenuItem(text = { Text("Ansehen") }, onClick = { menu = false; videoOeffnen() })
                if (VideoLogik.quelle(e.url) != VideoQuelle.Extern) {
                    DropdownMenuItem(text = { Text("In der App der Seite öffnen") }, onClick = { menu = false; aussen() })
                }
                DropdownMenuItem(text = { Text("Auf dem Fernseher") }, onClick = { menu = false; aufDemFernseher(context, e.url, videoStand?.sekunden ?: 0.0) })
                DropdownMenuItem(text = { Text("Link kopieren") }, onClick = { menu = false; zwischenablage.setText(AnnotatedString(e.url)) })
                DropdownMenuItem(text = { Text("Notiz") }, onClick = { menu = false; aktionen.notiz() })
            } else {
                DropdownMenuItem(text = { Text("Lesen") }, onClick = { menu = false; lesen() })
                DropdownMenuItem(text = { Text("Original öffnen") }, onClick = { menu = false; runCatching { uri.openUri(e.url) } })
            }
            DropdownMenuItem(text = { Text("Kategorie ändern") }, onClick = { menu = false; kategorieAendern() })
            HorizontalDivider(color = Farben.Linie)
            if (video) {
                if (stand != Status.Neu.text) DropdownMenuItem(text = { Text("Zurück auf „Neu“") }, onClick = { menu = false; status(Status.Neu, null) })
                if (stand != Status.Gesehen.text) DropdownMenuItem(text = { Text("Fertig geschaut") }, onClick = { menu = false; aktionen.fertigGeschaut() })
                if (stand != Status.Weiterverwenden.text) DropdownMenuItem(text = { Text("Nach „Weiterverwenden“") }, onClick = { menu = false; status(Status.Weiterverwenden, null) })
                DropdownMenuItem(text = { Text("Zu „Lesen“ verschieben") }, onClick = { menu = false; aktionen.verschieben(Bereich.Lesen) })
            } else {
                if (stand != Status.Neu.text) DropdownMenuItem(text = { Text("Nach „Neu“") }, onClick = { menu = false; status(Status.Neu, null) })
                Wann.entries.forEach { w ->
                    DropdownMenuItem(text = { Text("Wiedervorlage: ${w.text}") }, onClick = { menu = false; status(Status.Wiedervorlage, w) })
                }
                if (stand != Status.Weiterverwenden.text) DropdownMenuItem(text = { Text("Nach „Weiterverwenden“") }, onClick = { menu = false; status(Status.Weiterverwenden, null) })
                if (stand != Status.Gelesen.text) DropdownMenuItem(text = { Text("Nach „Gelesen“") }, onClick = { menu = false; status(Status.Gelesen, null) })
                DropdownMenuItem(text = { Text("Zu „Videos“ verschieben") }, onClick = { menu = false; aktionen.verschieben(Bereich.Videos) })
            }
            HorizontalDivider(color = Farben.Linie)
            DropdownMenuItem(text = { Text("Löschen") }, onClick = { menu = false; loeschen() })
        }
    }
}

// ---------- Leseansicht ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LeseAnsicht(modifier: Modifier, z: LeseZustand, e: Eintrag, vm: LeselisteViewModel) {
    val uri = LocalUriHandler.current
    val context = LocalContext.current
    val erlaubnis = rememberErinnerungsErlaubnis()
    val hinter = if (z.dunkel) Color(0xFF111827) else Farben.Weiss
    val schrift = if (z.dunkel) Color(0xFFE5E7EB) else Farben.Tinte
    val leise = if (z.dunkel) Color(0xFF9CA3AF) else Farben.TextLeise
    val notiz = z.notizen[e.id]
    var notizOffen by rememberSaveable { mutableStateOf(false) }
    var entfernenFrage by remember { mutableStateOf<String?>(null) }
    entfernenFrage?.let { zitat ->
        AlertDialog(
            onDismissRequest = { entfernenFrage = null },
            title = { Text("Markierung entfernen?") },
            text = { Text(zitat, maxLines = 6, overflow = TextOverflow.Ellipsis) },
            confirmButton = { TextButton(onClick = { entfernenFrage = null; vm.zitatEntfernen(e.id, zitat) }) { Text("Entfernen") } },
            dismissButton = { TextButton(onClick = { entfernenFrage = null }) { Text("Behalten") } },
        )
    }

    Column(modifier.fillMaxSize().background(hinter)) {
        Kopf(titel = e.seite.ifBlank { "Lesen" }, zurueck = vm::lesenSchliessen) {
            TextButton(onClick = { vm.schrift(z.schriftgroesse - 2) }) { Text("A−", color = Farben.Weiss, fontSize = 14.sp) }
            TextButton(onClick = { vm.schrift(z.schriftgroesse + 2) }) { Text("A+", color = Farben.Weiss, fontSize = 18.sp) }
            TextButton(onClick = vm::dunkelUmschalten) { Text(if (z.dunkel) "Hell" else "Dunkel", color = Farben.Weiss) }
            TextButton(onClick = { runCatching { uri.openUri(e.url) } }) { Text("Original", color = Farben.Weiss) }
        }
        when (val a = z.artikel) {
            is ArtikelZustand.Da -> ArtikelWebView(
                eintrag = e,
                artikel = a.artikel,
                dunkel = z.dunkel,
                groesse = z.schriftgroesse,
                zitate = notiz?.zitate.orEmpty(),
                markieren = { text -> vm.zitatHinzufuegen(e.id, text) },
                markierungAntippen = { zitat -> entfernenFrage = zitat },
                fortschritt = { anteil -> vm.fortschritt(e.id, anteil) },
                start = a.start,
                link = { ziel -> runCatching { uri.openUri(ziel) } },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            else -> Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp)) {
                Text(LeseLogik.anzeigeTitel(e), color = schrift, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight(800)))
                Text(e.seite, color = leise, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
                if (a == ArtikelZustand.Laedt) {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = Farben.Leseliste)
                    Text("Artikel wird geladen …", color = leise, modifier = Modifier.padding(top = 12.dp))
                } else {
                    Text(
                        "Diese Seite lässt sich nicht als Text aufbereiten, oder das Handy ist offline. Öffne das Original.",
                        color = schrift,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Button(
                        onClick = { runCatching { uri.openUri(e.url) } },
                        colors = ButtonDefaults.buttonColors(containerColor = Farben.Leseliste),
                        modifier = Modifier.padding(top = 12.dp),
                    ) { Text("Original öffnen") }
                }
            }
        }
        HorizontalDivider(color = if (z.dunkel) Color(0xFF374151) else Farben.Linie)
        Row(
            Modifier.fillMaxWidth().background(hinter).padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val anzahl = notiz?.zitate?.size ?: 0
            TextButton(onClick = { notizOffen = true }) {
                Text(if (anzahl > 0) "Notiz ($anzahl)" else "Notiz", color = if (z.dunkel) Color(0xFFE9A8E1) else Farben.Leseliste)
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { erlaubnis(); vm.statusAendern(e, Status.Wiedervorlage, Wann.Woche); vm.lesenSchliessen() }) {
                Text("Später", color = schrift)
            }
            TextButton(onClick = { vm.statusAendern(e, Status.Weiterverwenden); vm.lesenSchliessen() }) { Text("Weiterverwenden", color = schrift) }
            TextButton(onClick = { vm.statusAendern(e, Status.Gelesen); vm.lesenSchliessen() }) { Text("Gelesen", color = schrift) }
        }
    }
    if (notizOffen) {
        NotizBearbeiten(
            e = e,
            notiz = notiz,
            speichern = { zitate, gedanke -> vm.notizSpeichern(e.id, zitate, gedanke) },
            teilen = { n -> teilen(context, LeseLogik.alsMarkdown(e, n)) },
            schliessen = { notizOffen = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NotizBearbeiten(
    e: Eintrag,
    notiz: Notiz?,
    speichern: (List<String>, String) -> Unit,
    teilen: (Notiz) -> Unit,
    schliessen: () -> Unit,
    /** Video: nur freier Text, ohne Hinweis aufs Markieren, dafür „Zeit einfügen“. */
    video: Boolean = false,
    /** Vorschlag für „Zeit einfügen“: wo das Video gerade steht. */
    zeitVorschlag: Double = 0.0,
) {
    var zitate by remember { mutableStateOf(notiz?.zitate.orEmpty()) }
    var feld by remember { mutableStateOf(TextFieldValue(notiz?.gedanke.orEmpty())) }
    val gedanke = feld.text
    ModalBottomSheet(onDismissRequest = { speichern(zitate, gedanke); schliessen() }, containerColor = Farben.Weiss) {
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text(if (video) "Notiz dazu?" else "Notiz für später", style = MaterialTheme.typography.titleLarge)
                Text(LeseLogik.anzeigeTitel(e), style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (video) {
                item { Text("Landet bei den Notizen, zusammen mit denen aus dem Lesen.", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise) }
            } else if (zitate.isEmpty()) {
                item { Text("Noch keine markierten Stellen. Drück in der Leseansicht lange auf einen Absatz, pass die Auswahl mit den Griffen an und tipp auf „Markieren“.", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise) }
            }
            items(zitate) { z ->
                Row(Modifier.fillMaxWidth().background(Color(0xFFF3E3F1)).padding(start = 12.dp), verticalAlignment = Alignment.Top) {
                    Text(z, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(vertical = 8.dp), maxLines = 6, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = { zitate = zitate - z }) { Text("Entfernen", color = Farben.Leseliste) }
                }
            }
            item {
                OutlinedTextField(
                    value = feld,
                    onValueChange = { feld = it },
                    label = { Text(if (video) "Was nimmst du mit?" else "Eigene Gedanken") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (video) {
                item {
                    ZeitEinfuegen(zeitVorschlag) { sek ->
                        val (text, marke) = VideoLogik.zeitEinfuegen(feld.text, feld.selection.start, sek)
                        feld = TextFieldValue(text, TextRange(marke))
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { speichern(zitate, gedanke); schliessen() },
                        colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte),
                    ) { Text("Speichern") }
                    if (video && notiz == null) {
                        TextButton(onClick = schliessen) { Text("Überspringen", color = Farben.Tinte) }
                    } else OutlinedButton(onClick = {
                        speichern(zitate, gedanke)
                        teilen(Notiz(id = notiz?.id ?: "", eintrag = e.id, zitate = zitate, gedanke = gedanke))
                    }) { Text("Als Markdown teilen", color = Farben.Tinte) }
                }
            }
        }
    }
}

/** „Zeit einfügen“: Zeit wählen (vorgeschlagen ist die aktuelle Stelle) und an der Schreibmarke einsetzen. */
@Composable
private fun ZeitEinfuegen(vorschlag: Double, einfuegen: (Double) -> Unit) {
    var sek by remember(vorschlag) { mutableStateOf(vorschlag.coerceAtLeast(0.0)) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Farben.Auswahl).padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Zeit einfügen", style = MaterialTheme.typography.titleSmall)
            Text("oder 12:34 einfach tippen", style = MaterialTheme.typography.bodySmall, color = Farben.TextLeise)
        }
        TextButton(onClick = { sek = (sek - 10).coerceAtLeast(0.0) }) { Text("−10 s", color = Farben.Tinte) }
        Text(VideoLogik.zeitText(sek), style = MaterialTheme.typography.titleMedium)
        TextButton(onClick = { sek += 10 }) { Text("+10 s", color = Farben.Tinte) }
        TextButton(onClick = { einfuegen(sek) }) { Text("Einfügen", color = Farben.Leseliste) }
    }
}

/** Text mit antippbaren Zeiten wie 12:34. */
@Composable
internal fun TextMitZeiten(text: String, farbe: Color, zeitFarbe: Color, springen: (Double) -> Unit, modifier: Modifier = Modifier, maxZeilen: Int = Int.MAX_VALUE) {
    val aktuell by androidx.compose.runtime.rememberUpdatedState(springen)
    val inhalt = remember(text, zeitFarbe) {
        buildAnnotatedString {
            append(text)
            VideoLogik.zeitmarken(text).forEach { z ->
                addLink(
                    LinkAnnotation.Clickable(
                        tag = "zeit",
                        styles = TextLinkStyles(SpanStyle(color = zeitFarbe, fontWeight = FontWeight.Bold)),
                    ) { aktuell(z.sekunden) },
                    z.bereich.first,
                    z.bereich.last + 1,
                )
            }
        }
    }
    Text(inhalt, color = farbe, style = MaterialTheme.typography.bodyMedium, maxLines = maxZeilen, overflow = TextOverflow.Ellipsis, modifier = modifier)
}

// ---------- Notizen-Seite ----------

@Composable
private fun NotizenSeite(z: LeseZustand, vm: LeselisteViewModel) {
    val context = LocalContext.current
    val mitNotiz = z.eintraege
        .mapNotNull { e -> z.notizen[e.id]?.takeIf { it.zitate.isNotEmpty() || it.gedanke.isNotBlank() }?.let { e to it } }
        .sortedBy { LeseLogik.anzeigeTitel(it.first).lowercase() }
    if (mitNotiz.isEmpty()) {
        Text(
            "Noch keine Notizen. Markiere beim Lesen Stellen mit langem Drücken oder schreib unter „Notiz“ deine Gedanken auf.",
            style = MaterialTheme.typography.bodyLarge,
            color = Farben.TextLeise,
            modifier = Modifier.padding(20.dp),
        )
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(mitNotiz, key = { it.second.id }) { (e, n) ->
            val video = LeseLogik.bereichVon(e) == Bereich.Videos
            Column(Modifier.fillMaxWidth().clickable { if (video) vm.videoNotiz(e.id) else vm.lesen(e) }.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text(LeseLogik.anzeigeTitel(e), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                n.zitate.firstOrNull()?.let {
                    Text("„$it“", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
                if (n.gedanke.isNotBlank()) {
                    if (video) {
                        TextMitZeiten(n.gedanke, Farben.Tinte, Farben.Leseliste, springen = { sek -> vm.videoAnsehen(e, sek) }, maxZeilen = 3, modifier = Modifier.padding(top = 4.dp))
                    } else {
                        Text(n.gedanke, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (video) "Video" else if (n.zitate.size == 1) "1 markierte Stelle" else "${n.zitate.size} markierte Stellen",
                        style = MaterialTheme.typography.bodySmall,
                        color = Farben.TextLeise,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { teilen(context, LeseLogik.alsMarkdown(e, n)) }) { Text("Teilen", color = Farben.Leseliste) }
                }
            }
            HorizontalDivider(color = Farben.Linie, modifier = Modifier.padding(start = 20.dp))
        }
    }
}

private fun teilen(context: Context, text: String) {
    val senden = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(senden, "Notiz teilen"))
}

@Composable
private fun chipFarben() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = Farben.Leseliste,
    selectedLabelColor = Farben.Weiss,
    labelColor = Farben.Tinte,
)
