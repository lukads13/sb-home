package at.lukas.sbhome.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import java.time.LocalDate

/** Ein angehefteter Eintrag, so wie sein Modul ihn an der Pinnwand zeigt. */
data class PinnZettel(
    /** Schlüssel, unter dem er angeheftet ist. */
    val eintrag: String,
    val titel: String,
    val text: String = "",
    val ziel: String,
    val geteilt: Boolean = false,
    /** Mit Tag zählt die Pinnwand die Tage bis dahin. */
    val tag: LocalDate? = null,
)

/** Eine Zeile einer [PinnKarte]. */
data class PinnZeile(
    val id: String,
    val text: String,
    val ziel: String,
    /** Wie weit etwas ist (0..1), z. B. ein angefangener Artikel. */
    val anteil: Float? = null,
    val abhaken: ((Boolean) -> Unit)? = null,
)

/** Eine Karte, die ein Modul von selbst an die Pinnwand hängt: was nicht an einem Tag hängt, z. B. „Irgendwann“. */
data class PinnKarte(
    val titel: String,
    val zeilen: List<PinnZeile>,
    /** Wie viele nicht mehr auf die Karte passen; Antippen führt zu [mehrZiel]. */
    val mehr: Int = 0,
    val mehrZiel: String? = null,
)

/** Anheften und Abnehmen, von der Hülle bereitgestellt. */
class PinnwandZugang(val haengt: (modul: String, eintrag: String) -> Boolean, val setzen: (modul: String, eintrag: String, an: Boolean) -> Unit)

val LocalPinnwand = staticCompositionLocalOf { PinnwandZugang({ _, _ -> false }, { _, _, _ -> }) }

/** „An die Pinnwand“ für das Menü eines Eintrags, in jedem Modul gleich. */
@Composable
fun pinnwandEintrag(modul: String, eintrag: String): MenueEintrag {
    val zugang = LocalPinnwand.current
    val an = zugang.haengt(modul, eintrag)
    return MenueEintrag("An die Pinnwand", haken = an) { zugang.setzen(modul, eintrag, !an) }
}
