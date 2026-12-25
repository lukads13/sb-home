package at.lukas.sbhome.todo

import at.lukas.sbhome.core.ui.NeuErgebnis
import at.lukas.sbhome.core.ui.NeuOrt
import at.lukas.sbhome.core.ui.NeuArt
import at.lukas.sbhome.core.ui.ZIEL_SUCHE
import at.lukas.sbhome.core.ui.SuchTreffer
import at.lukas.sbhome.core.ui.SprungZurueck
import androidx.compose.runtime.remember
import at.lukas.sbhome.core.ui.PinnZettel
import at.lukas.sbhome.core.ui.PinnZeile
import at.lukas.sbhome.core.ui.PinnKarte
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import at.lukas.sbhome.core.ui.Farben
import at.lukas.sbhome.core.ui.HeuteKarte
import at.lukas.sbhome.core.ui.KartenZeile
import at.lukas.sbhome.core.ui.SbModul
import at.lukas.sbhome.core.ui.Symbole
import at.lukas.sbhome.todo.ui.Sammel
import at.lukas.sbhome.todo.ui.TodoSeite
import at.lukas.sbhome.todo.ui.TodoViewModel
import java.time.LocalDate

/**
 * Anmeldung des Moduls To-do bei der Hülle: eigene Listen am Heimserver, auch offline.
 * Die Anbindung an Microsoft To Do liegt ausgeblendet im Paket `microsoft`.
 */
object TodoModul : SbModul {
    override val id = "todo"
    override val titel = "To-do"
    override val beschreibung = "Eigene und geteilte Listen, auch ohne Netz"
    override val symbol = Symbole.Haken
    override val farbe get() = Farben.Todo
    override val flaeche get() = Farben.TodoHell

    @Composable
    override fun Seite(modifier: Modifier, ziel: String?, zurueck: () -> Unit) {
        val vm: TodoViewModel = viewModel()
        LaunchedEffect(ziel) {
            when {
                ziel?.startsWith(ZIEL_SUCHE) == true -> vm.sucheOeffnen(ziel.removePrefix(ZIEL_SUCHE))
                ziel == MEIN_TAG -> vm.listeOeffnen(Sammel.MEIN_TAG)
                ziel == LISTEN -> vm.listeOeffnen(null)
                TodoZeit.aufgabeAusZiel(ziel) != null -> vm.aufgabeOeffnen(TodoZeit.aufgabeAusZiel(ziel))
            }
        }
        val z by vm.zustand.collectAsStateWithLifecycle()
        val a = z.ansicht
        SprungZurueck(
            ziel?.takeIf { it.startsWith(ZIEL_SUCHE) || TodoZeit.aufgabeAusZiel(it) != null },
            offen = a.offeneAufgabe != null || a.offeneListe == Sammel.SUCHE,
            bleiben = a.zuletztErledigt != null || a.verschoben != null, zurueck = zurueck,
        )
        TodoSeite(modifier, vm, zurueck)
    }

    /**
     * Mein Tag auf „Heute“, Aufgabe für Aufgabe zum Abhaken. Ist Mein Tag leer, stehen dort die
     * Vorschläge. Das Häkchen zeichnet die Hülle; abgehakt wird über die Warteschlange, also auch offline.
     */
    @Composable
    override fun heuteKarten(): List<HeuteKarte> {
        // Dasselbe ViewModel wie die Seite: Es gleicht beim App-Start mit dem Heimserver ab.
        val vm: TodoViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        if (!z.ansicht.angemeldet) return emptyList()
        val heute = LocalDate.now()
        val meinTag = SammelLogik.meinTag(z.stand.meinTag, z.stand.aufgaben, heute)
        val vorschlaege = SammelLogik.vorschlaege(z.stand.meinTag, z.stand.aufgaben, heute, z.ansicht.profil?.anzeige)
        val kopf = SammelLogik.heuteKopf(meinTag, vorschlaege) ?: return emptyList()
        val zeilen = SammelLogik.heuteZeilen(z.stand.meinTag, z.stand.aufgaben, z.stand.listen, heute, z.ansicht.profil?.anzeige).map { r ->
            KartenZeile(
                id = r.aufgabe.id,
                text = r.aufgabe.titel,
                unter = r.unter,
                erledigt = r.aufgabe.erledigt,
                ziel = TodoZeit.ZIEL_AUFGABE + r.aufgabe.id,
                abhaken = { erledigt -> vm.erledigtSetzen(r.aufgabe.id, erledigt) },
            )
        }
        return listOf(HeuteKarte(modul = id, farbe = farbe, titel = kopf.titel, text = kopf.hinweis, ziel = MEIN_TAG, zeilen = zeilen, stand = kopf.stand))
    }

    @Composable
    override fun pinnKarten(): List<PinnKarte> {
        val vm: TodoViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        if (!z.ansicht.angemeldet || z.stand.listen.isEmpty()) return emptyList()
        val alle = SammelLogik.irgendwann(z.stand.aufgaben, z.stand.meinTag, LocalDate.now())
        val zeilen = alle.take(5).map { a -> PinnZeile(a.id, a.titel, TodoZeit.ZIEL_AUFGABE + a.id) { erledigt -> vm.erledigtSetzen(a.id, erledigt) } }
        return listOf(PinnKarte("Irgendwann", zeilen, mehr = alle.size - zeilen.size, mehrZiel = LISTEN))
    }

    @Composable
    override fun pinnZettel(eintraege: Set<String>): List<PinnZettel> {
        val vm: TodoViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        if (!z.ansicht.angemeldet) return emptyList()
        val heute = LocalDate.now()
        return z.stand.aufgaben.filter { it.id in eintraege && !it.erledigt }.map { a ->
            val liste = z.stand.listen.firstOrNull { it.id == a.liste }
            val text = listOfNotNull(liste?.name, a.faellig?.let { TodoLogik.faelligText(it, heute) }).joinToString(", ")
            PinnZettel(a.id, a.titel, text, TodoZeit.ZIEL_AUFGABE + a.id, geteilt = liste?.geteilt == true)
        }
    }

    override val hatSuche = true

    /** Offene Aufgaben aus allen Listen; Erledigte zeigt die eigene Suche. */
    @Composable
    override fun suchen(frage: String): List<SuchTreffer> {
        val vm: TodoViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        if (!z.ansicht.angemeldet) return emptyList()
        return remember(z.stand.aufgaben, z.stand.listen, frage) {
            SuchLogik.suchen(z.stand.aufgaben, z.stand.listen, frage, mitErledigten = false).flatMap { g ->
                g.treffer.map { t -> SuchTreffer(t.aufgabe.id, t.aufgabe.titel, t.fund ?: g.liste.name, TodoZeit.ZIEL_AUFGABE + t.aufgabe.id, g.liste.geteilt) }
            }
        }
    }

    @Composable
    override fun neuArt(): NeuArt? {
        val vm: TodoViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        if (!z.ansicht.angemeldet) return null
        val vorschlag = SammelLogik.vorgeschlageneListe(z.stand.listen, null) ?: return null
        val u = TodoLogik.uebersicht(z.stand.listen)
        return NeuArt(
            name = "Aufgabe",
            passt = { 1 },
            orte = (listOf(vorschlag) + (u.meine + u.geteilt).filter { it.id != vorschlag.id }).map { NeuOrt(it.id, it.name, it.geteilt) },
            mitTag = true,
            anlegen = { text, ort -> vm.aufgabeAnlegen(text.titelMitZeit, ort?.id ?: vorschlag.id, text.tag); NeuErgebnis() },
        )
    }

    /** Offenes aus „Mein Tag“. */
    @Composable
    override fun laschenZahl(): Int {
        val vm: TodoViewModel = viewModel()
        val z by vm.zustand.collectAsStateWithLifecycle()
        return SammelLogik.meinTag(z.stand.meinTag, z.stand.aufgaben, LocalDate.now()).count { !it.aufgabe.erledigt }
    }

    private const val MEIN_TAG = "mein_tag"
    private const val LISTEN = "listen"
}
