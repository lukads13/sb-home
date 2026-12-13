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

/** Farben aus Entwurf D. Feste Farben statt Material You, damit beide Handys gleich aussehen. */
object Farben {
    val Tinte = Color(0xFF14213D)
    val TinteHell = Color(0xFF3A4A6B)
    val TinteGedaempft = Color(0xFFB9C3D8)
    val Nebel = Color(0xFFE7EBEF)
    val Weiss = Color(0xFFFFFFFF)
    val TextLeise = Color(0xFF4A5672)
    val Linie = Color(0xFFDCE2EA)
    val Auswahl = Color(0xFFDCE6F7)
    val Verbunden = Color(0xFF4ADE80)
    val Warnung = Color(0xFFFCD58A)

    // Modulfarben
    val Fotos = Color(0xFF2F5BD3)
    val Todo = Color(0xFF0E7C74)
    val TodoHell = Color(0xFF5EEAD4)
    val Kalender = Color(0xFFC2410C)
    val KalenderHell = Color(0xFFF59E6B)
    val Leseliste = Color(0xFF8E3A86)
}

@OptIn(ExperimentalTextApi::class)
private fun atkinson(gewicht: Int) = Font(
    R.font.atkinson_next,
    weight = FontWeight(gewicht),
    variationSettings = FontVariation.Settings(FontVariation.weight(gewicht)),
)

val Atkinson = FontFamily(atkinson(400), atkinson(600), atkinson(800))

private val schrift = Typography().let { t ->
    fun TextStyle.a() = copy(fontFamily = Atkinson)
    Typography(
        displaySmall = t.displaySmall.a(),
        headlineLarge = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight(800), fontSize = 30.sp, lineHeight = 34.sp),
        headlineMedium = t.headlineMedium.a(),
        headlineSmall = t.headlineSmall.a(),
        titleLarge = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight(800), fontSize = 19.sp, lineHeight = 24.sp),
        titleMedium = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight(600), fontSize = 16.sp, lineHeight = 22.sp),
        titleSmall = t.titleSmall.a(),
        bodyLarge = TextStyle(fontFamily = Atkinson, fontSize = 16.sp, lineHeight = 23.sp),
        bodyMedium = TextStyle(fontFamily = Atkinson, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = Atkinson, fontSize = 13.sp, lineHeight = 18.sp),
        labelLarge = t.labelLarge.a(),
        labelMedium = TextStyle(fontFamily = Atkinson, fontWeight = FontWeight(600), fontSize = 12.sp, lineHeight = 16.sp),
        labelSmall = t.labelSmall.a(),
    )
}

@Composable
fun SbHomeTheme(inhalt: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Farben.Tinte,
            onPrimary = Farben.Weiss,
            secondary = Farben.Fotos,
            background = Farben.Nebel,
            onBackground = Farben.Tinte,
            surface = Farben.Weiss,
            onSurface = Farben.Tinte,
            onSurfaceVariant = Farben.TextLeise,
            secondaryContainer = Farben.Auswahl,
            onSecondaryContainer = Farben.Tinte,
            outlineVariant = Farben.Linie,
        ),
        typography = schrift,
        content = inhalt,
    )
}
