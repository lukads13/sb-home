package at.lukas.sbhome.kalender.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Seitlich wischen blättert: nach links zum nächsten, nach rechts zum vorigen Zeitraum.
 * Der Inhalt folgt dem Finger ein Stück und springt danach zurück. Senkrechtes Scrollen
 * und Antippen bleiben unberührt, weil erst eine waagrechte Bewegung den Wisch startet.
 */
internal fun Modifier.wischen(blaettern: (Int) -> Unit): Modifier = composed {
    val versatz = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val schwelle = with(LocalDensity.current) { 72.dp.toPx() }
    val grenze = with(LocalDensity.current) { 120.dp.toPx() }
    this
        .pointerInput(Unit) {
            var weg = 0f
            detectHorizontalDragGestures(
                onDragStart = { weg = 0f },
                onDragEnd = {
                    when {
                        weg <= -schwelle -> blaettern(1)
                        weg >= schwelle -> blaettern(-1)
                    }
                    scope.launch { versatz.animateTo(0f) }
                },
                onDragCancel = { scope.launch { versatz.animateTo(0f) } },
            ) { change, dx ->
                change.consume()
                weg += dx
                scope.launch { versatz.snapTo((weg / 2).coerceIn(-grenze, grenze)) }
            }
        }
        .graphicsLayer { translationX = versatz.value }
}
