package at.lukas.sbhome.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Die Ansichten eines Moduls direkt unter dem Kopf; die gewählte trägt eine Welle in der Modulfarbe. */
@Composable
fun <T> Reiter(eintraege: List<T>, gewaehlt: T, farbe: Color, text: (T) -> String, waehlen: (T) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 11.dp).selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
            eintraege.forEach { e ->
                val an = e == gewaehlt
                Box(
                    Modifier.heightIn(min = 48.dp).selectable(selected = an, role = Role.Tab, onClick = { waehlen(e) }).padding(horizontal = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text(e), style = MaterialTheme.typography.titleMedium, color = if (an) Farben.Tinte else Farben.TextLeise, maxLines = 1)
                    if (an) Box(Modifier.matchParentSize().padding(bottom = 3.dp), contentAlignment = Alignment.BottomCenter) { Welle(Farben.strich(farbe)) }
                }
            }
        }
        HorizontalDivider(color = Farben.Linie)
    }
}

/** Wellenlinie, sechs dp hoch, so breit wie ihr Platz. */
@Composable
fun Welle(farbe: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        val halb = 8.dp.toPx()
        val mitte = size.height / 2
        val weg = Path().apply {
            moveTo(0f, mitte)
            var x = 0f
            var hoch = true
            while (x < size.width) {
                relativeQuadraticTo(halb / 2, if (hoch) -4.dp.toPx() else 4.dp.toPx(), halb, 0f)
                x += halb
                hoch = !hoch
            }
        }
        drawContext.canvas.save()
        drawContext.canvas.clipRect(0f, 0f, size.width, size.height)
        drawPath(weg, farbe, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        drawContext.canvas.restore()
    }
}
