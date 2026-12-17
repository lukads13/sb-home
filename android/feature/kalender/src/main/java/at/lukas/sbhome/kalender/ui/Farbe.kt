package at.lukas.sbhome.kalender.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.kalender.Termin

/** Farbe eines Termins aus Google, sonst das Orange des Moduls. */
internal fun Termin.grund(): Color = farbe?.let { Color(it) } ?: Farben.KalenderHell

/** Lesbare Schrift auf einer Terminfarbe. */
internal fun schriftAuf(grund: Color): Color = if (grund.luminance() > 0.45f) Farben.Tinte else Farben.Weiss
