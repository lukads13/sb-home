package at.lukas.sbhome.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Klebt beim Abhaken ein Sticker (true) oder erscheint nur ein Häkchen? Setzt die Hülle aus den Einstellungen. */
val LocalSticker = compositionLocalOf { true }

private class Motiv(pfad: String, val farbe: () -> Color, val drehung: Float, val gesicht: DrawScope.() -> Unit) {
    val form: Path = PathParser().parsePathString(pfad).toPath()
}

/** Zwei Augen und ein Lächeln, Mitte der Augen bei x/y im Feld von 48 mal 48. */
private fun DrawScope.gesicht(x: Float, y: Float, abstand: Float = 9f) {
    drawCircle(Farben.AufFarbe, 1.8f, Offset(x - abstand / 2, y))
    drawCircle(Farben.AufFarbe, 1.8f, Offset(x + abstand / 2, y))
    val mund = Path().apply { moveTo(x - 3, y + 4.5f); relativeQuadraticTo(3f, 3f, 6f, 0f) }
    drawPath(mund, Farben.AufFarbe, style = Stroke(2.6f, cap = StrokeCap.Round))
}

/** Stern, Herz, Keks, Katze, Blatt und Wolke. */
private val motive by lazy {
    listOf(
        Motiv("M24 5l5.6 11.7 12.9 1.7-9.4 9 2.3 12.8L24 34l-11.4 6.2 2.3-12.8-9.4-9 12.9-1.7z", { Farben.TodoHell }, -9f) { gesicht(24f, 23f) },
        Motiv("M24 41C10 32 6 25 6 18a9.5 9.5 0 0 1 18-4 9.5 9.5 0 0 1 18 4c0 7-4 14-18 23z", { Farben.FotosHell }, 7f) { gesicht(24f, 21f) },
        Motiv("M24 6a18 18 0 1 0 18 18c-4 1-6-1-6-4-5 1-8-3-6-7-3 0-6-3-6-7z", { Farben.KalenderHell }, -5f) {
            listOf(17f to 18f, 15f to 28f, 25f to 25f, 24f to 34f, 33f to 30f).forEach { (x, y) -> drawCircle(Farben.AufFarbe, 2.25f, Offset(x, y)) }
        },
        Motiv("M9 7l9 5q6-2 12 0l9-5v18a15 14 0 0 1-30 0z", { Farben.LeselisteHell }, 10f) { gesicht(24f, 24f, 13f) },
        Motiv("M24 5c14 9 17 23 3 33l-1 5h-4l-1-5C7 28 10 14 24 5z", { Farben.NotizenHell }, -7f) { gesicht(24f, 24f) },
        Motiv("M12 38a9 9 0 0 1-1-18 13 13 0 0 1 25-2 10 10 0 0 1 1 20z", { Farben.Wolke }, 6f) { gesicht(24f, 27f, 11f) },
    )
}

/** Derselbe Eintrag bekommt immer denselben Sticker. */
internal fun motivNummer(id: String, anzahl: Int): Int = Math.floorMod(id.hashCode(), anzahl)

/**
 * Der Kreis zum Abhaken, überall gleich: gestrichelt, solange offen; erledigt klebt dort ein Sticker, oder
 * ein Häkchen, wenn Sticker aus sind. Antippen und Beschriftung macht, wer ihn einbaut.
 */
@Composable
fun AbhakKreis(id: String, erledigt: Boolean, modifier: Modifier = Modifier, rand: Color = Farben.TextLeise) {
    val sticker = LocalSticker.current
    val groesse = remember { Animatable(1f) }
    val vorher = remember { booleanArrayOf(erledigt) }
    LaunchedEffect(erledigt) {
        if (erledigt && !vorher[0]) {
            groesse.snapTo(1.8f)
            groesse.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow))
        }
        vorher[0] = erledigt
    }
    Box(modifier.size(48.dp), contentAlignment = Alignment.Center) {
        when {
            !erledigt -> Canvas(Modifier.size(29.dp)) {
                drawCircle(rand, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.6.dp.toPx()))))
            }
            sticker -> Canvas(Modifier.fillMaxSize().graphicsLayer { scaleX = groesse.value; scaleY = groesse.value }) {
                val m = motive[motivNummer(id, motive.size)]
                val mass = size.minDimension / 52f
                rotateMitte(m.drehung) {
                    scale(mass, Offset.Zero) {
                        translate(2f, 2f) {
                            drawPath(m.form, Farben.AufFarbe.copy(alpha = 0.25f), style = Stroke(9.5f, join = StrokeJoin.Round))
                            drawPath(m.form, Farben.AufDunkel, style = Stroke(7.5f, join = StrokeJoin.Round))
                            drawPath(m.form, m.farbe())
                            m.gesicht(this)
                        }
                    }
                }
            }
            else -> {
                Canvas(Modifier.size(29.dp)) { drawCircle(Farben.Tinte) }
                Icon(Symbole.Ok, contentDescription = null, tint = Farben.Blatt, modifier = Modifier.size(20.dp))
            }
        }
    }
}

private fun DrawScope.rotateMitte(grad: Float, zeichnen: DrawScope.() -> Unit) {
    drawContext.canvas.save()
    drawContext.transform.rotate(grad, center)
    zeichnen()
    drawContext.canvas.restore()
}

/** Die Sonne des Tages, mit Gesicht. */
@Composable
fun SonneMitGesicht(modifier: Modifier = Modifier) {
    Canvas(modifier.size(38.dp)) {
        scale(size.minDimension / 48f, Offset.Zero) {
            val strahl = PathParser().parsePathString("M24 3v5M24 40v5M3 24h5M40 24h5M9 9l4 4M35 35l4 4M39 9l-4 4M13 35l-4 4").toPath()
            drawPath(strahl, Farben.TodoHell, style = Stroke(4f, cap = StrokeCap.Round))
            drawCircle(Farben.TodoHell, 13f, Offset(24f, 24f))
            gesicht(24f, 23f)
        }
    }
}
