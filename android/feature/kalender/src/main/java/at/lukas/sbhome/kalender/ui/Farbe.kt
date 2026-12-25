package at.lukas.sbhome.kalender.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.kalender.Termin

/** Farbe eines Termins aus Google, sonst das Orange des Moduls. */
internal fun Termin.grund(): Color = farbe?.let { farbeVon(it) } ?: Farben.KalenderHell

/** Eine Farbe, die von außen kommt (Google, To-do), so wie das Theme sie zeigt. */
internal fun farbeVon(wert: Int): Color = Farben.imTheme(Color(wert))
internal fun farbeVon(wert: Long): Color = Farben.imTheme(Color(wert))

/** Lesbare Schrift auf einer Terminfarbe. */
internal fun schriftAuf(grund: Color): Color = if (grund.luminance() > 0.25f) Farben.AufFarbe else Farben.AufDunkel
