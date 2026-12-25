package at.lukas.sbhome.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/** Sprungziel „suche/<Text>“: öffnet die eigene, ausführliche Suche eines Moduls. */
const val ZIEL_SUCHE = "suche/"

/** Ein Fund für die gemeinsame Suche. */
data class SuchTreffer(
    /** Schlüssel des Eintrags wie an der Pinnwand, auf beiden Handys gleich. */
    val eintrag: String,
    val titel: String,
    /** Wo er steht oder die Stelle, an der das Gesuchte vorkommt. */
    val text: String = "",
    val ziel: String,
    val geteilt: Boolean = false,
)

/**
 * „Zurück“ nach einem Sprung: Wer mit einem [ziel] in das Modul gekommen ist, landet nach dem Schließen wieder dort,
 * wo er war, und nicht in der Übersicht des Moduls. [offen] = über der Übersicht liegt etwas. Mit [bleiben] zeigt
 * die Übersicht gerade etwas, das man noch braucht, z. B. „Rückgängig“.
 */
@Composable
fun SprungZurueck(ziel: String?, offen: Boolean, bleiben: Boolean = false, zurueck: () -> Unit) {
    var war by rememberSaveable(ziel) { mutableStateOf(false) }
    LaunchedEffect(ziel, offen) {
        if (ziel == null) return@LaunchedEffect
        if (offen) war = true
        else if (war) {
            war = false
            if (!bleiben) zurueck()
        }
    }
}
