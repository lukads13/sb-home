package at.lukas.sbhome.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf

/** Blendet die Laschen aus (true) oder wieder ein. Setzt die Hülle. */
val LocalGanzeBreite = compositionLocalOf<(Boolean) -> Unit> { {} }

/** Solange die Seite zu sehen ist, gehört ihr die ganze Breite des Blatts, z. B. beim Lesen. Sie braucht einen eigenen Weg zurück. */
@Composable
fun GanzeBreite() {
    val setzen = LocalGanzeBreite.current
    DisposableEffect(Unit) {
        setzen(true)
        onDispose { setzen(false) }
    }
}
