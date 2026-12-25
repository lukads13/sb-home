package at.lukas.sbhome.leseliste.ui

import at.lukas.sbhome.leseliste.LeselisteModul
import at.lukas.sbhome.core.ui.pinnwandEintrag
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.BoxScope
import at.lukas.sbhome.core.ui.Wahl
import at.lukas.sbhome.core.ui.Stand
import at.lukas.sbhome.core.ui.Reiter
import at.lukas.sbhome.core.ui.NeuKnopfPlatz
import at.lukas.sbhome.core.ui.NeuKnopf
import at.lukas.sbhome.core.ui.SuchKopf
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.GanzeBreite
import at.lukas.sbhome.core.ui.Palette
import at.lukas.sbhome.core.ui.Welle
import at.lukas.sbhome.leseliste.LeseFarben
import at.lukas.sbhome.leseliste.LeseSeite
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import at.lukas.sbhome.core.ui.NichtAngemeldet
import at.lukas.sbhome.core.ui.HeimserverLeiste
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.MenueEintrag
import at.lukas.sbhome.core.ui.Symbole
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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

/** Das Modul Bibliothek: Lesen und Videos, Leseansicht und Notizen. */
@Composable
fun LeselisteSeite(modifier: Modifier, vm: LeselisteViewModel, zurueck: () -> Unit) {
    val z = vm.zustand.collectAsStateWithLifecycle().value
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
    BackHandler(enabled = z.suche != null) { vm.sucheSchliessen() }
    BackHandler(enabled = z.auswahl != null) { vm.auswahlEnde() }
    Column(modifier.fillMaxSize().background(Farben.Blatt)) {
        when {
            z.auswahl != null -> AuswahlKopf(
                anzahl = z.auswahl.size,
                alleGewaehlt = LeseLogik.filtern(z.eintraege, z.status, z.kategorie, z.sortierung, z.bereich).let { l -> l.isNotEmpty() && z.auswahl.containsAll(l.map { it.id }) },
                alle = { vm.auswahlAlle(LeseLogik.filtern(z.eintraege, z.status, z.kategorie, z.sortierung, z.bereich).map { it.id }) },
                schliessen = vm::auswahlEnde,
            )
            z.suche != null -> SuchKopf(z.suche, "Titel, Quelle, Notizen", vm::suchen, vm::sucheSchliessen)
            else -> LeseKopf(z, vm)
        }
        AbgleichLeiste(z, vm::abgleichen)
        Box(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize()) {
                when {
                    !z.kontoGeprueft -> Unit
                    z.profil == null -> NichtAngemeldet(
                        text = "Die Bibliothek liegt am Heimserver und als Kopie am Handy. Dafür braucht SB Home die Anmeldung, sie gilt für alle Module.",
                        farbe = Farben.Tinte,
                    )
                    z.suche != null -> SuchListe(z, vm)
                    z.ansicht == LeseAnsichtArt.Notizen -> NotizenSeite(z, vm)
                    else -> Liste(z, vm)
                }
            }
            if (z.profil != null && z.suche == null && z.auswahl == null) NeuerLink(vm::linkAufnehmen)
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
            .background(Farben.Leiste)
            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 6.dp),
    ) {
        Text("Fertig geschaut?", color = Farben.AufDunkel, style = MaterialTheme.typography.titleMedium)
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
            TextButton(onClick = ja) { Text("Ja, fertig", color = Farben.LeselisteHell) }
        }
    }
}

@Composable
private fun AuswahlKopf(anzahl: Int, alleGewaehlt: Boolean, alle: () -> Unit, schliessen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Farben.Auswahl)
            .statusBarsPadding()
            .heightIn(min = 60.dp)
            .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = schliessen) { Icon(Symbole.Zurueck, contentDescription = "Auswahl beenden", tint = Farben.Tinte) }
        Text(
            if (anzahl == 1) "1 ausgewählt" else "$anzahl ausgewählt",
            style = MaterialTheme.typography.titleLarge,
            color = Farben.Tinte,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = alle) {
            Text(if (alleGewaehlt) "Keine" else "Alle", color = Farben.Tinte, style = MaterialTheme.typography.labelLarge)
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
            .background(Farben.Leiste)
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = Farben.AufDunkel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = rueckgaengig) { Text("Rückgängig", color = Farben.LeselisteHell) }
    }
}

/** Reiter der Bibliothek; null = die Notizen zu Artikeln und Videos. */
private val REITER: List<Bereich?> = listOf(Bereich.Lesen, Bereich.Videos, null)

@Composable
private fun LeseKopf(z: LeseZustand, vm: LeselisteViewModel) {
    if (z.profil == null) {
        Kopf("Bibliothek")
        return
    }
    val notizen = z.ansicht == LeseAnsichtArt.Notizen
    val weiter = LeseLogik.angefangen(z.eintraege, z.artikelInfos, z.videoStaende)
    val neu = z.eintraege.count { LeseLogik.anzeigeStatus(it) == Status.Neu.text }
    Kopf(
        titel = "Bibliothek",
        menue = if (notizen) emptyList()
        else Sortierung.entries.map { s -> MenueEintrag(s.text, haken = s == z.sortierung) { vm.sortierung(s) } } +
            MenueEintrag("Mehrere auswählen") { vm.auswahlStarten() },
        stand = {
            if (weiter != null) Stand(LeseLogik.anzeigeTitel(weiter), "angefangen", Farben.LeselisteHell) {
                if (LeseLogik.bereichVon(weiter) == Bereich.Videos) vm.videoAnsehen(weiter) else vm.lesen(weiter)
            }
            else Stand("$neu neu", "zu sichten", Farben.LeselisteHell)
        },
    )
    Reiter(REITER, if (notizen) null else z.bereich, Farben.LeselisteHell, text = { it?.text ?: "Notizen" }, waehlen = vm::blatt)
}

/** „Neu“ in der Bibliothek: ein Link von Hand. Meist kommt er über „Teilen“ aus einer anderen App. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BoxScope.NeuerLink(aufnehmen: (String) -> Unit) {
    var offen by rememberSaveable { mutableStateOf(false) }
    NeuKnopf("Neuer Link", Farben.LeselisteHell) { offen = true }
    if (!offen) return
    var text by rememberSaveable { mutableStateOf("") }
    val url = LeseLogik.urlAusText(text) ?: text.trim().takeIf { '.' in it && ' ' !in it && ':' !in it }?.let { "https://$it" }
    val zwischenablage = LocalClipboardManager.current
    val fokus = remember { FocusRequester() }
    LaunchedEffect(Unit) { fokus.requestFocus() }
    val fertig = { if (url != null) { offen = false; aufnehmen(url) } }
    ModalBottomSheet(onDismissRequest = { offen = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Farben.Blatt) {
        Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, label = { Text("Neuer Link") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { fertig() }),
                modifier = Modifier.fillMaxWidth().focusRequester(fokus),
            )
            Text("Schneller geht es aus jeder App mit „Teilen“ und „Bibliothek“.", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { zwischenablage.getText()?.text?.let { text = it } }, contentPadding = PaddingValues(0.dp)) { Text("Kopiertes einfügen", color = Farben.Leseliste) }
                Button(onClick = fertig, enabled = url != null, colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte, contentColor = Farben.Blatt)) { Text("Speichern") }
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

    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        z.bereich.reiter.forEach { s -> Wahl("${s.text} ${anzahl[s] ?: 0}", s == z.status, Farben.LeselisteHell) { vm.reiter(s) } }
    }
    var auswahlOffen by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { auswahlOffen = true }, modifier = Modifier.padding(start = 8.dp)) {
        Text(z.kategorie ?: "Alle Kategorien", style = MaterialTheme.typography.labelLarge, color = Farben.Tinte)
        Icon(Symbole.Runter, contentDescription = "Kategorie wählen", tint = Farben.Tinte, modifier = Modifier.padding(start = 6.dp).size(18.dp))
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
                z.status != Status.Neu -> "Hier liegt gerade nichts. ${z.status.erklaerung}"
                z.bereich == Bereich.Videos -> "Alles gesichtet. Neue Videos kommen über „Teilen“ und „Bibliothek“ aus YouTube, Instagram und anderen Apps dazu, oder mit „+“."
                else -> "Alles gesichtet. Neue Links kommen über „Teilen“ und „Bibliothek“ aus jeder App dazu, oder mit „+“."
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
        if (z.auswahl == null) item { Spacer(Modifier.height(NeuKnopfPlatz)) }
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
    Row(Modifier.fillMaxWidth().background(Farben.Blatt).navigationBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp)) {
        listOf<Pair<String, () -> Unit>>(
            bereich.fertig.text to fertig,
            "Status" to { blatt = "status" },
            "Kategorie" to { blatt = "kategorie" },
            "Löschen" to { loeschenFragen = true },
        ).forEach { (text, aktion) ->
            TextButton(onClick = aktion, enabled = an, modifier = Modifier.weight(1f)) {
                Text(text, color = if (!an) Farben.Linie else if (text == "Löschen") Farben.Fehler else Farben.Tinte, maxLines = 1)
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
        "status" -> ModalBottomSheet(onDismissRequest = { blatt = null }, containerColor = Farben.Blatt) {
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
    ModalBottomSheet(onDismissRequest = schliessen, containerColor = Farben.Blatt) {
        Text(titel, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp))
        val zeilen = (if (mitAlle) listOf<String?>(null) else emptyList()) + kategorien
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            items(zeilen) { k ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { waehlen(k) }
                        .background(if (k == gewaehlt) Farben.Auswahl else Farben.Blatt)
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
                .background(if (gewaehlt == true) Farben.Auswahl else Farben.Blatt)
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
                        .border(2.dp, if (gewaehlt) Farben.Leseliste else Farben.TextLeise, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (gewaehlt) Text("✓", color = Farben.Blatt, style = MaterialTheme.typography.labelMedium)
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
            val pin = pinnwandEintrag(LeselisteModul.id, e.id)
            DropdownMenuItem(text = { Text(if (pin.haken == true) "Von der Pinnwand nehmen" else "An die Pinnwand") }, onClick = { menu = false; pin.aktion() })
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
    GanzeBreite()
    // „Dunkel lesen“ gibt es zusätzlich, für den Abend in einer sonst hellen App.
    val dunkel = z.dunkel || Farben.dunkel
    val p = if (dunkel) Palette.Dunkel else Farben.palette
    val akzent = if (dunkel && !Farben.dunkel) Farben.LeselisteHell else Farben.Leseliste
    var anteil by remember(e.id) { mutableStateOf((z.artikel as? ArtikelZustand.Da)?.start ?: 0f) }
    var bedienung by remember(e.id) { mutableStateOf(true) }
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

    // Kopf und Leiste liegen über dem Artikel, damit er beim Ein- und Ausblenden nicht springt.
    Box(modifier.fillMaxSize().background(p.blatt)) {
        when (val a = z.artikel) {
            is ArtikelZustand.Da -> {
                val farben = remember(p, akzent) {
                    LeseFarben(hinter = css(p.blatt), schrift = css(p.tinte), leise = css(p.textLeise), linie = css(p.linie), mark = css(p.auswahl), link = css(akzent))
                }
                ArtikelWebView(
                    eintrag = e,
                    artikel = a.artikel,
                    farben = farben,
                    groesse = z.schriftgroesse,
                    zitate = notiz?.zitate.orEmpty(),
                    markieren = { text -> vm.zitatHinzufuegen(e.id, text) },
                    markierungAntippen = { zitat -> entfernenFrage = zitat },
                    fortschritt = { anteil -> vm.fortschritt(e.id, anteil) },
                    stelle = { wo, zeigen -> anteil = wo; bedienung = zeigen },
                    start = a.start,
                    link = { ziel -> runCatching { uri.openUri(ziel) } },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> Column(Modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = LeseSeite.OBEN.dp)) {
                Text(LeseLogik.anzeigeTitel(e), color = p.tinte, style = MaterialTheme.typography.headlineLarge)
                Text(e.seite, color = p.textLeise, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
                if (a == ArtikelZustand.Laedt) {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = akzent)
                    Text("Artikel wird geladen …", color = p.textLeise, modifier = Modifier.padding(top = 12.dp))
                } else {
                    Text(
                        "Diese Seite lässt sich nicht als Text aufbereiten, oder das Handy ist offline. Öffne das Original.",
                        color = p.tinte,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Button(
                        onClick = { runCatching { uri.openUri(e.url) } },
                        colors = ButtonDefaults.buttonColors(containerColor = Farben.LeselisteHell, contentColor = Farben.AufFarbe),
                        modifier = Modifier.padding(top = 12.dp),
                    ) { Text("Original öffnen") }
                }
            }
        }
        Column(Modifier.align(Alignment.TopCenter).background(p.blatt)) {
            AnimatedVisibility(bedienung) {
                Kopf(
                    titel = (z.artikel as? ArtikelZustand.Da)?.let { LeseLogik.restText(z.artikelInfos[e.id]?.woerter ?: 0, anteil) } ?: "Lesen",
                    zurueck = vm::lesenSchliessen,
                    menue = listOfNotNull(
                        pinnwandEintrag(LeselisteModul.id, e.id),
                        // In einer dunklen App ist es das ohnehin.
                        if (Farben.dunkel) null else MenueEintrag("Dunkel lesen", haken = z.dunkel) { vm.dunkelUmschalten() },
                        MenueEintrag("Original öffnen") { runCatching { uri.openUri(e.url) } },
                    ),
                    grund = p.blatt,
                    schrift = p.tinte,
                ) {
                    IconButton(onClick = { vm.schrift(z.schriftgroesse - 2) }) { Text("A−", fontSize = 15.sp, modifier = Modifier.semantics { contentDescription = "Schrift kleiner" }) }
                    IconButton(onClick = { vm.schrift(z.schriftgroesse + 2) }) { Text("A+", fontSize = 19.sp, modifier = Modifier.semantics { contentDescription = "Schrift größer" }) }
                }
            }
            // Das Einzige, was beim Lesen stehen bleibt
            Box(
                Modifier.fillMaxWidth().padding(vertical = 3.dp).semantics {
                    contentDescription = "Lesefortschritt"
                    progressBarRangeInfo = ProgressBarRangeInfo(anteil, 0f..1f)
                },
            ) {
                Welle(p.linie)
                Welle(Farben.strich(Farben.LeselisteHell), Modifier.fillMaxWidth(anteil.coerceIn(0f, 1f)))
            }
        }
        AnimatedVisibility(
            bedienung, Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically { it }, exit = slideOutVertically { it },
        ) {
            Leseende(
                amEnde = anteil >= 0.98f && z.artikel is ArtikelZustand.Da,
                markiert = notiz?.zitate?.size ?: 0,
                p = p,
                akzent = akzent,
                notiz = { notizOffen = true },
                spaeter = { erlaubnis(); vm.statusAendern(e, Status.Wiedervorlage, Wann.Woche); vm.lesenSchliessen() },
                weiterverwenden = { vm.statusAendern(e, Status.Weiterverwenden); vm.lesenSchliessen() },
                gelesen = { vm.statusAendern(e, Status.Gelesen); vm.lesenSchliessen() },
            )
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

/** Leiste unter dem Artikel. Am Ende wächst sie: erst die Frage, was bleibt, dann „Gelesen“ als Hauptsache. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Leseende(
    amEnde: Boolean,
    markiert: Int,
    p: Palette,
    akzent: Color,
    notiz: () -> Unit,
    spaeter: () -> Unit,
    weiterverwenden: () -> Unit,
    gelesen: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(p.blatt)) {
        HorizontalDivider(color = p.linie)
        if (amEnde) {
            Text(
                "Was nimmst du mit? Ein Gedanke reicht.",
                color = p.textLeise,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.nebel)
                    .clickable(onClickLabel = "Notiz schreiben", onClick = notiz).padding(horizontal = 16.dp, vertical = 14.dp),
            )
            Button(
                onClick = gelesen,
                colors = ButtonDefaults.buttonColors(containerColor = Farben.LeselisteHell, contentColor = Farben.AufFarbe),
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp).fillMaxWidth().heightIn(min = 52.dp),
            ) {
                Icon(Symbole.Ok, contentDescription = null, modifier = Modifier.size(20.dp))
                Text("Gelesen", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 8.dp))
            }
        }
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            val eng = PaddingValues(horizontal = 10.dp)
            TextButton(contentPadding = eng, onClick = notiz) { Text(if (markiert > 0) "Notiz ($markiert)" else "Notiz", color = akzent) }
            TextButton(contentPadding = eng, onClick = spaeter) { Text("Später", color = p.tinte) }
            TextButton(contentPadding = eng, onClick = weiterverwenden) { Text("Weiterverwenden", color = p.tinte) }
            if (!amEnde) TextButton(contentPadding = eng, onClick = gelesen) { Text("Gelesen", color = p.tinte) }
        }
    }
}

private fun css(farbe: Color): String = "#%06X".format(farbe.toArgb() and 0xFFFFFF)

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
    ModalBottomSheet(onDismissRequest = { speichern(zitate, gedanke); schliessen() }, containerColor = Farben.Blatt) {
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
                Row(Modifier.fillMaxWidth().background(Farben.Auswahl).padding(start = 12.dp), verticalAlignment = Alignment.Top) {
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = NeuKnopfPlatz)) {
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
