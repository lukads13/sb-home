package at.lukas.sbhome.core.ui

import android.app.Activity
import android.content.ContextWrapper
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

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

/** Rahmen für alles, was die App zeigt. Wartet, bis das gewählte Aussehen geladen ist, damit nichts aufblitzt. */
@Composable
fun SbHomeTheme(inhalt: @Composable () -> Unit) {
    if (!Aussehen.geladen) return
    Leistensymbole(hell = Farben.dunkel)
    MaterialTheme(
        colorScheme = (if (Farben.dunkel) darkColorScheme() else lightColorScheme()).copy(
            primary = Farben.Tinte,
            onPrimary = Farben.Blatt,
            secondary = Farben.Umschlag,
            background = Farben.Blatt,
            onBackground = Farben.Tinte,
            surface = Farben.Blatt,
            onSurface = Farben.Tinte,
            onSurfaceVariant = Farben.TextLeise,
            error = Farben.Fehler,
            onError = Farben.Blatt,
            secondaryContainer = Farben.Auswahl,
            onSecondaryContainer = Farben.Tinte,
            outlineVariant = Farben.Linie,
            outline = Farben.TextLeise,
            surfaceVariant = Farben.Nebel,
            surfaceContainerLow = Farben.Blatt,
            surfaceContainer = Farben.Blatt,
            surfaceContainerHigh = Farben.Blatt,
            surfaceContainerHighest = Farben.Nebel,
        ),
        typography = schrift,
        content = inhalt,
    )
}

/** Die Symbole von Android ganz unten, passend zum Blatt darunter. */
@Composable
private fun Leistensymbole(hell: Boolean) {
    val ansicht = LocalView.current
    SideEffect {
        val fenster = generateSequence(ansicht.context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()?.window
        if (fenster != null) WindowCompat.getInsetsController(fenster, ansicht).isAppearanceLightNavigationBars = !hell
    }
}
