package at.lukas.sbhome.notizen.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.notizen.Label
import at.lukas.sbhome.notizen.Notiz
import at.lukas.sbhome.notizen.NotizLogik
import at.lukas.sbhome.notizen.NotizModul
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import kotlin.math.abs
import kotlin.math.roundToInt

/** Eine Notiz in einer Liste: Titel, Anfang des Texts und eine Zeile mit Datum und Merkmalen. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun NotizZeile(n: Notiz, jetzt: Instant, unter: String?, oeffnen: () -> Unit, lang: () -> Unit, labels: List<Label> = emptyList(), fund: String? = null) {
    // Der Text kann lang sein; nur neu umwandeln, wenn sich die Notiz ändert
    val titel = remember(n) { NotizLogik.anzeigeTitel(n) }
    val vorschau = remember(n, fund) { fund ?: NotizLogik.vorschau(n) }
    val haken = remember(n) { NotizLogik.hakenStand(n.text) }
    Column(
        Modifier.fillMaxWidth().background(Farben.Blatt)
            .combinedClickable(onClick = oeffnen, onClickLabel = "Öffnen", onLongClick = lang, onLongClickLabel = "Aktionen"),
    ) {
        Column(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 20.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    titel, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = Farben.Tinte,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Text(
                    NotizLogik.datumText(n.geaendertAm, jetzt), style = MaterialTheme.typography.bodySmall, color = Farben.TextLeise,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            if (vorschau.isNotEmpty()) {
                Text(vorschau, style = MaterialTheme.typography.bodyMedium, color = Farben.TextLeise, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val merkmale = listOfNotNull(
                unter,
                n.merkerBis?.takeIf { it.isAfter(jetzt) && n.archiviertAm == null && n.geloeschtAm == null }?.let { "Merker, " + NotizLogik.merkerText(it, jetzt) },
                "Angeheftet".takeIf { n.angeheftet },
                haken?.let { "$it erledigt" },
                n.labels.mapNotNull { id -> labels.firstOrNull { it.id == id }?.name }.joinToString(", ").ifEmpty { null },
            )
            if (merkmale.isNotEmpty()) {
                Text(
                    merkmale.joinToString(" · "), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = NotizModul.farbe,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        HorizontalDivider(color = Farben.Linie)
    }
}

/** Zeile, die sich in beide Richtungen wegwischen lässt. Ab gut einem Drittel oder mit Schwung gilt es. */
@Composable
internal fun WischZeile(text: String, gewischt: () -> Unit, modifier: Modifier = Modifier, inhalt: @Composable () -> Unit) {
    val aktuell by rememberUpdatedState(gewischt)
    val scope = rememberCoroutineScope()
    val versatz = remember { Animatable(0f) }
    val schwung = with(LocalDensity.current) { 900.dp.toPx() }
    BoxWithConstraints(modifier.fillMaxWidth().semantics { customActions = listOf(CustomAccessibilityAction(text) { aktuell(); true }) }) {
        val breite = constraints.maxWidth.toFloat()
        Box(Modifier.matchParentSize().background(NotizModul.farbe).padding(horizontal = 20.dp)) {
            Text(
                text, color = Farben.Blatt, style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(if (versatz.value >= 0) Alignment.CenterStart else Alignment.CenterEnd),
            )
        }
        Box(
            Modifier
                .offset { IntOffset(versatz.value.roundToInt(), 0) }
                .draggable(
                    state = rememberDraggableState { d -> scope.launch { versatz.snapTo(versatz.value + d) } },
                    orientation = Orientation.Horizontal,
                    onDragStopped = { tempo ->
                        val weit = abs(versatz.value) > breite * 0.35f
                        val schnell = abs(tempo) > schwung && tempo * versatz.value > 0
                        if (weit || schnell) {
                            versatz.animateTo(if (versatz.value > 0) breite else -breite)
                            aktuell()
                            // Gleich verschwindet die Zeile. Bleibt sie doch, steht sie wieder gerade.
                            delay(600)
                            versatz.snapTo(0f)
                        } else {
                            versatz.animateTo(0f)
                        }
                    },
                ),
        ) { inhalt() }
    }
}
