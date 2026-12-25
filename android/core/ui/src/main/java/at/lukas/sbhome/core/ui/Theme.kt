package at.lukas.sbhome.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import at.lukas.sbhome.core.ui.R

/**
 * Farben des Konzepts Heft (docs/DESIGN.md). Feste Farben statt Material You, damit beide Handys gleich
 * aussehen. Jede Modulfarbe gibt es zweimal: hell als Fläche (Lasche, Knopf, Welle), darauf immer [Tinte];
 * und dunkel für Schrift und Symbole auf dem weißen Blatt.
 */
object Farben {
    /** Der Umschlag hinter dem Blatt, darauf [Weiss]. */
    val Umschlag = Color(0xFF4C2F94)
    val Tinte = Color(0xFF231A45)
    val Weiss = Color(0xFFFFFFFF)
    val TextLeise = Color(0xFF5F5880)
    /** Leise Schrift auf [Tinte], z. B. in einem Hinweis unten. */
    val TinteGedaempft = Color(0xFFC9C0E6)
    /** Ruhige Fläche auf dem Blatt. */
    val Nebel = Color(0xFFF4F0FB)
    val Linie = Color(0xFFE3DCF1)
    val Auswahl = Color(0xFFE4DAF7)
    val Verbunden = Color(0xFF4FDCC4)
    val Warnung = Color(0xFFF7C65B)

    // Modulfarben: Schrift und Symbole auf dem Blatt
    val Todo = Color(0xFF7A5200)
    val Kalender = Color(0xFFB23C0A)
    val Notizen = Color(0xFF0B6B5E)
    val Leseliste = Color(0xFF6D3FB3)
    val Fotos = Color(0xFFB3265F)

    // Modulfarben: Flächen, darauf Tinte
    val TodoHell = Color(0xFFF7C65B)
    val KalenderHell = Color(0xFFF59E6B)
    val NotizenHell = Color(0xFF4FDCC4)
    val LeselisteHell = Color(0xFFB98CF2)
    val FotosHell = Color(0xFFF592B5)
}

@OptIn(ExperimentalTextApi::class)
private fun familie(datei: Int, vararg gewichte: Int) = FontFamily(
    gewichte.map { Font(datei, weight = FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it))) },
)

/** Überschriften. */
val Gabarito = familie(R.font.gabarito, 500, 600, 700, 800)

/** Alles andere. */
val Figtree = familie(R.font.figtree, 400, 500, 600, 700, 800)

private val schrift = Typography().let { t ->
    fun TextStyle.kopf() = copy(fontFamily = Gabarito, fontWeight = FontWeight(600))
    fun TextStyle.text() = copy(fontFamily = Figtree)
    fun kopf(groesse: Int, zeile: Int) = TextStyle(fontFamily = Gabarito, fontWeight = FontWeight(600), fontSize = groesse.sp, lineHeight = zeile.sp)
    fun text(groesse: Int, zeile: Int, gewicht: Int = 400) = TextStyle(fontFamily = Figtree, fontWeight = FontWeight(gewicht), fontSize = groesse.sp, lineHeight = zeile.sp)
    Typography(
        displaySmall = t.displaySmall.kopf(),
        headlineLarge = kopf(29, 32),
        headlineMedium = t.headlineMedium.kopf(),
        headlineSmall = t.headlineSmall.kopf(),
        titleLarge = kopf(20, 25),
        titleMedium = text(16, 22, 600),
        titleSmall = t.titleSmall.text(),
        bodyLarge = text(16, 23),
        bodyMedium = text(14, 20),
        bodySmall = text(14, 19),
        labelLarge = t.labelLarge.text().copy(fontWeight = FontWeight(600)),
        labelMedium = text(12, 16, 600),
        labelSmall = t.labelSmall.text(),
    )
}

@Composable
fun SbHomeTheme(inhalt: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Farben.Tinte,
            onPrimary = Farben.Weiss,
            secondary = Farben.Umschlag,
            background = Farben.Weiss,
            onBackground = Farben.Tinte,
            surface = Farben.Weiss,
            onSurface = Farben.Tinte,
            onSurfaceVariant = Farben.TextLeise,
            secondaryContainer = Farben.Auswahl,
            onSecondaryContainer = Farben.Tinte,
            outlineVariant = Farben.Linie,
            surfaceVariant = Farben.Nebel,
            surfaceContainerLow = Farben.Weiss,
            surfaceContainer = Farben.Weiss,
            surfaceContainerHigh = Farben.Weiss,
            surfaceContainerHighest = Farben.Nebel,
        ),
        typography = schrift,
        content = inhalt,
    )
}
