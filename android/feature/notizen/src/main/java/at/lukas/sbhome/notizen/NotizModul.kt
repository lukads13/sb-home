package at.lukas.sbhome.notizen

import at.lukas.sbhome.core.ui.NeuErgebnis
import at.lukas.sbhome.core.ui.NeuArt
import at.lukas.sbhome.core.ui.ZIEL_SUCHE
import at.lukas.sbhome.core.ui.SuchTreffer
import at.lukas.sbhome.core.ui.SprungZurueck
import java.time.Instant
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import at.lukas.sbhome.core.ui.PinnZettel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.notizen.ui.EinstellungenSeite
import at.lukas.sbhome.notizen.ui.NotizSeite
import at.lukas.sbhome.notizen.ui.NotizViewModel

/** Anmeldung des Moduls Notizen bei der Hülle: eigene und geteilte Notizen am Heimserver, auch offline. */
object NotizModul : SbModul {
    override val id = "notizen"
    override val titel = "Notizen"
    override val beschreibung = "Notizen zum Aufheben und Nachschlagen, auch ohne Netz"
    override val symbol = Zettel
    override val farbe get() = Farben.Notizen
    override val flaeche get() = Farben.NotizenHell

    /** Sprungziel: `notiz/<id>`. */
    @Composable
    override fun Seite(modifier: Modifier, ziel: String?, zurueck: () -> Unit) {
        val vm: NotizViewModel = viewModel()
        LaunchedEffect(ziel) {
            if (ziel?.startsWith(ZIEL_NOTIZ) == true) vm.oeffnen(ziel.removePrefix(ZIEL_NOTIZ))
            if (ziel?.startsWith(ZIEL_SUCHE) == true) vm.sucheOeffnen(ziel.removePrefix(ZIEL_SUCHE))
        }
        val z by vm.zustand.collectAsStateWithLifecycle()
        SprungZurueck(ziel, offen = z.ansicht.editor != null || z.ansicht.suche != null, bleiben = z.ansicht.hinweis != null, zurueck = zurueck)
        NotizSeite(modifier, vm, zurueck)
    }

    override val hatEinstellungen = true

    @Composable
    override fun Einstellungen(modifier: Modifier, zurueck: () -> Unit) = EinstellungenSeite(modifier, zurueck)

    @Composable
    override fun pinnZettel(eintraege: Set<String>): List<PinnZettel> {
        val vm: NotizViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        if (!z.ansicht.angemeldet) return emptyList()
        return z.stand.notizen.filter { it.id in eintraege && it.geloeschtAm == null }.map { n ->
            PinnZettel(n.id, NotizLogik.anzeigeTitel(n), NotizLogik.vorschau(n, 120), ZIEL_NOTIZ + n.id, geteilt = n.geteilt)
        }
    }

    override val hatSuche = true

    /** Alles außer Archiv und Papierkorb; das Archiv zeigt die eigene Suche. */
    @Composable
    override fun suchen(frage: String): List<SuchTreffer> {
        val vm: NotizViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        if (!z.ansicht.angemeldet) return emptyList()
        return remember(z.stand.notizen, z.stand.labels, frage) {
            SuchLogik.suchen(z.stand.notizen, z.stand.labels, frage, Instant.now()).aktuell.map { t ->
                SuchTreffer(t.notiz.id, NotizLogik.anzeigeTitel(t.notiz), t.fund ?: NotizLogik.vorschau(t.notiz, 100), ZIEL_NOTIZ + t.notiz.id, t.notiz.geteilt)
            }
        }
    }

    @Composable
    override fun neuArt(): NeuArt? {
        val vm: NotizViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        if (!z.ansicht.angemeldet) return null
        return NeuArt(name = "Notiz", passt = { if ('\n' in it.roh || it.roh.length > 80) 4 else 0 }, anlegen = { text, _ -> NeuErgebnis(vm.anlegen(text.roh)) })
    }

    const val ZIEL_NOTIZ = "notiz/"
}

/** Zettel mit Eselsohr, als Strich-Symbol wie in core. */
private val Zettel: ImageVector = ImageVector.Builder("Zettel", 24.dp, 24.dp, 24f, 24f).apply {
    listOf("M6 4h12a2 2 0 0 1 2 2v8l-6 6H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z", "M20 14h-4a2 2 0 0 0-2 2v4", "M8 9h8M8 13h4").forEach {
        addPath(
            pathData = addPathNodes(it), stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
            strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        )
    }
}.build()
