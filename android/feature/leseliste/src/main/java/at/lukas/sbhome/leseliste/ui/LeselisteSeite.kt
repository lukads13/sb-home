package at.lukas.sbhome.leseliste.ui

import at.lukas.sbhome.core.ui.Farben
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
import androidx.compose.foundation.layout.statusBarsPadding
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
import at.lukas.sbhome.leseliste.Absatz
import at.lukas.sbhome.leseliste.Eintrag
import at.lukas.sbhome.leseliste.LeseLogik
import at.lukas.sbhome.leseliste.Notiz
import at.lukas.sbhome.leseliste.Status
import at.lukas.sbhome.leseliste.Wann

/** Das Modul Leseliste: Anmeldung beim ersten Mal, danach Liste, Leseansicht und Notizen. */
@Composable
fun LeselisteSeite(modifier: Modifier, vm: LeselisteViewModel, zurueck: () -> Unit) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    var abmeldenFragen by remember { mutableStateOf(false) }
    if (abmeldenFragen) {
        AbmeldenFrage(z.wartend, ja = { abmeldenFragen = false; vm.abmelden() }, nein = { abmeldenFragen = false })
    }
    val offen = z.offenerEintrag?.let { id -> z.eintraege.firstOrNull { it.id == id } }
    if (offen != null) {
        BackHandler { vm.lesenSchliessen() }
        LeseAnsicht(modifier, z, offen, vm)
        return
    }
    BackHandler(enabled = z.ansicht == LeseAnsichtArt.Notizen) { vm.ansicht(LeseAnsichtArt.Liste) }
    Column(modifier.fillMaxSize().background(Farben.Weiss)) {
        LeseKopf(z, zurueck, vm::ansicht, abmelden = { abmeldenFragen = true })
        AbgleichLeiste(z, vm::abgleichen)
        when {
            !z.kontoGeprueft -> Unit
            z.profil == null -> Anmeldung(z, vm::anmelden)
            z.ansicht == LeseAnsichtArt.Notizen -> NotizenSeite(z, vm)
            else -> Liste(z, vm)
        }
    }
}

@Composable
private fun LeseKopf(z: LeseZustand, zurueck: () -> Unit, ansicht: (LeseAnsichtArt) -> Unit, abmelden: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Farben.Tinte)
            .statusBarsPadding()
            .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (z.ansicht == LeseAnsichtArt.Notizen) ansicht(LeseAnsichtArt.Liste) else zurueck() }) {
                Icon(Symbole.Zurueck, contentDescription = "Zurück", tint = Farben.Weiss)
            }
            Spacer(Modifier.weight(1f))
            if (z.profil != null) {
                val notizen = z.ansicht == LeseAnsichtArt.Notizen
                TextButton(onClick = { ansicht(if (notizen) LeseAnsichtArt.Liste else LeseAnsichtArt.Notizen) }) {
                    Text(if (notizen) "Zur Liste" else "Notizen", color = Farben.Weiss, style = MaterialTheme.typography.labelLarge)
                }
                TextButton(onClick = abmelden) {
                    Text("Abmelden", color = Farben.TinteGedaempft, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Column(Modifier.padding(horizontal = 12.dp)) {
            Text(
                if (z.ansicht == LeseAnsichtArt.Notizen) "Notizen" else "Leseliste",
                color = Farben.Weiss,
                style = MaterialTheme.typography.headlineLarge,
            )
            if (z.profil != null && z.eintraege.isNotEmpty()) {
                Text(
                    "${z.eintraege.size} Einträge von ${z.profil.anzeige}",
                    color = Farben.TinteGedaempft,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun AbmeldenFrage(wartend: Int, ja: () -> Unit, nein: () -> Unit) {
    AlertDialog(
        onDismissRequest = nein,
        title = { Text("Von der Leseliste abmelden?") },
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
    when (z.abgleich) {
        Abgleich.Laeuft -> LinearProgressIndicator(Modifier.fillMaxWidth(), color = Farben.Leseliste)
        Abgleich.Offline -> Row(
            Modifier.fillMaxWidth().background(Farben.Warnung).padding(horizontal = 20.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val text = when (z.wartend) {
                0 -> "Heimserver nicht erreichbar. Du arbeitest mit dem Stand am Handy."
                1 -> "Heimserver nicht erreichbar. 1 Änderung wird später abgeglichen."
                else -> "Heimserver nicht erreichbar. ${z.wartend} Änderungen werden später abgeglichen."
            }
            Text(text, style = MaterialTheme.typography.bodyMedium, color = Farben.Tinte, modifier = Modifier.weight(1f))
            TextButton(onClick = nochmal) { Text("Nochmal", color = Farben.Tinte) }
        }
        Abgleich.Ruhe -> Unit
    }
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
            "Die Leseliste liegt am Heimserver und als Kopie am Handy. Gib das Passwort deines Profils einmal ein, die App merkt es sich verschlüsselt.",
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

@Composable
private fun Liste(z: LeseZustand, vm: LeselisteViewModel) {
    val anzahl = LeseLogik.anzahlJeStatus(z.eintraege, z.kategorie)
    val sichtbar = LeseLogik.filtern(z.eintraege, z.status, z.kategorie)
    val erlaubnis = rememberErinnerungsErlaubnis()
    var kategorieFuer by remember { mutableStateOf<Eintrag?>(null) }

    PrimaryTabRow(selectedTabIndex = z.status.ordinal, containerColor = Farben.Weiss, contentColor = Farben.Tinte) {
        Status.entries.forEach { s ->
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
            titel = "Kategorie zeigen",
            eintraege = z.eintraege.filter { it.status == z.status.text },
            mitAlle = true,
            gewaehlt = z.kategorie,
            waehlen = { vm.kategorie(it); auswahlOffen = false },
            schliessen = { auswahlOffen = false },
        )
    }
    kategorieFuer?.let { e ->
        KategorieAuswahl(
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
            if (z.status == Status.Neu) "Alles gesichtet. Neue Links kommen über „Teilen → Leseliste“ aus jeder App dazu."
            else "Hier liegt gerade nichts.",
            style = MaterialTheme.typography.bodyLarge,
            color = Farben.TextLeise,
            modifier = Modifier.padding(20.dp),
        )
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(sichtbar, key = { it.id }) { e ->
            EintragZeile(
                e = e,
                hatNotiz = z.notizen[e.id]?.let { it.zitate.isNotEmpty() || it.gedanke.isNotBlank() } == true,
                lesen = { vm.lesen(e) },
                status = { s, wann ->
                    if (s == Status.Wiedervorlage) erlaubnis()
                    vm.statusAendern(e, s, wann)
                },
                kategorieAendern = { kategorieFuer = e },
            )
            HorizontalDivider(color = Farben.Linie, modifier = Modifier.padding(start = 20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KategorieAuswahl(
    titel: String,
    eintraege: List<Eintrag>,
    mitAlle: Boolean,
    gewaehlt: String?,
    waehlen: (String?) -> Unit,
    schliessen: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = schliessen, containerColor = Farben.Weiss) {
        Text(titel, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 8.dp))
        val zeilen = (if (mitAlle) listOf<String?>(null) else emptyList()) + LeseLogik.KATEGORIEN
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
) {
    val uri = LocalUriHandler.current
    var menu by remember { mutableStateOf(false) }
    val video = LeseLogik.istVideo(e.url)
    Box {
        Row(
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = { if (video) runCatching { uri.openUri(e.url) } else lesen() },
                    onLongClick = { menu = true },
                )
                .padding(start = 20.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                Modifier.padding(top = 7.dp, end = 12.dp).size(8.dp).background(
                    if (video) Farben.Kalender else if (e.art == "Rezept") Farben.Todo else Farben.Leseliste,
                    CircleShape,
                ),
            )
            Column(Modifier.weight(1f)) {
                Text(LeseLogik.anzeigeTitel(e), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(
                    unterzeileMitStand(e) + if (hatNotiz) ", mit Notiz" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = Farben.TextLeise,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = { menu = true }) {
                Text("⋯", style = MaterialTheme.typography.titleLarge, color = Farben.TextLeise)
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            if (!video) DropdownMenuItem(text = { Text("Lesen") }, onClick = { menu = false; lesen() })
            DropdownMenuItem(text = { Text("Original öffnen") }, onClick = { menu = false; runCatching { uri.openUri(e.url) } })
            DropdownMenuItem(text = { Text("Kategorie ändern") }, onClick = { menu = false; kategorieAendern() })
            HorizontalDivider(color = Farben.Linie)
            if (e.status != Status.Neu.text) DropdownMenuItem(text = { Text("Nach „Neu“") }, onClick = { menu = false; status(Status.Neu, null) })
            Wann.entries.forEach { w ->
                DropdownMenuItem(text = { Text("Wiedervorlage: ${w.text}") }, onClick = { menu = false; status(Status.Wiedervorlage, w) })
            }
            if (e.status != Status.Weiterverwenden.text) DropdownMenuItem(text = { Text("Nach „Weiterverwenden“") }, onClick = { menu = false; status(Status.Weiterverwenden, null) })
            if (e.status != Status.Gelesen.text) DropdownMenuItem(text = { Text("Nach „Gelesen“") }, onClick = { menu = false; status(Status.Gelesen, null) })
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
    val markiert = if (z.dunkel) Color(0xFF4A2346) else Color(0xFFF3E3F1)
    val notiz = z.notizen[e.id]
    var notizOffen by rememberSaveable { mutableStateOf(false) }

    Column(modifier.fillMaxSize().background(hinter)) {
        Row(
            Modifier.fillMaxWidth().background(Farben.Tinte).statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = vm::lesenSchliessen) { Icon(Symbole.Zurueck, contentDescription = "Zurück", tint = Farben.Weiss) }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { vm.schrift(z.schriftgroesse - 2) }) { Text("A−", color = Farben.Weiss, fontSize = 14.sp) }
            TextButton(onClick = { vm.schrift(z.schriftgroesse + 2) }) { Text("A+", color = Farben.Weiss, fontSize = 18.sp) }
            TextButton(onClick = vm::dunkelUmschalten) { Text(if (z.dunkel) "Hell" else "Dunkel", color = Farben.Weiss) }
            TextButton(onClick = { runCatching { uri.openUri(e.url) } }) { Text("Original", color = Farben.Weiss) }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp)) {
            item {
                Text(LeseLogik.anzeigeTitel(e), color = schrift, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight(800)))
                Text(e.seite, color = leise, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
            }
            when (val a = z.artikel) {
                ArtikelZustand.Laedt -> item {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = Farben.Leseliste)
                    Text("Artikel wird geladen …", color = leise, modifier = Modifier.padding(top = 12.dp))
                }
                ArtikelZustand.Fehler -> item {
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
                is ArtikelZustand.Da -> {
                    item {
                        Text(
                            "Lange drücken markiert einen Absatz für deine Notiz.",
                            color = leise,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 12.dp),
                        )
                    }
                    items(a.absaetze) { absatz ->
                        AbsatzText(
                            absatz,
                            groesse = z.schriftgroesse,
                            farbe = schrift,
                            markiert = notiz?.zitate?.contains(absatz.text) == true,
                            markierFarbe = markiert,
                            umschalten = { vm.zitatUmschalten(e.id, absatz.text) },
                        )
                    }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AbsatzText(absatz: Absatz, groesse: Int, farbe: Color, markiert: Boolean, markierFarbe: Color, umschalten: () -> Unit) {
    val stil = when (absatz.art) {
        "ueberschrift" -> MaterialTheme.typography.titleLarge.copy(fontSize = (groesse + 4).sp, lineHeight = (groesse + 10).sp)
        "zwischentitel" -> MaterialTheme.typography.titleMedium.copy(fontSize = (groesse + 1).sp, lineHeight = (groesse + 7).sp, fontWeight = FontWeight(800))
        else -> MaterialTheme.typography.bodyLarge.copy(fontSize = groesse.sp, lineHeight = (groesse * 1.55f).sp)
    }
    val text = if (absatz.art == "punkt") "•  " + absatz.text else absatz.text
    Text(
        text,
        style = stil,
        color = farbe,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .background(if (markiert) markierFarbe else Color.Transparent)
            .combinedClickable(onClick = {}, onLongClick = umschalten)
            .padding(start = if (absatz.art == "zitat" || markiert) 12.dp else 0.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NotizBearbeiten(
    e: Eintrag,
    notiz: Notiz?,
    speichern: (List<String>, String) -> Unit,
    teilen: (Notiz) -> Unit,
    schliessen: () -> Unit,
) {
    var zitate by remember { mutableStateOf(notiz?.zitate.orEmpty()) }
    var gedanke by remember { mutableStateOf(notiz?.gedanke.orEmpty()) }
    ModalBottomSheet(onDismissRequest = { speichern(zitate, gedanke); schliessen() }, containerColor = Farben.Weiss) {
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Text("Notiz für später", style = MaterialTheme.typography.titleLarge)
                Text(LeseLogik.anzeigeTitel(e), style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (zitate.isEmpty()) {
                item { Text("Noch keine markierten Stellen. Drück in der Leseansicht lange auf einen Absatz.", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise) }
            }
            items(zitate) { z ->
                Row(Modifier.fillMaxWidth().background(Color(0xFFF3E3F1)).padding(start = 12.dp), verticalAlignment = Alignment.Top) {
                    Text(z, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(vertical = 8.dp), maxLines = 6, overflow = TextOverflow.Ellipsis)
                    TextButton(onClick = { zitate = zitate - z }) { Text("Entfernen", color = Farben.Leseliste) }
                }
            }
            item {
                OutlinedTextField(
                    value = gedanke,
                    onValueChange = { gedanke = it },
                    label = { Text("Eigene Gedanken") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { speichern(zitate, gedanke); schliessen() },
                        colors = ButtonDefaults.buttonColors(containerColor = Farben.Tinte),
                    ) { Text("Speichern") }
                    OutlinedButton(onClick = {
                        speichern(zitate, gedanke)
                        teilen(Notiz(id = notiz?.id ?: "", eintrag = e.id, zitate = zitate, gedanke = gedanke))
                    }) { Text("Als Markdown teilen", color = Farben.Tinte) }
                }
            }
        }
    }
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
            Column(Modifier.fillMaxWidth().clickable { vm.lesen(e) }.padding(horizontal = 20.dp, vertical = 14.dp)) {
                Text(LeseLogik.anzeigeTitel(e), style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                n.zitate.firstOrNull()?.let {
                    Text("„$it“", style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
                if (n.gedanke.isNotBlank()) {
                    Text(n.gedanke, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (n.zitate.size == 1) "1 markierte Stelle" else "${n.zitate.size} markierte Stellen",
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
