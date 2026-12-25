package at.lukas.sbhome.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Symbole
import kotlinx.coroutines.launch

/** Eine Lasche am rechten Rand. `zahl` = heute noch offen, 0 zeigt nichts. */
data class Lasche(val id: String, val titel: String, val symbol: ImageVector, val flaeche: Color, val zahl: Int = 0)

private val StreifenBreite = 48.dp
private val LaschenHoehe = 50.dp
private val LaschenAbstand = 2.dp
private val Rundung = 22.dp

/** Umschlag mit einem Blatt, ohne Laschen: für alles vor dem ersten Blick ins Heft. */
@Composable
fun Umschlag(blatt: @Composable () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Farben.Umschlag).statusBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(topEnd = Rundung)).background(Farben.Blatt).navigationBarsPadding()) { Beschrieben(blatt) }
    }
}

/** Schrift und Symbole ohne eigene Farbe stehen in Tinte auf dem Blatt. */
@Composable
private fun Beschrieben(blatt: @Composable () -> Unit) = CompositionLocalProvider(LocalContentColor provides Farben.Tinte, content = blatt)

/**
 * Rahmen des Hefts (docs/DESIGN.md): der Umschlag, darauf ein Blatt für die Seite und rechts der Streifen
 * mit Lupe, Regler für die Einstellungen und einer Lasche je Modul, unten beim Daumen. Der Pfeil klappt die
 * Laschen ein, dann bekommt das Blatt die ganze Breite.
 */
@Composable
fun HeftRahmen(
    laschen: List<Lasche>,
    /** So viele Laschen am Anfang gehören keinem Modul. */
    allgemein: Int,
    aktiv: String?,
    offen: Boolean,
    klappen: (Boolean) -> Unit,
    waehlen: (String) -> Unit,
    einstellungen: () -> Unit,
    /** null = hier gibt es nichts zu durchsuchen. */
    suche: (() -> Unit)?,
    /** true = das Blatt braucht gerade die ganze Breite (beim Lesen), auch der Pfeil verschwindet. */
    ganz: Boolean,
    blatt: @Composable () -> Unit,
) {
    val rollen = rememberScrollState()
    val passt = rollen.maxValue == 0 || rollen.maxValue == Int.MAX_VALUE
    Box(
        Modifier.fillMaxSize().background(Farben.Umschlag).statusBarsPadding()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        Box(
            Modifier
                .padding(end = if (offen && !ganz) StreifenBreite else 0.dp)
                .fillMaxSize()
                .blaettern(aktiv)
                .clip(
                    if (!offen || ganz) RoundedCornerShape(0.dp)
                    // Laufen die Laschen unten weiter, geht auch das Blatt gerade weiter.
                    else RoundedCornerShape(topEnd = Rundung, bottomEnd = if (passt) Rundung else 0.dp),
                )
                .background(Farben.Blatt)
                .navigationBarsPadding(),
        ) { Beschrieben(blatt) }
        if (ganz) return@Box
        if (offen) {
            Column(
                Modifier.align(Alignment.CenterEnd).width(StreifenBreite).fillMaxHeight().navigationBarsPadding().padding(top = 4.dp, bottom = 6.dp),
            ) {
                if (suche != null) IconButton(onClick = suche) { Icon(Symbole.Lupe, contentDescription = "Suchen", tint = Farben.AufDunkel) }
                IconButton(onClick = einstellungen) { Icon(Symbole.Regler, contentDescription = "Einstellungen", tint = Farben.AufDunkel) }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Laschen(laschen, allgemein, aktiv, rollen, waehlen)
                    if (!passt) VerborgeneLaschen(rollen)
                }
                IconButton(onClick = { klappen(false) }) {
                    Icon(Symbole.Zurueck, contentDescription = "Laschen einklappen", tint = Farben.AufDunkel, modifier = Modifier.rotate(180f))
                }
            }
        } else {
            // Über der Ecke, in der die Module ihren „Neu“-Knopf haben.
            Box(
                Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(bottom = 88.dp).size(StreifenBreite)
                    .clip(RoundedCornerShape(topStart = 14.dp, bottomStart = 14.dp)).background(Farben.Umschlag)
                    .clickable(onClickLabel = "Laschen ausklappen", role = Role.Button) { klappen(true) },
                contentAlignment = Alignment.Center,
            ) { Icon(Symbole.Zurueck, contentDescription = "Laschen ausklappen", tint = Farben.AufDunkel) }
        }
    }
}

@Composable
private fun Laschen(laschen: List<Lasche>, allgemein: Int, aktiv: String?, rollen: ScrollState, waehlen: (String) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rollen).selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(LaschenAbstand, Alignment.Bottom),
    ) {
        laschen.forEachIndexed { i, l ->
            LaschenKnopf(l, l.id == aktiv) { waehlen(l.id) }
            // Heute und Pinnwand gehören allen, darum ein kleiner Abstand zu den Modulen.
            if (i + 1 == allgemein) Spacer(Modifier.height(7.dp))
        }
    }
}

@Composable
private fun LaschenKnopf(l: Lasche, an: Boolean, waehlen: () -> Unit) {
    val form = RoundedCornerShape(topEnd = 13.dp, bottomEnd = 13.dp)
    Box(
        Modifier.fillMaxWidth().height(LaschenHoehe).padding(end = if (an) 0.dp else 3.dp).clip(form)
            .background(if (an) Farben.Blatt else l.flaeche)
            // Ein Schatten vom Blatt: Die anderen Laschen liegen darunter.
            .then(if (an) Modifier else Modifier.background(Brush.horizontalGradient(0f to Color(0x40000000), 0.15f to Color.Transparent)))
            .selectable(selected = an, role = Role.Tab, onClick = waehlen)
            .semantics { contentDescription = if (l.zahl > 0) "${l.titel}, ${l.zahl} offen" else l.titel },
        contentAlignment = Alignment.Center,
    ) {
        Icon(l.symbol, contentDescription = null, tint = if (an) Farben.Tinte else Farben.AufFarbe, modifier = Modifier.size(23.dp))
        if (l.zahl > 0) {
            // Wächst nicht mit der Systemschrift, sonst passt sie nicht in den Kreis; vorgelesen wird sie ohnehin.
            val zahl = with(LocalDensity.current) { MaterialTheme.typography.labelMedium.copy(fontSize = 12.dp.toSp(), lineHeight = 16.dp.toSp()) }
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = (-3).dp, y = 5.dp).height(18.dp).widthIn(min = 18.dp)
                    .clip(CircleShape).background(Farben.Leiste).padding(horizontal = 4.dp).clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) { Text(if (l.zahl > 99) "99" else "${l.zahl}", color = Farben.AufDunkel, style = zahl, maxLines = 1) }
        }
    }
}

/** Passen nicht alle Laschen, sagt eine Zahl mit Pfeil, wie viele oben oder unten noch kommen. Antippen rollt hin. */
@Composable
private fun BoxScope.VerborgeneLaschen(rollen: ScrollState) {
    val schritt = with(LocalDensity.current) { (LaschenHoehe + LaschenAbstand).toPx() }
    val scope = rememberCoroutineScope()
    val oben = verborgen(rollen.value, schritt)
    val unten = verborgen(rollen.maxValue - rollen.value, schritt)
    if (oben > 0) Marke(oben, hoch = true, Modifier.align(Alignment.TopCenter)) { scope.launch { rollen.animateScrollTo(0) } }
    if (unten > 0) Marke(unten, hoch = false, Modifier.align(Alignment.BottomCenter)) { scope.launch { rollen.animateScrollTo(rollen.maxValue) } }
}

/** Wie viele Laschen in `rest` Pixeln stecken, angeschnittene zählen mit. */
internal fun verborgen(rest: Int, schritt: Float): Int = if (rest <= schritt / 8) 0 else kotlin.math.ceil(rest / schritt).toInt()

@Composable
private fun Marke(anzahl: Int, hoch: Boolean, modifier: Modifier, rollen: () -> Unit) {
    val stufen = arrayOf(0f to Color.Transparent, 0.5f to Farben.Umschlag)
    Box(
        modifier.fillMaxWidth().height(48.dp)
            .background(if (hoch) Brush.verticalGradient(0.5f to Farben.Umschlag, 1f to Color.Transparent) else Brush.verticalGradient(*stufen))
            .clickable(onClickLabel = "Weitere Laschen zeigen", role = Role.Button, onClick = rollen)
            .semantics { contentDescription = "$anzahl weitere Laschen" },
        contentAlignment = if (hoch) Alignment.TopCenter else Alignment.BottomCenter,
    ) {
        Row(
            Modifier.height(26.dp).clip(CircleShape).background(Farben.Blatt).padding(start = 4.dp, end = 8.dp).clearAndSetSemantics {},
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Symbole.Runter, contentDescription = null, tint = Farben.Tinte, modifier = Modifier.size(18.dp).rotate(if (hoch) 180f else 0f))
            Text("$anzahl", color = Farben.Tinte, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Beim Wechsel der Lasche schlägt das neue Blatt vom Bund her auf. */
@Composable
private fun Modifier.blaettern(seite: String?): Modifier {
    var gezeigt by remember { mutableStateOf(seite) }
    val auf = remember { Animatable(1f) }
    LaunchedEffect(seite) {
        if (seite == gezeigt) return@LaunchedEffect
        gezeigt = seite
        auf.snapTo(0f)
        auf.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
    }
    return graphicsLayer {
        val rest = 1f - auf.value
        rotationY = -34f * rest
        alpha = 1f - 0.5f * rest
        transformOrigin = TransformOrigin(0f, 0.5f)
        cameraDistance = 12f * density
    }
}
