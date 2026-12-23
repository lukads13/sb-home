package at.lukas.sbhome.notizen.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import at.lukas.sbhome.core.daten.HeimserverZustand
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.HeimserverLeiste
import at.lukas.sbhome.core.ui.Kopf
import at.lukas.sbhome.core.ui.MenueEintrag
import at.lukas.sbhome.core.ui.NichtAngemeldet
import at.lukas.sbhome.core.ui.PasswortFalschStreifen
import at.lukas.sbhome.notizen.Notiz
import at.lukas.sbhome.notizen.NotizLogik
import at.lukas.sbhome.notizen.NotizModul
import at.lukas.sbhome.notizen.Ort
import at.lukas.sbhome.notizen.SuchLogik
import kotlinx.coroutines.delay
import java.time.Instant

/** Das Modul Notizen: Übersicht mit „Nachschlagen“, Archiv und Papierkorb, und der Editor. */
@Composable
internal fun NotizSeite(modifier: Modifier, vm: NotizViewModel, zurueck: () -> Unit) {
    val z by vm.zustand.collectAsStateWithLifecycle()
    val a = z.ansicht
    BackHandler(enabled = a.editor != null || a.suche != null || a.labelFilter != null || a.bereich != Bereich.Notizen) {
        when {
            a.editor != null -> vm.schliessen()
            a.suche != null -> vm.suchen(null)
            a.labelFilter != null -> vm.labelFiltern(null)
            else -> vm.bereichZeigen(Bereich.Notizen)
        }
    }
    when {
        !a.kontoGeprueft -> Column(modifier.fillMaxSize()) { Kopf(TITEL, null, zurueck) }
        !a.angemeldet -> Column(modifier.fillMaxSize().background(Farben.Weiss)) {
            Kopf(TITEL, null, zurueck)
            NichtAngemeldet(
                text = "Deine Notizen liegen am Heimserver und als Kopie am Handy, damit sie auch ohne Netz gehen. Dafür braucht SB Home einmal die Anmeldung, sie gilt für alle Module.",
                farbe = NotizModul.farbe,
            )
        }
        a.editor != null -> EditorSeite(modifier, z, a.editor, vm)
        else -> Column(modifier.fillMaxSize().background(Farben.Weiss)) {
            if (a.suche != null) SuchSeite(z, a.suche, vm)
            else when (a.bereich) {
                Bereich.Notizen, Bereich.Nachschlagen -> Uebersicht(z, vm, zurueck)
                Bereich.Archiv -> ArchivSeite(z, vm)
                Bereich.Papierkorb -> PapierkorbSeite(z, vm)
                Bereich.Labels -> LabelSeite(z, vm)
            }
        }
    }
}

private const val TITEL = "Notizen"

@Composable
internal fun Leiste(z: NotizZustand, vm: NotizViewModel) {
    if (z.ansicht.passwortFalsch) PasswortFalschStreifen()
    HeimserverLeiste(
        laeuft = z.heimserver == HeimserverZustand.Laeuft,
        nichtErreichbar = z.heimserver == HeimserverZustand.NichtErreichbar,
        wartend = z.wartend,
        nochmal = vm::abgleichen,
        farbe = NotizModul.farbe,
    )
}

@Composable
private fun ColumnScope.Uebersicht(z: NotizZustand, vm: NotizViewModel, zurueck: () -> Unit) {
    val jetzt = jetzt()
    val nachschlagen = z.ansicht.bereich == Bereich.Nachschlagen
    val alle = NotizLogik.uebersicht(z.stand.notizen, nachschlagen, jetzt)
    val labels = SuchLogik.benutzt(z.stand.labels, alle)
    // Ist das gefilterte Label hier nicht (mehr) in Gebrauch, zählt der Filter nicht
    val filter = z.ansicht.labelFilter?.takeIf { id -> labels.any { it.id == id } }
    val liste = if (filter == null) alle else alle.filter { filter in it.labels }
    var aktionenFuer by remember { mutableStateOf<Notiz?>(null) }
    aktionenFuer?.let { NotizAktionen(it, z, vm) { aktionenFuer = null } }

    Kopf(
        TITEL, null, zurueck,
        menue = listOf(
            MenueEintrag("Archiv") { vm.bereichZeigen(Bereich.Archiv) },
            MenueEintrag("Papierkorb") { vm.bereichZeigen(Bereich.Papierkorb) },
            MenueEintrag("Labels verwalten") { vm.bereichZeigen(Bereich.Labels) },
        ),
    ) {
        IconButton(onClick = { vm.suchen("") }) { Icon(Lupe, contentDescription = "In allen Notizen suchen", tint = Farben.Weiss) }
    }
    Leiste(z, vm)
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BereichChip("Notizen", !nachschlagen) { vm.bereichZeigen(Bereich.Notizen) }
        BereichChip("Nachschlagen", nachschlagen) { vm.bereichZeigen(Bereich.Nachschlagen) }
    }
    if (labels.isNotEmpty()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            labels.forEach { l -> BereichChip(l.name, l.id == filter) { vm.labelFiltern(if (l.id == filter) null else l.id) } }
        }
    }
    HorizontalDivider(color = Farben.Linie)
    Box(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (z.stand.geladen && liste.isEmpty()) {
                item {
                    Leer(
                        if (nachschlagen) "Was du länger aufheben willst, zum Beispiel Maße oder Haushaltstipps. Es bleibt hier stehen, bis du es wegräumst."
                        else "Noch keine Notiz. Mit „Neu“ legst du eine an.",
                    )
                }
            }
            items(liste, key = { it.id }) { n ->
                WischZeile(
                    text = "Archivieren", gewischt = { vm.archivieren(n) },
                    modifier = Modifier.animateItem(),
                ) { NotizZeile(n, jetzt, unter = NotizLogik.teilText(n, z.ansicht.ich, z.ansicht.profil), oeffnen = { vm.oeffnen(n.id) }, lang = { aktionenFuer = n }, labels = z.stand.labels) }
            }
            // Platz, damit der Knopf die letzte Notiz nicht verdeckt
            item { Box(Modifier.heightIn(min = 88.dp)) }
        }
        ExtendedFloatingActionButton(
            onClick = vm::neu,
            containerColor = NotizModul.farbe,
            contentColor = Farben.Weiss,
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
        ) { Text("+ Neu", style = MaterialTheme.typography.titleMedium) }
    }
    HinweisLeiste(z, vm)
}

@Composable
private fun BereichChip(text: String, an: Boolean, waehlen: () -> Unit) {
    FilterChip(
        selected = an,
        onClick = waehlen,
        label = { Text(text) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Farben.Tinte, selectedLabelColor = Farben.Weiss),
    )
}

@Composable
private fun ColumnScope.ArchivSeite(z: NotizZustand, vm: NotizViewModel) {
    val jetzt = jetzt()
    val liste = NotizLogik.archiv(z.stand.notizen, jetzt)
    var aktionenFuer by remember { mutableStateOf<Notiz?>(null) }
    aktionenFuer?.let { NotizAktionen(it, z, vm) { aktionenFuer = null } }
    Kopf("Archiv", anzahlText(liste.size), { vm.bereichZeigen(Bereich.Notizen) }, einstellungen = null)
    Box(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (liste.isEmpty()) item { Leer("Leer. Wische eine Notiz zur Seite, dann liegt sie hier. Gelöscht wird im Archiv nichts.") }
            items(liste, key = { it.id }) { n ->
                WischZeile("Hervorholen", gewischt = { vm.hervorholen(n) }, modifier = Modifier.animateItem()) {
                    NotizZeile(n, jetzt, unter = NotizLogik.teilText(n, z.ansicht.ich, z.ansicht.profil), oeffnen = { vm.oeffnen(n.id) }, lang = { aktionenFuer = n }, labels = z.stand.labels)
                }
            }
        }
    }
    HinweisLeiste(z, vm)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnScope.PapierkorbSeite(z: NotizZustand, vm: NotizViewModel) {
    val jetzt = jetzt()
    val liste = NotizLogik.papierkorb(z.stand.notizen, z.ansicht.ich, jetzt)
    var gewaehlt by remember { mutableStateOf<Notiz?>(null) }
    var weg by remember { mutableStateOf<Notiz?>(null) }
    var leeren by rememberSaveable { mutableStateOf(false) }
    gewaehlt?.let { n ->
        ModalBottomSheet(onDismissRequest = { gewaehlt = null }, containerColor = Farben.Weiss) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
                BlattTitel(NotizLogik.anzeigeTitel(n))
                Text(
                    NotizLogik.vorschau(n, 400), style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
                BlattZeile("Wiederherstellen") { gewaehlt = null; vm.wiederherstellen(n) }
                BlattZeile("Endgültig löschen …") { gewaehlt = null; weg = n }
            }
        }
    }
    weg?.let { n ->
        Frage("Endgültig löschen?", "„${NotizLogik.anzeigeTitel(n)}“ lässt sich danach nicht mehr zurückholen.", "Löschen", { vm.endgueltigLoeschen(n) }) { weg = null }
    }
    if (leeren) Frage("Papierkorb leeren?", anzahlText(liste.size) + (if (liste.size == 1) " lässt" else " lassen") + " sich danach nicht mehr zurückholen.", "Leeren", vm::papierkorbLeeren) { leeren = false }
    Kopf(
        "Papierkorb", anzahlText(liste.size), { vm.bereichZeigen(Bereich.Notizen) },
        menue = if (liste.isEmpty()) emptyList() else listOf(MenueEintrag("Papierkorb leeren …") { leeren = true }),
        einstellungen = null,
    )
    Box(Modifier.weight(1f)) {
        LazyColumn(Modifier.fillMaxSize()) {
            if (liste.isEmpty()) item { Leer("Leer. Gelöschte Notizen bleiben hier ${NotizLogik.PAPIERKORB_TAGE} Tage.") }
            items(liste, key = { it.id }) { n ->
                NotizZeile(n, jetzt, unter = n.geloeschtAm?.let { NotizLogik.papierkorbText(it, jetzt) }, oeffnen = { gewaehlt = n }, lang = { gewaehlt = n })
            }
        }
    }
    HinweisLeiste(z, vm)
}

/** Lange drücken auf eine Notiz: alles, was ohne Öffnen geht. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NotizAktionen(n: Notiz, z: NotizZustand, vm: NotizViewModel, schliessen: () -> Unit) {
    var labels by remember { mutableStateOf(false) }
    if (labels) {
        LabelBlatt(n.id, z, vm, schliessen)
        return
    }
    // Gleich ganz offen, sonst stehen die letzten Zeilen unter dem Bildschirmrand
    val blatt = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = schliessen, sheetState = blatt, containerColor = Farben.Weiss) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp)) {
            BlattTitel(NotizLogik.anzeigeTitel(n))
            val oeffnen = { labels = true }
            notizMenue(n, vm, oeffnen).forEach { e ->
                BlattZeile(e.text, e.haken) { if (e.aktion !== oeffnen) schliessen(); e.aktion() }
            }
        }
    }
}

/** Die Aktionen einer Notiz, im Menü des Editors und beim langen Drücken dieselben. */
internal fun notizMenue(n: Notiz, vm: NotizViewModel, labels: () -> Unit): List<MenueEintrag> = buildList {
    val jetzt = Instant.now()
    if (NotizLogik.ort(n, jetzt) == Ort.Archiv) {
        add(MenueEintrag("Hervorholen") { vm.hervorholen(n) })
    } else {
        add(MenueEintrag("Anheften", n.angeheftet) { vm.anheften(n, !n.angeheftet) })
        add(MenueEintrag("Nachschlagen", n.nachschlagen) { vm.nachschlagen(n, !n.nachschlagen) })
        add(MenueEintrag("Merker (${NotizLogik.MERKER_TAGE} Tage)", n.merkerBis != null) { vm.merker(n, n.merkerBis == null) })
        add(MenueEintrag("Archivieren") { vm.archivieren(n); vm.schliessen() })
    }
    add(MenueEintrag("Labels …", aktion = labels))
    if (NotizLogik.istEigene(n, vm.zustand.value.ansicht.ich)) {
        add(MenueEintrag("Mit ${NotizLogik.partner(vm.zustand.value.ansicht.profil)} teilen", n.geteilt) { vm.teilen(n, !n.geteilt) })
        add(MenueEintrag("In den Papierkorb") { vm.loeschen(n); vm.schliessen() })
    }
}

/** Meldung mit „Rückgängig“, verschwindet nach ein paar Sekunden. */
@Composable
internal fun HinweisLeiste(z: NotizZustand, vm: NotizViewModel) {
    val h = z.ansicht.hinweis ?: return
    LaunchedEffect(h) {
        delay(5000)
        vm.hinweisWeg()
    }
    Row(Modifier.fillMaxWidth().background(Farben.Tinte).heightIn(min = 48.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(h.text, color = Farben.Weiss, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (h.vorher != null) TextButton(onClick = vm::rueckgaengig) { Text("Rückgängig", color = Farben.Warnung) }
    }
}

/** Aktuelle Zeit, minütlich neu: Ein Merker läuft auch ab, während die Übersicht offen ist. */
@Composable
internal fun jetzt(): Instant {
    var zeit by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            zeit = Instant.now()
            delay(60_000)
        }
    }
    return zeit
}

@Composable
internal fun Leer(text: String) {
    Text(text, style = MaterialTheme.typography.bodyLarge, color = Farben.TextLeise, modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp))
}

@Composable
internal fun BlattTitel(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp),
    )
}

@Composable
internal fun BlattZeile(text: String, haken: Boolean? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (haken == true) Text("✓ an", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = NotizModul.farbe)
    }
}

@Composable
internal fun Frage(titel: String, text: String, ja: String, aktion: () -> Unit, schliessen: () -> Unit) {
    AlertDialog(
        onDismissRequest = schliessen,
        title = { Text(titel) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { schliessen(); aktion() }) { Text(ja) } },
        dismissButton = { TextButton(onClick = schliessen) { Text("Abbrechen") } },
    )
}

internal fun anzahlText(n: Int): String = if (n == 1) "1 Notiz" else "$n Notizen"
