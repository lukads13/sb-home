package at.lukas.sbhome.todo

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.Platz
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.todo.ui.TodoSeite
import at.lukas.sbhome.todo.ui.TodoViewModel

/**
 * Anmeldung des Moduls To-do bei der Hülle: eigene Listen am Heimserver, auch offline.
 * Die Anbindung an Microsoft To Do liegt ausgeblendet im Paket `microsoft`.
 */
object TodoModul : SbModul {
    override val id = "todo"
    override val titel = "To-do"
    override val beschreibung = "Eigene und geteilte Listen, auch ohne Netz"
    override val symbol = Symbole.Haken
    override val farbe = Farben.Todo
    override val platz = Platz.Leiste

    @Composable
    override fun Seite(modifier: Modifier, ziel: String?, zurueck: () -> Unit) {
        val vm: TodoViewModel = viewModel()
        TodoSeite(modifier, vm, zurueck)
    }
}
