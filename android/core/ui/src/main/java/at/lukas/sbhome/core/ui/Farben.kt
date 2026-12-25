package at.lukas.sbhome.core.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Welches Theme ein Profil gewählt hat. Die Namen stehen so im Speicher, nicht umbenennen. */
enum class ThemaWahl(val text: String) { Hell("Hell"), Dunkel("Dunkel"), Handy("Wie das Handy"), SchwarzWeiss("Schwarz-Weiß") }

/** Farbe des Umschlags hinter dem Blatt. Die Namen stehen so im Speicher, nicht umbenennen. */
enum class UmschlagWahl(val farbe: Color) {
    Lila(Color(0xFF4C2F94)), Beere(Color(0xFF8B2154)), Meer(Color(0xFF0C5A6D)), Wald(Color(0xFF23593A))
}

/** Das Aussehen, das gerade gilt. Die Hülle setzt es, alles andere liest nur [Farben]. */
object Aussehen {
    var thema by mutableStateOf(ThemaWahl.Hell)
    var umschlag by mutableStateOf(UmschlagWahl.Lila)
    /** Ist das Handy selbst gerade dunkel? Zählt nur bei [ThemaWahl.Handy]. */
    var handyDunkel by mutableStateOf(false)
    /** false = die Wahl des Profils wird noch gelesen. */
    var geladen by mutableStateOf(false)

    internal val palette: Palette
        get() = when (thema) {
            ThemaWahl.Hell -> Palette.Hell
            ThemaWahl.Dunkel -> Palette.Dunkel
            ThemaWahl.Handy -> if (handyDunkel) Palette.Dunkel else Palette.Hell
            ThemaWahl.SchwarzWeiss -> Palette.Grau
        }
}

/** Alle Farben eines Themes. Was sie bedeuten, steht bei [Farben]. */
class Palette internal constructor(
    internal val dunkel: Boolean,
    val blatt: Color,
    val tinte: Color,
    val textLeise: Color,
    val nebel: Color,
    val linie: Color,
    val auswahl: Color,
    internal val aufFarbe: Color,
    internal val leiste: Color,
    internal val leisteLeise: Color,
    internal val lascheAllgemein: Color,
    internal val heuteZart: Color,
    internal val heuteStark: Color,
    internal val fehler: Color,
    internal val verbunden: Color,
    internal val warnung: Color,
    internal val wolke: Color,
    /** Reihenfolge: To-do, Kalender, Notizen, Bibliothek, Fotos. */
    internal val modulSchrift: List<Color>,
    internal val modulFlaeche: List<Color>,
) {
    companion object {
        private val bunt = listOf(Color(0xFFF7C65B), Color(0xFFF59E6B), Color(0xFF4FDCC4), Color(0xFFB98CF2), Color(0xFFF592B5))

        internal val Hell = Palette(
            dunkel = false,
            blatt = Color.White, tinte = Color(0xFF231A45), textLeise = Color(0xFF5F5880),
            nebel = Color(0xFFF4F0FB), linie = Color(0xFFE3DCF1), auswahl = Color(0xFFE4DAF7),
            aufFarbe = Color(0xFF231A45), leiste = Color(0xFF231A45), leisteLeise = Color(0xFFC9C0E6),
            lascheAllgemein = Color(0xFFE0E0E0), heuteZart = Color(0xFFFFF6F0), heuteStark = Color(0xFFFFE9DC),
            fehler = Color(0xFFB42318), verbunden = Color(0xFF4FDCC4), warnung = Color(0xFFF7C65B), wolke = Color(0xFFD9CFF5),
            modulSchrift = listOf(Color(0xFF7A5200), Color(0xFFB23C0A), Color(0xFF0B6B5E), Color(0xFF6D3FB3), Color(0xFFB3265F)),
            modulFlaeche = bunt,
        )

        /** Auch für „Dunkel lesen“, wenn die App sonst hell ist. */
        val Dunkel = Palette(
            dunkel = true,
            blatt = Color(0xFF1D1733), tinte = Color(0xFFF4F0FF), textLeise = Color(0xFFB8AFD6),
            nebel = Color(0xFF2A2247), linie = Color(0xFF3D3361), auswahl = Color(0xFF392F5C),
            aufFarbe = Color(0xFF231A45), leiste = Color(0xFF362D58), leisteLeise = Color(0xFFC9C0E6),
            lascheAllgemein = Color(0xFFD9CFF5), heuteZart = Color(0xFF2C2038), heuteStark = Color(0xFF4A2F45),
            fehler = Color(0xFFFF9B8F), verbunden = Color(0xFF4FDCC4), warnung = Color(0xFFF7C65B), wolke = Color(0xFFD9CFF5),
            modulSchrift = bunt,
            modulFlaeche = bunt,
        )

        internal val Grau = Palette(
            dunkel = false,
            blatt = Color.White, tinte = Color.Black, textLeise = Color(0xFF4D4D4D),
            nebel = Color(0xFFF2F2F2), linie = Color(0xFFCFCFCF), auswahl = Color(0xFFDEDEDE),
            aufFarbe = Color.Black, leiste = Color(0xFF1A1A1A), leisteLeise = Color(0xFFCFCFCF),
            lascheAllgemein = Color(0xFFE6E6E6), heuteZart = Color(0xFFE8E8E8), heuteStark = Color(0xFFD9D9D9),
            fehler = Color.Black, verbunden = Color(0xFFBDBDBD), warnung = Color(0xFFD6D6D6), wolke = Color(0xFFE0E0E0),
            modulSchrift = List(5) { Color(0xFF2B2B2B) },
            modulFlaeche = listOf(Color(0xFFD6D6D6), Color(0xFFA3A3A3), Color(0xFFBDBDBD), Color(0xFF8F8F8F), Color(0xFFC9C9C9)),
        )
    }
}

/**
 * Farben des Konzepts Heft (docs/DESIGN.md) im gewählten Theme. Feste Farben statt Material You, damit beide
 * Handys gleich aussehen. Jede Modulfarbe gibt es zweimal: als Fläche (Lasche, Knopf, Welle), darauf immer
 * [AufFarbe]; und für Schrift und Symbole auf dem Blatt.
 *
 * Die Werte wechseln mit dem Theme. Also nie in einem `val` festhalten, sondern erst beim Zeichnen lesen.
 */
object Farben {
    private val p get() = Aussehen.palette
    val dunkel get() = p.dunkel
    val palette get() = p

    /** Der Umschlag hinter dem Blatt, darauf [AufDunkel]. */
    val Umschlag get() = if (Aussehen.thema == ThemaWahl.SchwarzWeiss) Color(0xFF2B2B2B) else Aussehen.umschlag.farbe
    /** Grund aller Seiten. Auch die Schrift auf einer Fläche in [Tinte]. */
    val Blatt get() = p.blatt
    val Tinte get() = p.tinte
    val TextLeise get() = p.textLeise
    /** Schrift und Symbole auf einer Modulfläche, einem Zettel oder einem Sticker. */
    val AufFarbe get() = p.aufFarbe
    /** Schrift und Symbole auf [Umschlag] und [Leiste]. */
    val AufDunkel get() = Color.White
    /** Grund eines Hinweises unten, z. B. „Rückgängig“. Dunkel in jedem Theme. */
    val Leiste get() = p.leiste
    /** Leise Schrift auf [Leiste]. */
    val TinteGedaempft get() = p.leisteLeise
    /** Ruhige Fläche auf dem Blatt. */
    val Nebel get() = p.nebel
    val Linie get() = p.linie
    val Auswahl get() = p.auswahl
    val Verbunden get() = p.verbunden
    val Warnung get() = p.warnung
    val Fehler get() = p.fehler
    /** Laschen von Heute und Pinnwand, die keinem Modul gehören. */
    val LascheAllgemein get() = p.lascheAllgemein
    /** Der heutige Tag im Kalender: als Spalte und als Kästchen. */
    val HeuteZart get() = p.heuteZart
    val HeuteStark get() = p.heuteStark
    internal val Wolke get() = p.wolke

    // Modulfarben: Schrift und Symbole auf dem Blatt
    val Todo get() = p.modulSchrift[0]
    val Kalender get() = p.modulSchrift[1]
    val Notizen get() = p.modulSchrift[2]
    val Leseliste get() = p.modulSchrift[3]
    val Fotos get() = p.modulSchrift[4]

    // Modulfarben: Flächen, darauf AufFarbe
    val TodoHell get() = p.modulFlaeche[0]
    val KalenderHell get() = p.modulFlaeche[1]
    val NotizenHell get() = p.modulFlaeche[2]
    val LeselisteHell get() = p.modulFlaeche[3]
    val FotosHell get() = p.modulFlaeche[4]

    /** Eine Modulfläche als Strich oder Balken auf dem Blatt. In Schwarz-Weiß wären die hellen Grautöne dafür zu blass. */
    fun strich(flaeche: Color): Color = if (Aussehen.thema == ThemaWahl.SchwarzWeiss) p.modulSchrift[0] else flaeche

    /** Eine Farbe von außen, z. B. die eines Google-Kalenders: in Schwarz-Weiß wird daraus ein gleich helles Grau. */
    fun imTheme(farbe: Color): Color {
        if (Aussehen.thema != ThemaWahl.SchwarzWeiss) return farbe
        val l = farbe.luminance()
        val grau = if (l <= 0.0031308f) 12.92f * l else 1.055f * Math.pow(l.toDouble(), 1 / 2.4).toFloat() - 0.055f
        return Color(grau, grau, grau, farbe.alpha)
    }
}
